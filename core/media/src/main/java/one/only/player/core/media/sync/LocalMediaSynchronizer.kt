package one.only.player.core.media.sync

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import coil3.ImageLoader
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.math.absoluteValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.common.extensions.VIDEO_COLLECTION_URI
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.common.extensions.getMediaFileContentUri
import one.only.player.core.common.extensions.getStorageVolumes
import one.only.player.core.common.extensions.isInsideNoMediaDirectory
import one.only.player.core.common.extensions.scanPaths
import one.only.player.core.common.extensions.toPrivateLogSummary
import one.only.player.core.common.hasManageExternalStorageAccess
import one.only.player.core.database.converter.UriListConverter
import one.only.player.core.database.dao.DirectoryDao
import one.only.player.core.database.dao.MediumDao
import one.only.player.core.database.dao.MediumStateDao
import one.only.player.core.database.entities.DirectoryEntity
import one.only.player.core.database.entities.MediumEntity
import one.only.player.core.database.entities.MediumStateEntity
import one.only.player.core.datastore.datasource.AppPreferencesDataSource
import one.only.player.core.media.extensions.excludeNoMediaPaths
import one.only.player.core.media.model.MediaVideo
import one.only.player.core.model.StoragePath

private val EXCLUDED_DIRECTORY_NAMES = setOf(".globalTrash", "MIUI")
private const val TARGETED_REFRESH_AUTOMATIC_SYNC_SUPPRESS_MILLIS = 8_000L
private const val SQLITE_IN_CLAUSE_CHUNK_SIZE = 500

// 同一同步轮次内缓存完整路径的 canonicalPath 结果，避免重复解析并保留文件级符号链接规范化。
private class CanonicalStoragePathCache {
    private val resolvedPathCache = HashMap<String, StoragePath>()

    fun resolve(rawPath: String): StoragePath {
        resolvedPathCache[rawPath]?.let { return it }
        return StoragePath.of(rawPath.canonicalPathOrSelf()).also { resolvedPathCache[rawPath] = it }
    }
}

private fun StoragePath.isInsideExcludedSystemDirectory(): Boolean = value.split(StoragePath.SEPARATOR).any { it in EXCLUDED_DIRECTORY_NAMES }

// 扫描目录白名单为空时表示扫描全部存储
private fun StoragePath.isInsideScanFolders(scanFolderPaths: List<StoragePath>): Boolean = scanFolderPaths.isEmpty() || scanFolderPaths.any { scanFolder -> isInside(scanFolder) }

private data class AutomaticMediaSyncSettings(
    val manualVideoPaths: Set<StoragePath>,
    val shouldIgnoreNoMediaFiles: Boolean,
    val scanFolderPaths: List<StoragePath>,
)

private data class RefreshScanSnapshot(
    val mediaStoreVideos: List<MediaVideo>,
    val additionalScanTargets: List<StoragePath>,
)

