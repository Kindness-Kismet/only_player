package one.only.player.feature.videopicker.screens.mediapicker

import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.only.player.core.common.Logger
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Folder
import one.only.player.core.model.MediaViewMode
import one.only.player.core.model.Sort
import one.only.player.core.model.StoragePath
import one.only.player.core.model.directorySortOverrides

// 文件夹快照缓存，兼顾内存与磁盘持久化，冷启动后仍可命中
class MediaPickerSnapshotCache(
    private val cacheDir: File,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {

    private val snapshots = LinkedHashMap<SnapshotKey, Folder?>()
    private val loadedFileNames = HashSet<String>()
    private val initialLoadCompleted = CompletableDeferred<Unit>()
    private val diskOperations = Channel<DiskOperation>(Channel.UNLIMITED)

    init {
        scope.launch {
            try {
                loadFromDisk()
            } finally {
                initialLoadCompleted.complete(Unit)
            }
        }
        scope.launch {
            initialLoadCompleted.await()
            val pendingWrites = LinkedHashMap<SnapshotKey, Folder?>()
            val pendingDeletes = LinkedHashSet<SnapshotKey>()
            for (operation in diskOperations) {
                var shouldClear = false
                fun record(op: DiskOperation) {
                    when (op) {
                        is DiskOperation.Write -> {
                            pendingDeletes.remove(op.key)
                            pendingWrites[op.key] = op.folder
                        }
                        is DiskOperation.Delete -> {
                            pendingWrites.remove(op.key)
                            pendingDeletes.add(op.key)
                        }
                        DiskOperation.Clear -> {
                            pendingWrites.clear()
                            pendingDeletes.clear()
                            shouldClear = true
                        }
                    }
                }
                record(operation)
                // 合并队列中针对同一键的连续写入，避免扫描阶段背靠背重复序列化。
                while (true) {
                    val next = diskOperations.tryReceive().getOrNull() ?: break
                    record(next)
                }
                if (shouldClear) {
                    clearDisk()
                }
                if (pendingDeletes.isNotEmpty()) {
                    pendingDeletes.forEach { key -> deleteFile(key) }
                    pendingDeletes.clear()
                }
                if (pendingWrites.isNotEmpty()) {
                    pendingWrites.forEach { (key, folder) -> writeToDisk(key, folder) }
                    pendingWrites.clear()
                }
            }
        }
    }

    @Synchronized
    fun get(
        folderPath: String?,
        preferences: ApplicationPreferences,
        hasAllFilesAccess: Boolean,
    ): Folder? = snapshots[buildKey(folderPath, preferences, hasAllFilesAccess)]

    suspend fun awaitGet(
        folderPath: String?,
        preferences: ApplicationPreferences,
        hasAllFilesAccess: Boolean,
    ): Folder? {
        val key = buildKey(folderPath, preferences, hasAllFilesAccess)
        synchronized(this) {
            if (snapshots.containsKey(key)) return snapshots[key]
        }
        // 冷启动只按需加载当前请求对应的单份快照文件，不必等待全部 32 份反序列化。
        if (!initialLoadCompleted.isCompleted) {
            loadSingleFromDisk(key)?.let { return it }
        }
        initialLoadCompleted.await()
        return synchronized(this) { snapshots[key] }
    }

    @Synchronized
    fun put(
        folderPath: String?,
        folder: Folder?,
        preferences: ApplicationPreferences,
        hasAllFilesAccess: Boolean,
    ) {
        val key = buildKey(folderPath, preferences, hasAllFilesAccess)
        if (snapshots.containsKey(key) && snapshots[key] == folder) return
        snapshots[key] = folder
        trimToMaxSize()
        diskOperations.trySend(DiskOperation.Write(key, folder))
    }

    @Synchronized
    fun clear() {
        snapshots.clear()
        diskOperations.trySend(DiskOperation.Clear)
    }

    internal val size: Int
        @Synchronized get() = snapshots.size

    @Synchronized
    private fun trimToMaxSize() {
        val evicted = mutableListOf<SnapshotKey>()
        while (snapshots.size > MAX_SNAPSHOT_COUNT) {
            val iter = snapshots.entries.iterator()
            if (iter.hasNext()) {
                evicted.add(iter.next().key)
                iter.remove()
            }
        }
        if (evicted.isNotEmpty()) {
            evicted.forEach { diskOperations.trySend(DiskOperation.Delete(it)) }
        }
    }

    private suspend fun loadSingleFromDisk(key: SnapshotKey): Folder? = withContext(ioDispatcher) {
        val fileName = key.fileName()
        val file = File(cacheDir, fileName)
        if (!file.isFile) return@withContext null
        try {
            ObjectInputStream(file.inputStream().buffered()).use { stream ->
                val entry = stream.readObject() as? SnapshotEntry ?: return@withContext null
                if (entry.key != key) return@withContext null
                synchronized(this@MediaPickerSnapshotCache) {
                    loadedFileNames.add(fileName)
                    if (!snapshots.containsKey(entry.key)) {
                        snapshots[entry.key] = entry.folder
                    }
                    snapshots[entry.key]
                }
            }
        } catch (e: Exception) {
            Logger.error(TAG, "Failed to read snapshot ${file.name}", e)
            file.delete()
            null
        }
    }

    private suspend fun loadFromDisk() = withContext(ioDispatcher) {
        if (!cacheDir.exists()) return@withContext

        val files = cacheDir.listFiles { f -> f.extension == FILE_EXT } ?: return@withContext
        for (file in files) {
            val alreadyLoaded = synchronized(this@MediaPickerSnapshotCache) {
                file.name in loadedFileNames
            }
            if (alreadyLoaded) continue
            try {
                ObjectInputStream(file.inputStream().buffered()).use { stream ->
                    val entry = stream.readObject() as? SnapshotEntry ?: return@use
                    synchronized(this@MediaPickerSnapshotCache) {
                        loadedFileNames.add(file.name)
                        if (!snapshots.containsKey(entry.key)) {
                            snapshots[entry.key] = entry.folder
                        }
                    }
                }
            } catch (e: Exception) {
                Logger.error(TAG, "Failed to read snapshot ${file.name}", e)
                file.delete()
            }
        }
    }

    private suspend fun writeToDisk(key: SnapshotKey, folder: Folder?) = withContext(ioDispatcher) {
        try {
            cacheDir.mkdirs()
            val file = File(cacheDir, key.fileName())
            ObjectOutputStream(file.outputStream().buffered()).use { stream ->
                stream.writeObject(SnapshotEntry(key, folder))
            }
        } catch (e: Exception) {
            Logger.error(TAG, "Failed to write snapshot", e)
        }
    }

    private suspend fun deleteFile(key: SnapshotKey) = withContext(ioDispatcher) {
        runCatching { File(cacheDir, key.fileName()).delete() }
    }

    private suspend fun clearDisk() = withContext(ioDispatcher) {
        runCatching { cacheDir.deleteRecursively() }
    }

    private fun buildKey(
        folderPath: String?,
        prefs: ApplicationPreferences,
        hasAllFilesAccess: Boolean,
    ): SnapshotKey = SnapshotKey(
        folderPath = folderPath,
        mediaViewMode = prefs.mediaViewMode,
        sortBy = prefs.sortBy,
        sortOrder = prefs.sortOrder,
        directorySorts = prefs.directorySortOverrides(),
        shouldIgnoreNoMediaFiles = prefs.shouldIgnoreNoMediaFiles,
        isRecycleBinEnabled = prefs.isRecycleBinEnabled,
        excludeFolders = prefs.excludeFolders.map(StoragePath::value),
        hasAllFilesAccess = hasAllFilesAccess,
    )

    // 使用跨进程稳定的内容摘要命名，避免枚举 identity hashCode 在重启后变化。
    private fun SnapshotKey.fileName(): String {
        val canonicalKey = buildString(128) {
            append(folderPath.orEmpty())
            append('|')
            append(mediaViewMode.name)
            append('|')
            append(sortBy.name)
            append('|')
            append(sortOrder.name)
            append('|')
            append(shouldIgnoreNoMediaFiles)
            append('|')
            append(isRecycleBinEnabled)
            append('|')
            append(hasAllFilesAccess)
            append('|')
            directorySorts.entries.sortedBy { it.key }.forEach { (dir, sortPair) ->
                append(dir)
                append('=')
                append(sortPair.first.name)
                append(':')
                append(sortPair.second.name)
                append(';')
            }
            append('|')
            excludeFolders.forEach { folder ->
                append(folder)
                append(';')
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonicalKey.toByteArray(StandardCharsets.UTF_8))
        val hex = buildString(16) {
            for (index in 0 until 8) {
                val byte = digest[index].toInt() and 0xFF
                append(HEX_CHARS[byte ushr 4])
                append(HEX_CHARS[byte and 0x0F])
            }
        }
        return "s_$hex.$FILE_EXT"
    }

    internal data class SnapshotKey(
        val folderPath: String?,
        val mediaViewMode: MediaViewMode,
        val sortBy: Sort.By,
        val sortOrder: Sort.Order,
        val directorySorts: Map<String, Pair<Sort.By, Sort.Order>>,
        val shouldIgnoreNoMediaFiles: Boolean,
        val isRecycleBinEnabled: Boolean,
        val excludeFolders: List<String>,
        val hasAllFilesAccess: Boolean,
    ) : Serializable {
        companion object {
            private const val serialVersionUID = 2L
        }
    }

    private data class SnapshotEntry(
        val key: SnapshotKey,
        val folder: Folder?,
    ) : Serializable {
        companion object {
            private const val serialVersionUID = 2L
        }
    }

    private sealed interface DiskOperation {
        data class Write(val key: SnapshotKey, val folder: Folder?) : DiskOperation

        data class Delete(val key: SnapshotKey) : DiskOperation

        data object Clear : DiskOperation
    }

    companion object {
        private const val TAG = "SnapshotCache"
        private const val FILE_EXT = "bin"
        private const val HEX_CHARS = "0123456789abcdef"
        internal const val MAX_SNAPSHOT_COUNT = 32
    }
}