class LocalMediaSynchronizer @Inject constructor(
    private val mediumDao: MediumDao,
    private val mediumStateDao: MediumStateDao,
    private val directoryDao: DirectoryDao,
    private val imageLoader: Lazy<ImageLoader>,
    private val appPreferencesDataSource: AppPreferencesDataSource,
    private val mediaInfoSynchronizer: MediaInfoSynchronizer,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.IO) private val dispatcher: CoroutineDispatcher,
) : MediaSynchronizer {

    private var mediaSyncingJob: Job? = null

    @Volatile
    private var targetedRefreshSuppressUntilMillis: Long = 0L
    private var deferredAutomaticSyncJob: Job? = null
    private var lastSyncedAutomaticSettings: AutomaticMediaSyncSettings? = null
    private val syncMutex = Mutex()

    override suspend fun refresh(path: String?): Boolean = withContext(dispatcher) {
        mediaInfoSynchronizer.invalidateProbedCache()
        if (path != null) {
            suppressAutomaticSyncAfterTargetedRefresh()
        }

        val refreshStartMs = System.currentTimeMillis()
        val lockAcquiredMs: Long
        syncMutex.withLock {
            lockAcquiredMs = System.currentTimeMillis()
            val pathCache = CanonicalStoragePathCache()
            var preloadedMediaStoreVideos: List<MediaVideo>? = null
            val didScan = if (path != null) {
                if (File(path).exists()) {
                    registerManualVideoPath(path)
                }
                mergePendingManualVideoPaths()
                context.scanPaths(listOf(path))
            } else {
                val mergeStartMs = System.currentTimeMillis()
                mergePendingManualVideoPaths()
                val pruneStartMs = System.currentTimeMillis()
                pruneStaleManualVideoPaths()
                val scanTargetsStartMs = System.currentTimeMillis()
                val scanSnapshot = buildRefreshScanTargets(pathCache)
                preloadedMediaStoreVideos = scanSnapshot.mediaStoreVideos
                val additionalScanTargets = scanSnapshot.additionalScanTargets
                val registerStartMs = System.currentTimeMillis()
                if (additionalScanTargets.isNotEmpty()) {
                    registerUnindexedPaths(additionalScanTargets)
                    scanPathsAsync(additionalScanTargets.map(StoragePath::value))
                }
                Logger.debug(
                    TAG,
                    "refresh stages lock=${lockAcquiredMs - refreshStartMs}ms merge=${pruneStartMs - mergeStartMs}ms " +
                        "prune=${scanTargetsStartMs - pruneStartMs}ms scanTargets=${registerStartMs - scanTargetsStartMs}ms " +
                        "register=${System.currentTimeMillis() - registerStartMs}ms targets=${additionalScanTargets.size}",
                )
                true
            }

            val syncStartMs = System.currentTimeMillis()
            if (path != null) {
                syncPathMedia(path)
            } else {
                syncCurrentMedia(
                    preloadedMediaStoreVideos = preloadedMediaStoreVideos,
                    pathCache = pathCache,
                )
            }
            Logger.debug(
                TAG,
                "refresh done targeted=${path != null} sync=${System.currentTimeMillis() - syncStartMs}ms total=${System.currentTimeMillis() - refreshStartMs}ms",
            )
            didScan
        }
    }

    override suspend fun refreshMovedPaths(paths: List<StoragePath>) = withContext(dispatcher) {
        val distinctPaths = paths.distinct()
        if (distinctPaths.isEmpty()) return@withContext

        suppressAutomaticSyncAfterTargetedRefresh()
        val startTime = SystemClock.elapsedRealtime()
        syncMutex.withLock {
            mergePendingManualVideoPaths()
            val preferences = appPreferencesDataSource.preferences.first()
            val visiblePaths = if (preferences.shouldIgnoreNoMediaFiles) {
                distinctPaths
            } else {
                distinctPaths.excludeNoMediaPaths()
            }
            registerUnindexedPaths(visiblePaths)
            val didScan = context.scanPaths(distinctPaths.map(StoragePath::value))
            distinctPaths.forEach { path -> syncPathMedia(path.value) }
            pruneEmptyDirectories()
            Logger.debug(
                TAG,
                "refreshMovedPaths count=${distinctPaths.size} scanned=$didScan elapsed=${SystemClock.elapsedRealtime() - startTime}ms",
            )
        }
    }

    override suspend fun removeDeleted(uris: List<String>) = withContext(dispatcher) {
        val distinctUris = uris.distinct()
        if (distinctUris.isEmpty()) return@withContext
        deleteMediaAndStatesChunked(distinctUris)
        val diskCache = imageLoader.get().diskCache
        if (diskCache != null) {
            distinctUris.forEach { uri ->
                runCatching {
                    diskCache.remove(uri)
                }.onFailure { throwable ->
                    Logger.error(TAG, "Failed to clear thumbnail cache for ${uri.toPrivateLogSummary()}", throwable)
                }
            }
        }
    }

    override suspend fun registerManualVideoPath(path: String) {
        if (path.isBlank()) return

        val storagePath = StoragePath.of(path.canonicalPathOrSelf().toRealCasePath())
        val preferences = appPreferencesDataSource.preferences.first()
        if (!preferences.shouldIgnoreNoMediaFiles && storagePath.value.isInsideNoMediaDirectory()) {
            Logger.info(TAG, "registerManualVideoPath skippedHiddenPath=${storagePath.value.toPrivateLogSummary()}")
            return
        }

        Logger.info(TAG, "registerManualVideoPath path=${storagePath.value.toPrivateLogSummary()}")
        appPreferencesDataSource.update { currentPreferences ->
            val pendingPaths = listOf(storagePath) + currentPreferences.pendingExternalVideoPaths
            currentPreferences.copy(
                pendingExternalVideoPaths = pendingPaths.distinct(),
            )
        }
    }

    // 将文件系统发现但 MediaStore 未收录的路径持久化，确保同步时能兜底
    private suspend fun registerUnindexedPaths(paths: List<StoragePath>) {
        if (paths.isEmpty()) return
        Logger.info(TAG, "registerUnindexedPaths count=${paths.size}")
        appPreferencesDataSource.update {
            // 可信写法放前面，distinct 保留首个即可替换历史脏写法
            it.copy(manualVideoPaths = (paths + it.manualVideoPaths).distinct())
        }
    }

    private suspend fun mergePendingManualVideoPaths() {
        val preferences = appPreferencesDataSource.preferences.first()
        if (preferences.pendingExternalVideoPaths.isEmpty()) return

        Logger.info(
            TAG,
            "mergePendingManualVideoPaths pending=${preferences.pendingExternalVideoPaths.size} manual=${preferences.manualVideoPaths.size}",
        )
        appPreferencesDataSource.update {
            val pendingManualPaths = if (it.shouldIgnoreNoMediaFiles) {
                it.pendingExternalVideoPaths
            } else {
                it.pendingExternalVideoPaths.excludeNoMediaPaths()
            }
            it.copy(
                manualVideoPaths = (pendingManualPaths + it.manualVideoPaths).distinct(),
                pendingExternalVideoPaths = emptyList(),
            )
        }
    }

    private suspend fun pruneStaleManualVideoPaths() {
        val preferences = appPreferencesDataSource.preferences.first()
        val manualVideoPaths = preferences.manualVideoPaths
        if (manualVideoPaths.isEmpty()) return

        // 存储卷不可用时路径会整批读不到，只在根目录仍在的卷上判断存在性
        val availableRoots = if (hasManageExternalStorageAccess()) {
            context.getStorageVolumes().filter(File::exists).map { StoragePath.of(it.path) }
        } else {
            emptyList()
        }

        val visiblePaths = if (preferences.shouldIgnoreNoMediaFiles) {
            manualVideoPaths
        } else {
            manualVideoPaths.excludeNoMediaPaths()
        }
        val survivingPaths = visiblePaths.filter { path ->
            val isMissing = availableRoots.any { root -> path.isInside(root) } && !File(path.value).exists()
            !isMissing
        }
        if (survivingPaths.size == manualVideoPaths.size) return

        Logger.info(TAG, "pruneStaleManualVideoPaths removed=${manualVideoPaths.size - survivingPaths.size}")
        appPreferencesDataSource.update { it.copy(manualVideoPaths = survivingPaths) }
    }

    override fun startSync() {
        if (mediaSyncingJob != null) return

        Logger.info(TAG, "Starting media sync")
        mediaSyncingJob = applicationScope.launch {
            appPreferencesDataSource.preferences
                .map { preferences ->
                    AutomaticMediaSyncSettings(
                        manualVideoPaths = preferences.manualVideoPaths.toSet(),
                        shouldIgnoreNoMediaFiles = preferences.shouldIgnoreNoMediaFiles,
                        scanFolderPaths = preferences.scanFolders,
                    )
                }
                .distinctUntilChanged()
                .onEach(::syncAutomaticMediaSnapshot)
                .launchIn(this)

            consumeMediaStoreChanges()
        }
    }

    private suspend fun syncAutomaticMediaSnapshot(settings: AutomaticMediaSyncSettings) = withContext(dispatcher) {
        syncMutex.withLock {
            if (lastSyncedAutomaticSettings == settings) {
                Logger.debug(TAG, "Skipped redundant automatic sync for already-synced settings")
                return@withLock
            }
            if (shouldSkipAutomaticSyncAfterTargetedRefresh()) {
                Logger.info(TAG, "Skipped automatic sync after targeted refresh")
                return@withLock
            }

            val pathCache = CanonicalStoragePathCache()
            val media = mergeVisibleMedia(
                mediaStoreVideos = getMediaVideo(selection = null, selectionArgs = null, sortOrder = null),
                manuallyDiscoveredPaths = settings.manualVideoPaths,
                shouldIgnoreNoMediaFiles = settings.shouldIgnoreNoMediaFiles,
                scanFolderPaths = settings.scanFolderPaths,
                pathCache = pathCache,
            )
            Logger.info(TAG, "Syncing ${media.size} media entries")
            if (shouldSkipEmptyMediaSnapshot(media)) return@withLock

            updateDirectories(media, pathCache)
            updateMedia(media, pathCache)
            scheduleMediaInfoSync()
            lastSyncedAutomaticSettings = settings
        }
    }

    private suspend fun consumeMediaStoreChanges() {
        val changes = Channel<Uri?>(Channel.UNLIMITED)
        val observer = object : ContentObserver(null) {
            override fun onChange(isSelfChange: Boolean) {
                changes.trySend(null)
            }

            override fun onChange(
                isSelfChange: Boolean,
                uri: Uri?,
            ) {
                changes.trySend(uri)
            }
        }
        context.contentResolver.registerContentObserver(VIDEO_COLLECTION_URI, true, observer)
        try {
            while (true) {
                syncAutomaticMediaChanges(changes.awaitChangeBatch())
            }
        } finally {
            context.contentResolver.unregisterContentObserver(observer)
            changes.close()
        }
    }

    // 固定窗口合并重复通知；null 表示全库变更，不能与超时混淆。
    private suspend fun Channel<Uri?>.awaitChangeBatch(): Set<Uri?> {
        val batch = linkedSetOf(receive())
        withTimeoutOrNull(MEDIA_CHANGE_BATCH_WINDOW_MILLIS) {
            while (true) {
                batch += receive()
            }
        }
        return batch
    }

    private suspend fun syncAutomaticMediaChanges(uris: Set<Uri?>) = withContext(dispatcher) {
        syncMutex.withLock {
            if (shouldSkipAutomaticSyncAfterTargetedRefresh()) {
                Logger.debug(TAG, "Skipped automatic media change after targeted refresh count=${uris.size}")
                return@withLock
            }

            val mediaStoreIds = uris.map { uri ->
                uri?.takeIf { it.isMediaStoreVideoItem() }?.lastPathSegment?.toLongOrNull()
            }
            Logger.debug(TAG, "Automatic media change batch count=${uris.size} full=${null in mediaStoreIds}")
            if (null in mediaStoreIds) {
                syncCurrentMedia()
                return@withLock
            }

            val distinctIds = mediaStoreIds.filterNotNull().distinct()
            var needsDirectoryPrune = false
            val pathCache = CanonicalStoragePathCache()
            for (mediaStoreId in distinctIds) {
                if (syncMediaStoreItem(mediaStoreId, pathCache)) {
                    needsDirectoryPrune = true
                }
            }
            if (needsDirectoryPrune) {
                pruneEmptyDirectories()
            }
        }
    }

    override fun stopSync() {
        mediaSyncingJob?.cancel()
        mediaSyncingJob = null
        deferredAutomaticSyncJob?.cancel()
        deferredAutomaticSyncJob = null
        Logger.info(TAG, "Stopped media sync")
    }

    private fun suppressAutomaticSyncAfterTargetedRefresh() {
        targetedRefreshSuppressUntilMillis = SystemClock.elapsedRealtime() + TARGETED_REFRESH_AUTOMATIC_SYNC_SUPPRESS_MILLIS
        deferredAutomaticSyncJob?.cancel()
        deferredAutomaticSyncJob = null
    }

    private fun shouldSkipAutomaticSyncAfterTargetedRefresh(): Boolean {
        if (SystemClock.elapsedRealtime() > targetedRefreshSuppressUntilMillis) return false
        scheduleDeferredAutomaticSync()
        return true
    }

    private fun scheduleDeferredAutomaticSync() {
        if (deferredAutomaticSyncJob?.isActive == true) return

        deferredAutomaticSyncJob = applicationScope.launch(dispatcher) {
            while (true) {
                val delayMillis = targetedRefreshSuppressUntilMillis - SystemClock.elapsedRealtime()
                if (delayMillis <= 0L) break
                delay(delayMillis)
            }

            syncMutex.withLock {
                Logger.info(TAG, "Running deferred automatic sync after targeted refresh")
                syncCurrentMedia()
            }
        }
    }

    private fun scanPathsAsync(paths: List<String>) {
        applicationScope.launch(dispatcher) {
            runCatching {
                context.scanPaths(paths)
            }.onFailure { throwable ->
                Logger.error(TAG, "Failed to scan paths asynchronously", throwable)
            }
        }
    }

    private suspend fun syncCurrentMedia(
        preloadedMediaStoreVideos: List<MediaVideo>? = null,
        pathCache: CanonicalStoragePathCache = CanonicalStoragePathCache(),
    ) {
        val startTime = System.currentTimeMillis()
        val preferences = appPreferencesDataSource.preferences.first()
        val settings = AutomaticMediaSyncSettings(
            manualVideoPaths = preferences.manualVideoPaths.toSet(),
            shouldIgnoreNoMediaFiles = preferences.shouldIgnoreNoMediaFiles,
            scanFolderPaths = preferences.scanFolders,
        )
        val media = mergeVisibleMedia(
            mediaStoreVideos = preloadedMediaStoreVideos ?: getMediaVideo(selection = null, selectionArgs = null, sortOrder = null),
            manuallyDiscoveredPaths = settings.manualVideoPaths,
            shouldIgnoreNoMediaFiles = settings.shouldIgnoreNoMediaFiles,
            scanFolderPaths = settings.scanFolderPaths,
            pathCache = pathCache,
        )
        Logger.info(TAG, "refresh syncing ${media.size} media entries")
        if (shouldSkipEmptyMediaSnapshot(media)) {
            Logger.debug(TAG, "syncCurrentMedia elapsed=${System.currentTimeMillis() - startTime}ms")
            return
        }

        updateDirectories(media, pathCache)
        updateMedia(media, pathCache)
        scheduleMediaInfoSync()
        lastSyncedAutomaticSettings = settings
        Logger.debug(TAG, "syncCurrentMedia elapsed=${System.currentTimeMillis() - startTime}ms")
    }

    private suspend fun syncPathMedia(path: String) = withContext(dispatcher) {
        val startTime = System.currentTimeMillis()
        val canonicalPath = path.canonicalPathOrSelf()
        val targetFile = File(canonicalPath)
        if (targetFile.isDirectory) {
            syncDirectoryMedia(directory = targetFile, startTime = startTime)
            return@withContext
        }

        val existingByPathBeforeScan = mediumDao.getByPath(canonicalPath)
        val existingState = existingByPathBeforeScan?.let { mediumStateDao.get(it.uriString) }
        if (existingState?.isInRecycleBin == true) {
            Logger.debug(TAG, "syncPathMedia path=${canonicalPath.toPrivateLogSummary()} skippedRecycleBin elapsed=${System.currentTimeMillis() - startTime}ms")
            return@withContext
        }

        val preferences = appPreferencesDataSource.preferences.first()
        if (!preferences.isPathInsideScanFolders(StoragePath.of(canonicalPath))) {
            val didDelete = existingByPathBeforeScan?.let { deleteMedium(it) } ?: false
            Logger.debug(
                TAG,
                "syncPathMedia path=${canonicalPath.toPrivateLogSummary()} outsideScanFolders deleted=$didDelete elapsed=${System.currentTimeMillis() - startTime}ms",
            )
            return@withContext
        }

        val mediaVideo = findPathMediaVideo(canonicalPath)
        if (mediaVideo == null) {
            val didDelete = existingByPathBeforeScan?.let { deleteMedium(it) } ?: false
            Logger.debug(
                TAG,
                "syncPathMedia path=${canonicalPath.toPrivateLogSummary()} missing deleted=$didDelete elapsed=${System.currentTimeMillis() - startTime}ms",
            )
            return@withContext
        }

        val mediaUriString = mediaVideo.uri.toString()
        val existingByUri = if (existingByPathBeforeScan?.uriString == mediaUriString) {
            existingByPathBeforeScan
        } else {
            mediumDao.get(mediaUriString)
        }
        if (existingByPathBeforeScan != null && existingByPathBeforeScan.uriString != mediaUriString) {
            mediumDao.delete(listOf(existingByPathBeforeScan.uriString))
            mediumStateDao.delete(listOf(existingByPathBeforeScan.uriString))
        }

        upsertChangedDirectories(buildDirectoryEntities(listOf(mediaVideo)))
        val mediumEntity = buildMediumEntity(mediaVideo, existingByUri)
        if (mediumEntity != null) {
            if (mediumEntity != existingByUri) {
                mediumDao.upsert(mediumEntity)
            }
            if (mediumEntity.duration <= 0 || mediumEntity.width <= 0 || mediumEntity.height <= 0) {
                mediaInfoSynchronizer.sync(mediumEntity.uriString.toUri())
            }
        }
        Logger.debug(TAG, "syncPathMedia path=${canonicalPath.toPrivateLogSummary()} elapsed=${System.currentTimeMillis() - startTime}ms")
    }

    private suspend fun syncDirectoryMedia(
        directory: File,
        startTime: Long,
    ) {
        val pathCache = CanonicalStoragePathCache()
        val directoryPath = directory.path
        val directoryPrefix = directoryPath.trimEnd(File.separatorChar) + File.separator
        val mediaStoreVideos = getMediaVideo(
            selection = "${MediaStore.Video.Media.DATA} LIKE ?",
            selectionArgs = arrayOf("$directoryPrefix%"),
            sortOrder = null,
        )
        val preferences = appPreferencesDataSource.preferences.first()
        val indexedPaths = mediaStoreVideos.mapTo(HashSet(mediaStoreVideos.size)) { pathCache.resolve(it.data) }
        val unindexedPaths = if (hasManageExternalStorageAccess()) {
            val collected = ArrayList<StoragePath>()
            directory.collectVisibleUnindexedVideoPathsInto(indexedPaths, pathCache, collected)
            collected.filter { path -> preferences.isPathInsideScanFolders(path) }
        } else {
            emptyList()
        }
        registerUnindexedPaths(unindexedPaths)

        val manualVideos = unindexedPaths
            .asSequence()
            .map { path -> File(path.value) }
            .filter(File::exists)
            .filter { it.isVisibleVideoFile() }
            .map { it.toBasicMediaVideo() }
            .toList()
        val media = (mediaStoreVideos + manualVideos)
            .distinctBy { pathCache.resolve(it.data) }
            .filter { mediaVideo -> preferences.isPathInsideScanFolders(pathCache.resolve(mediaVideo.data)) }

        val existingMedia = mediumDao.getAllOnce()
        val existingMediaByUri = existingMedia.associateBy(MediumEntity::uriString)
        val mediaPaths = media.mapTo(HashSet(media.size)) { pathCache.resolve(it.data) }
        val directoryStoragePath = StoragePath.of(directoryPath)
        val candidateRemovable = existingMedia.filter { medium ->
            val mediumStoragePath = pathCache.resolve(medium.path)
            mediumStoragePath.isInside(directoryStoragePath) && mediumStoragePath !in mediaPaths
        }
        val removableUris = if (candidateRemovable.isEmpty()) {
            emptyList()
        } else {
            val candidateUris = candidateRemovable.map(MediumEntity::uriString)
            val recycleBinUris = getStatesByUriChunked(candidateUris)
                .values
                .filter(MediumStateEntity::isInRecycleBin)
                .mapTo(HashSet()) { it.uriString }
            candidateUris.filterNot { it in recycleBinUris }
        }

        if (removableUris.isNotEmpty()) {
            deleteMediaAndStatesChunked(removableUris)
        }

        upsertChangedDirectories(buildDirectoryEntities(media, pathCache))
        val mediumEntities = media.mapNotNull { mediaVideo ->
            buildMediumEntity(
                mediaVideo = mediaVideo,
                existingEntity = existingMediaByUri[mediaVideo.uri.toString()],
                pathCache = pathCache,
            )
        }
        val changedMediumEntities = mediumEntities.filter { entity ->
            existingMediaByUri[entity.uriString] != entity
        }
        if (changedMediumEntities.isNotEmpty()) {
            mediumDao.upsertAll(changedMediumEntities)
        }
        mediumEntities
            .filter { medium -> medium.duration <= 0 || medium.width <= 0 || medium.height <= 0 }
            .forEach { medium -> mediaInfoSynchronizer.sync(medium.uriString.toUri()) }

        Logger.debug(
            TAG,
            "syncDirectoryMedia path=${directoryPath.toPrivateLogSummary()} media=${media.size} removed=${removableUris.size} elapsed=${System.currentTimeMillis() - startTime}ms",
        )
    }

    private fun findPathMediaVideo(path: String): MediaVideo? {
        val mediaStoreVideo = getMediaVideo(
            selection = "${MediaStore.Video.Media.DATA} = ?",
            selectionArgs = arrayOf(path),
            sortOrder = null,
        ).firstOrNull()
        if (mediaStoreVideo != null) return mediaStoreVideo
        if (!hasManageExternalStorageAccess()) return null

        val file = File(path)
        if (!file.exists() || !file.isVisibleVideoFile()) return null
        return file.toBasicMediaVideo()
    }

    // 调用方给的大小写不可信，canonicalPath 只解符号链接不纠正大小写，需要还原文件系统真实写法
    private fun String.toRealCasePath(): String {
        // MediaStore 的 DATA 是 COLLATE NOCASE 且保存真实大小写，命中即可直接采用
        val indexedPath = getMediaVideo(
            selection = "${MediaStore.Video.Media.DATA} = ?",
            selectionArgs = arrayOf(this),
            sortOrder = null,
        ).firstOrNull()?.data
        if (indexedPath != null) return indexedPath

        return resolveRealCaseFromFileSystem()
    }

    // MediaStore 未收录时逐级比对真实目录项，找不到的层级保持原样
    private fun String.resolveRealCaseFromFileSystem(): String {
        var currentDirectory = File(File.separator)
        val realSegments = split(File.separatorChar).filter(String::isNotEmpty).map { segment ->
            val realSegment = runCatching { currentDirectory.list() }.getOrNull()
                ?.firstOrNull { entry -> StoragePath.namesEqual(entry, segment) }
                ?: segment
            currentDirectory = File(currentDirectory, realSegment)
            realSegment
        }
        return File.separator + realSegments.joinToString(File.separator)
    }

    private suspend fun deleteMediaStoreItem(mediaStoreUri: Uri): Boolean {
        val medium = mediumDao.get(mediaStoreUri.toString()) ?: return false
        return deleteMedium(medium)
    }

    private suspend fun deleteMedium(medium: MediumEntity): Boolean {
        val state = mediumStateDao.get(medium.uriString)
        if (state?.isInRecycleBin == true) return false

        mediumDao.delete(listOf(medium.uriString))
        mediumStateDao.delete(listOf(medium.uriString))
        runCatching {
            imageLoader.get().diskCache?.remove(medium.uriString)
        }.onFailure { throwable ->
            Logger.error(TAG, "Failed to clear thumbnail cache for ${medium.uriString.toPrivateLogSummary()}", throwable)
        }
        return true
    }

    private suspend fun syncMediaStoreItem(
        mediaStoreId: Long,
        pathCache: CanonicalStoragePathCache,
    ): Boolean {
        val startTime = System.currentTimeMillis()
        val mediaVideo = getMediaVideo(
            selection = "${MediaStore.Video.Media._ID} = ?",
            selectionArgs = arrayOf(mediaStoreId.toString()),
            sortOrder = null,
        ).firstOrNull()
        if (mediaVideo == null) {
            val mediaStoreUri = ContentUris.withAppendedId(VIDEO_COLLECTION_URI, mediaStoreId)
            val didDelete = deleteMediaStoreItem(mediaStoreUri)
            Logger.debug(TAG, "syncMediaStoreItem id=$mediaStoreId missing deleted=$didDelete elapsed=${System.currentTimeMillis() - startTime}ms")
            return didDelete
        }

        val preferences = appPreferencesDataSource.preferences.first()
        val videoStoragePath = pathCache.resolve(mediaVideo.data)
        if (!preferences.isPathInsideScanFolders(videoStoragePath)) {
            val didDelete = deleteMediaStoreItem(mediaVideo.uri)
            Logger.debug(TAG, "syncMediaStoreItem id=$mediaStoreId outsideScanFolders deleted=$didDelete elapsed=${System.currentTimeMillis() - startTime}ms")
            return didDelete
        }

        val mediaUriString = mediaVideo.uri.toString()
        val existingByUri = mediumDao.get(mediaUriString)
        val existingByPath = mediumDao.getByPath(videoStoragePath.value)
        val pathConflict = existingByPath?.takeIf { it.uriString != mediaUriString }
        val didRemovePathConflict = if (pathConflict != null) deleteMedium(pathConflict) else false
        val mediumEntity = buildMediumEntity(mediaVideo, existingByUri, pathCache) ?: return didRemovePathConflict

        upsertChangedDirectories(buildDirectoryEntities(listOf(mediaVideo), pathCache))
        if (mediumEntity != existingByUri) {
            mediumDao.upsert(mediumEntity)
        }
        if (mediumEntity.duration <= 0 || mediumEntity.width <= 0 || mediumEntity.height <= 0) {
            mediaInfoSynchronizer.sync(mediumEntity.uriString.toUri())
        }

        Logger.debug(TAG, "syncMediaStoreItem id=$mediaStoreId elapsed=${System.currentTimeMillis() - startTime}ms")
        return didRemovePathConflict || (existingByUri != null && existingByUri.parentPath != mediumEntity.parentPath)
    }

    private suspend fun shouldSkipEmptyMediaSnapshot(media: List<MediaVideo>): Boolean {
        if (media.isNotEmpty()) return false

        val existingCount = mediumDao.count()
        if (existingCount == 0) return false

        Logger.info(TAG, "Skipped empty media snapshot existing=$existingCount")
        return true
    }

    private suspend fun mergeVisibleMedia(
        mediaStoreVideos: List<MediaVideo>,
        manuallyDiscoveredPaths: Set<StoragePath>,
        shouldIgnoreNoMediaFiles: Boolean,
        scanFolderPaths: List<StoragePath>,
        pathCache: CanonicalStoragePathCache,
    ): List<MediaVideo> = withContext(dispatcher) {
        val hasAllFilesAccess = hasManageExternalStorageAccess()
        val scopedMediaStoreVideos = if (scanFolderPaths.isEmpty()) {
            mediaStoreVideos
        } else {
            mediaStoreVideos.filter { mediaVideo ->
                pathCache.resolve(mediaVideo.data).isInsideScanFolders(scanFolderPaths)
            }
        }
        val baseManualPaths = if (shouldIgnoreNoMediaFiles || manuallyDiscoveredPaths.isEmpty()) {
            manuallyDiscoveredPaths
        } else {
            manuallyDiscoveredPaths.excludeNoMediaPaths().toSet()
        }
        val effectiveManualPaths = baseManualPaths
            .filterNot(StoragePath::isInsideExcludedSystemDirectory)
            .filter { path -> path.isInsideScanFolders(scanFolderPaths) }
            .toSet()
        if (effectiveManualPaths.isNotEmpty()) {
            Logger.info(TAG, "mergeVisibleMedia manualPaths=${effectiveManualPaths.size}")
        }
        val manuallyDiscoveredVideos = if (hasAllFilesAccess) {
            effectiveManualPaths
                .asSequence()
                .map { path -> File(path.value) }
                .filter(File::exists)
                .filter { it.isVisibleVideoFile() }
                .map { it.toBasicMediaVideo() }
                .toList()
        } else {
            if (effectiveManualPaths.isNotEmpty()) {
                Logger.info(TAG, "mergeVisibleMedia skippedManualPaths=${effectiveManualPaths.size} noAllFilesAccess=true")
            }
            emptyList()
        }

        val combinedVisibleMedia = scopedMediaStoreVideos + manuallyDiscoveredVideos
        Logger.info(
            TAG,
            "mergeVisibleMedia result mediaStore=${scopedMediaStoreVideos.size} manual=${manuallyDiscoveredVideos.size} combined=${combinedVisibleMedia.size} noMedia=$shouldIgnoreNoMediaFiles manageAccess=$hasAllFilesAccess scanFolders=${scanFolderPaths.size}",
        )
        if (!shouldIgnoreNoMediaFiles || !hasAllFilesAccess) {
            return@withContext combinedVisibleMedia
                .distinctBy { pathCache.resolve(it.data) }
                .sortedBy(MediaVideo::data)
        }

        val noMediaVideos = ArrayList<MediaVideo>()
        for (root in collectScanRoots(scanFolderPaths)) {
            root.collectNoMediaVideosInto(
                hasNoMediaAncestor = root.isInsideNoMediaDirectory(),
                target = noMediaVideos,
            )
        }
        if (noMediaVideos.isEmpty()) {
            return@withContext combinedVisibleMedia
                .distinctBy { pathCache.resolve(it.data) }
                .sortedBy(MediaVideo::data)
        }

        Logger.info(TAG, "Found ${noMediaVideos.size} videos inside .nomedia directories")
        return@withContext (combinedVisibleMedia + noMediaVideos)
            .distinctBy { pathCache.resolve(it.data) }
            .sortedBy(MediaVideo::data)
    }

    // 白名单为空时扫描全部存储卷，否则仅扫描白名单目录
    private fun collectScanRoots(scanFolderPaths: List<StoragePath>): List<File> = if (scanFolderPaths.isEmpty()) {
        context.getStorageVolumes()
    } else {
        scanFolderPaths.map { path -> File(path.value) }.filter(File::exists)
    }

    private suspend fun buildRefreshScanTargets(
        pathCache: CanonicalStoragePathCache,
    ): RefreshScanSnapshot {
        val queryStartTime = System.currentTimeMillis()
        val mediaStoreVideos = getMediaVideo(selection = null, selectionArgs = null, sortOrder = null)
        val queryElapsed = System.currentTimeMillis() - queryStartTime
        if (!hasManageExternalStorageAccess()) {
            return RefreshScanSnapshot(
                mediaStoreVideos = mediaStoreVideos,
                additionalScanTargets = emptyList(),
            )
        }

        val indexedPaths = mediaStoreVideos.mapTo(HashSet(mediaStoreVideos.size)) { pathCache.resolve(it.data) }
        val scanFolderPaths = appPreferencesDataSource.preferences.first().scanFolders
        val walkStartTime = System.currentTimeMillis()
        val collected = ArrayList<StoragePath>()
        for (root in collectScanRoots(scanFolderPaths)) {
            root.collectVisibleUnindexedVideoPathsInto(indexedPaths, pathCache, collected)
        }
        val targets = collected.distinct()
        Logger.debug(
            TAG,
            "buildRefreshScanTargets indexed=${indexedPaths.size} targets=${targets.size} queryElapsed=${queryElapsed}ms walkElapsed=${System.currentTimeMillis() - walkStartTime}ms",
        )

        if (targets.isNotEmpty()) {
            Logger.info(TAG, "Refreshing ${targets.size} unindexed video files")
        }
        return RefreshScanSnapshot(
            mediaStoreVideos = mediaStoreVideos,
            additionalScanTargets = targets,
        )
    }

    private suspend fun updateDirectories(
        media: List<MediaVideo>,
        pathCache: CanonicalStoragePathCache? = null,
    ) = withContext(dispatcher) {
        val startTime = System.currentTimeMillis()
        val directories = buildDirectoryEntities(media, pathCache)
        val existingDirectories = directoryDao.getAllOnce()
        val existingByPath = existingDirectories.associateBy { StoragePath.of(it.path) }

        val changedDirectories = directories.filter { directory ->
            existingByPath[StoragePath.of(directory.path)] != directory
        }
        if (changedDirectories.isNotEmpty()) {
            directoryDao.upsertAll(changedDirectories)
        }

        val currentDirectoryPaths = directories.mapTo(HashSet(directories.size)) { StoragePath.of(it.path) }
        val unwantedPaths = existingDirectories
            .filterNot { directory -> StoragePath.of(directory.path) in currentDirectoryPaths }
            .map(DirectoryEntity::path)

        if (unwantedPaths.isNotEmpty()) {
            unwantedPaths.chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE).forEach { chunk ->
                directoryDao.delete(chunk)
            }
        }
        Logger.debug(
            TAG,
            "updateDirectories media=${media.size} directories=${directories.size} changed=${changedDirectories.size} removed=${unwantedPaths.size} elapsed=${System.currentTimeMillis() - startTime}ms",
        )
    }

    private suspend fun upsertChangedDirectories(directories: List<DirectoryEntity>) {
        if (directories.isEmpty()) return
        val existingByPath = directories
            .map(DirectoryEntity::path)
            .distinct()
            .chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE)
            .flatMap { chunk -> directoryDao.getAllByPaths(chunk) }
            .associateBy { StoragePath.of(it.path) }
        val changed = directories.filter { directory ->
            existingByPath[StoragePath.of(directory.path)] != directory
        }
        if (changed.isNotEmpty()) {
            directoryDao.upsertAll(changed)
        }
    }

    private fun buildDirectoryEntities(
        media: List<MediaVideo>,
        pathCache: CanonicalStoragePathCache? = null,
    ): List<DirectoryEntity> {
        if (media.isEmpty()) return emptyList()

        val storageVolumes = context.getStorageVolumes()
        val volumePaths = storageVolumes.mapTo(HashSet(storageVolumes.size)) { StoragePath.of(it.path) }

        // 键按大小写归一去重，值保留规范化后的真实写法，与 MediumEntity.parentPath 对齐。
        val directoryPaths = LinkedHashMap<StoragePath, String>()

        media.forEach { mediaVideo ->
            val resolvedMediaPath = pathCache?.resolve(mediaVideo.data)?.value ?: mediaVideo.data.canonicalPathOrSelf()
            var currentPath = extractParentPath(resolvedMediaPath) ?: return@forEach
            while (currentPath != File.separator) {
                val directoryPath = StoragePath.of(currentPath)
                if (directoryPaths.putIfAbsent(directoryPath, currentPath) != null) break
                if (directoryPath in volumePaths) break
                currentPath = extractParentPath(currentPath) ?: break
            }
        }

        return directoryPaths.map { (_, realPath) ->
            val directory = File(realPath)
            val parentPath = extractParentPath(realPath)?.let { parent -> directoryPaths[StoragePath.of(parent)] } ?: "/"
            DirectoryEntity(
                path = realPath,
                name = directory.name,
                modified = directory.lastModified(),
                parentPath = parentPath,
            )
        }
    }

    private suspend fun pruneEmptyDirectories() {
        val distinctParentPaths = mediumDao.getDistinctParentPaths()
        val keptDirectories = HashSet<StoragePath>(distinctParentPaths.size * 3)
        for (rawParent in distinctParentPaths) {
            var current: StoragePath? = StoragePath.of(rawParent)
            while (current != null) {
                if (!keptDirectories.add(current)) break
                current = current.parent
            }
        }

        val unusedPaths = directoryDao.getAllOnce()
            .filterNot { directory -> StoragePath.of(directory.path) in keptDirectories }
            .map(DirectoryEntity::path)
        if (unusedPaths.isEmpty()) return

        unusedPaths.chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE).forEach { chunk ->
            directoryDao.delete(chunk)
        }
        Logger.debug(TAG, "pruneEmptyDirectories removed=${unusedPaths.size}")
    }

    private fun buildMediumEntity(
        mediaVideo: MediaVideo,
        existingEntity: MediumEntity?,
        pathCache: CanonicalStoragePathCache? = null,
    ): MediumEntity? {
        val rawPath = pathCache?.resolve(mediaVideo.data)?.value ?: mediaVideo.data.canonicalPathOrSelf()
        val parentPath = extractParentPath(rawPath) ?: return null
        val fileName = extractFileName(rawPath)
        val resolvedWidth = mediaVideo.width.takeIf { it > 0 } ?: existingEntity?.width ?: 0
        val resolvedHeight = mediaVideo.height.takeIf { it > 0 } ?: existingEntity?.height ?: 0
        val resolvedDuration = mediaVideo.duration.takeIf { it > 0 } ?: existingEntity?.duration ?: 0L

        if (existingEntity != null) {
            val isUnchanged = existingEntity.path == rawPath &&
                existingEntity.name == fileName &&
                existingEntity.parentPath == parentPath &&
                existingEntity.size == mediaVideo.size &&
                existingEntity.width == resolvedWidth &&
                existingEntity.height == resolvedHeight &&
                existingEntity.duration == resolvedDuration &&
                existingEntity.mediaStoreId == mediaVideo.id &&
                existingEntity.modified == mediaVideo.dateModified
            if (isUnchanged) return existingEntity

            return existingEntity.copy(
                path = rawPath,
                name = fileName,
                size = mediaVideo.size,
                width = resolvedWidth,
                height = resolvedHeight,
                duration = resolvedDuration,
                mediaStoreId = mediaVideo.id,
                modified = mediaVideo.dateModified,
                parentPath = parentPath,
            )
        }

        return MediumEntity(
            uriString = mediaVideo.uri.toString(),
            path = rawPath,
            name = fileName,
            parentPath = parentPath,
            modified = mediaVideo.dateModified,
            size = mediaVideo.size,
            width = resolvedWidth,
            height = resolvedHeight,
            duration = resolvedDuration,
            mediaStoreId = mediaVideo.id,
        )
    }

    private suspend fun updateMedia(
        media: List<MediaVideo>,
        pathCache: CanonicalStoragePathCache? = null,
    ) = withContext(dispatcher) {
        val startTime = System.currentTimeMillis()
        val allMedia = mediumDao.getAllOnce()
        val existingMediaMap = allMedia.associateBy(MediumEntity::uriString)

        if (media.isEmpty() && allMedia.isNotEmpty()) {
            Logger.info(TAG, "Skipped deleting existing media for empty snapshot existing=${allMedia.size}")
            return@withContext
        }

        val mediumEntities = ArrayList<MediumEntity>(media.size)
        val changedMediumEntities = ArrayList<MediumEntity>()
        val currentMediaUris = HashSet<String>(media.size * 2)
        for (mediaVideo in media) {
            val uriString = mediaVideo.uri.toString()
            val existing = existingMediaMap[uriString]
            val entity = buildMediumEntity(
                mediaVideo = mediaVideo,
                existingEntity = existing,
                pathCache = pathCache,
            ) ?: continue
            mediumEntities.add(entity)
            currentMediaUris.add(entity.uriString)
            if (entity !== existing && entity != existing) {
                changedMediumEntities.add(entity)
            }
        }

        if (changedMediumEntities.isNotEmpty()) {
            mediumDao.upsertAll(changedMediumEntities)
        }

        val unwantedMediaUris = allMedia
            .filterNot { it.uriString in currentMediaUris }
            .map(MediumEntity::uriString)

        if (unwantedMediaUris.isEmpty()) {
            Logger.debug(
                TAG,
                "updateMedia media=${media.size} existing=${allMedia.size} changed=${changedMediumEntities.size} removable=0 elapsed=${System.currentTimeMillis() - startTime}ms",
            )
            return@withContext
        }

        val stateByUri = getStatesByUriChunked(unwantedMediaUris)
        val recycleBinUnwantedMediaUris = stateByUri.values
            .filter(MediumStateEntity::isInRecycleBin)
            .mapTo(HashSet()) { it.uriString }
        val removableMediaUris = unwantedMediaUris.filterNot { it in recycleBinUnwantedMediaUris }

        if (removableMediaUris.isEmpty()) {
            Logger.debug(
                TAG,
                "updateMedia media=${media.size} existing=${allMedia.size} changed=${changedMediumEntities.size} removable=0 elapsed=${System.currentTimeMillis() - startTime}ms",
            )
            return@withContext
        }

        deleteMediaAndStatesChunked(removableMediaUris)

        val diskCache = imageLoader.get().diskCache
        if (diskCache != null) {
            removableMediaUris.forEach { uriString ->
                runCatching {
                    diskCache.remove(uriString)
                }.onFailure { throwable ->
                    Logger.error(TAG, "Failed to clear thumbnail cache for ${uriString.toPrivateLogSummary()}", throwable)
                }
            }
        }

        val candidateReleaseSubs = LinkedHashSet<Uri>()
        for (removableMediaUri in removableMediaUris) {
            val mediumState = stateByUri[removableMediaUri] ?: continue
            if (mediumState.externalSubs.isEmpty()) continue
            candidateReleaseSubs.addAll(UriListConverter.fromStringToList(mediumState.externalSubs))
        }
        if (candidateReleaseSubs.isNotEmpty()) {
            val activeExternalSubs = HashSet<Uri>()
            for (serializedSubs in mediumStateDao.getNonEmptyExternalSubs()) {
                activeExternalSubs.addAll(UriListConverter.fromStringToList(serializedSubs))
            }
            for (sub in candidateReleaseSubs) {
                if (sub in activeExternalSubs) continue
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(sub, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.onFailure { throwable ->
                    Logger.error(TAG, "Failed to release subtitle permission for $sub", throwable)
                }
            }
        }
        Logger.debug(
            TAG,
            "updateMedia media=${media.size} existing=${allMedia.size} changed=${changedMediumEntities.size} removable=${removableMediaUris.size} elapsed=${System.currentTimeMillis() - startTime}ms",
        )
    }

    private suspend fun getStatesByUriChunked(uris: List<String>): Map<String, MediumStateEntity> {
        if (uris.isEmpty()) return emptyMap()
        val result = HashMap<String, MediumStateEntity>(uris.size)
        uris.chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE).forEach { chunk ->
            mediumStateDao.getAll(chunk).forEach { state ->
                result[state.uriString] = state
            }
        }
        return result
    }

    private suspend fun deleteMediaAndStatesChunked(uris: List<String>) {
        uris.chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE).forEach { chunk ->
            mediumDao.delete(chunk)
            mediumStateDao.delete(chunk)
        }
    }

    // 只补齐列表必需元数据，避免全库 FFmpeg 流信息拖慢扫描。
    private suspend fun scheduleMediaInfoSync() {
        val startTime = System.currentTimeMillis()
        val syncUris = mediumDao.getUrisNeedingMetadata().map(String::toUri)
        if (syncUris.isNotEmpty()) {
            mediaInfoSynchronizer.syncAll(syncUris)
            Logger.info(TAG, "scheduleMediaInfoSync queued ${syncUris.size} items")
        }
        Logger.debug(TAG, "scheduleMediaInfoSync queued=${syncUris.size} elapsed=${System.currentTimeMillis() - startTime}ms")
    }

    private fun Uri.isMediaStoreVideoItem(): Boolean {
        val collectionUri = VIDEO_COLLECTION_URI
        return scheme == collectionUri.scheme &&
            authority == collectionUri.authority &&
            pathSegments.size == collectionUri.pathSegments.size + 1 &&
            pathSegments.dropLast(1) == collectionUri.pathSegments
    }

    private fun getMediaVideo(
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): List<MediaVideo> {
        val mediaVideos = mutableListOf<MediaVideo>()
        context.contentResolver.query(
            VIDEO_COLLECTION_URI,
            VIDEO_PROJECTION,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndex(MediaStore.Video.Media._ID)
            val dataColumn = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
            val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            val widthColumn = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightColumn = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
            val dateModifiedColumn = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val data = cursor.getString(dataColumn) ?: continue
                if (!File(data).exists()) continue
                mediaVideos.add(
                    MediaVideo(
                        id = id,
                        data = data,
                        duration = cursor.getLong(durationColumn),
                        uri = ContentUris.withAppendedId(VIDEO_COLLECTION_URI, id),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        size = cursor.getLong(sizeColumn),
                        dateModified = cursor.getLong(dateModifiedColumn) * MILLIS_PER_SECOND,
                    ),
                )
            }
        }
        return mediaVideos
    }

    private fun File.collectNoMediaVideosInto(
        hasNoMediaAncestor: Boolean,
        target: MutableList<MediaVideo>,
    ) {
        if (name in EXCLUDED_DIRECTORY_NAMES) return
        val children = runCatching { listFiles() }.getOrNull() ?: return
        val isNoMediaDirectory = hasNoMediaAncestor ||
            children.any {
                it.name.equals(NO_MEDIA_FILE_NAME, ignoreCase = true) && it.isFile
            }

        for (child in children) {
            if (child.isDirectory) {
                child.collectNoMediaVideosInto(isNoMediaDirectory, target)
            } else if (isNoMediaDirectory && child.isVisibleVideoFileName()) {
                target.add(child.toHiddenMediaVideo())
            }
        }
    }

    private fun File.collectVisibleUnindexedVideoPathsInto(
        indexedPaths: Set<StoragePath>,
        pathCache: CanonicalStoragePathCache,
        target: MutableList<StoragePath>,
    ) {
        if (name.equals("Android", ignoreCase = true)) return
        if (name in EXCLUDED_DIRECTORY_NAMES) return

        val children = runCatching { listFiles() }.getOrNull() ?: return
        if (children.any { it.name.equals(NO_MEDIA_FILE_NAME, ignoreCase = true) && it.isFile }) {
            return
        }

        for (child in children) {
            if (child.isDirectory) {
                child.collectVisibleUnindexedVideoPathsInto(indexedPaths, pathCache, target)
            } else if (child.isVisibleVideoFileName()) {
                val storagePath = pathCache.resolve(child.path)
                if (storagePath !in indexedPaths) {
                    target.add(storagePath)
                }
            }
        }
    }

    private fun File.isVisibleVideoFile(): Boolean = isVisibleVideoFileName() && isFile

    private fun File.isVisibleVideoFileName(): Boolean {
        val fileName = name
        if (fileName.startsWith(".trashed-")) return false

        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex < 0 || dotIndex == fileName.lastIndex) return false
        val rawExtension = fileName.substring(dotIndex + 1)
        if (rawExtension.equals(RECYCLE_BIN_EXTENSION, ignoreCase = true)) return true

        val extensionName = rawExtension.lowercase()
        if (extensionName in KNOWN_VIDEO_EXTENSIONS) return true

        val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensionName)
        return mimeType?.startsWith("video/") == true
    }

    // 不使用 MediaMetadataRetriever，避免大文件解析阻塞；缺失元数据交由后台 MediaInfoSynchronizer 补齐。
    private fun File.toBasicMediaVideo(): MediaVideo = MediaVideo(
        id = -path.hashCode().toLong().absoluteValue,
        uri = toUri(),
        size = length(),
        width = 0,
        height = 0,
        data = path,
        duration = 0L,
        dateModified = lastModified(),
    )

    private fun File.toHiddenMediaVideo(): MediaVideo {
        val uri = if (extension.equals(RECYCLE_BIN_EXTENSION, ignoreCase = true)) {
            context.getMediaFileContentUri(path) ?: toUri()
        } else {
            toUri()
        }
        return MediaVideo(
            id = -path.hashCode().toLong().absoluteValue,
            uri = uri,
            size = length(),
            width = 0,
            height = 0,
            data = path,
            duration = 0L,
            dateModified = lastModified(),
        )
    }

    private fun extractParentPath(path: String): String? {
        val normalized = if (path.length > 1 && path.endsWith(File.separatorChar)) {
            path.trimEnd(File.separatorChar)
        } else {
            path
        }
        val lastSlash = normalized.lastIndexOf(File.separatorChar)
        return when {
            lastSlash < 0 -> null
            lastSlash == 0 -> if (normalized.length == 1) null else File.separator
            else -> normalized.substring(0, lastSlash)
        }
    }

    private fun extractFileName(path: String): String {
        val lastSlash = path.lastIndexOf(File.separatorChar)
        return if (lastSlash >= 0) path.substring(lastSlash + 1) else path
    }

    companion object {
        private const val TAG = "LocalMediaSynchronizer"
        private const val NO_MEDIA_FILE_NAME = ".nomedia"
        private const val RECYCLE_BIN_EXTENSION = "optrash"
        private const val MILLIS_PER_SECOND = 1_000L
        private const val MEDIA_CHANGE_BATCH_WINDOW_MILLIS = 500L
        private val KNOWN_VIDEO_EXTENSIONS = setOf(
            "3gp",
            "asf",
            "avi",
            "flv",
            "m2ts",
            "m4v",
            "mkv",
            "mov",
            "mp4",
            "mpeg",
            "mpg",
            "mts",
            "rmvb",
            "ts",
            "webm",
            "wmv",
        )

        val VIDEO_PROJECTION = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
        )
    }
}
