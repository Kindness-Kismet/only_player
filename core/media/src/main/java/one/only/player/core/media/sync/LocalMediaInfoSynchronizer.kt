package one.only.player.core.media.sync

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import coil3.ImageLoader
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.anilbeesetti.nextlib.mediainfo.AudioStream
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import io.github.anilbeesetti.nextlib.mediainfo.SubtitleStream
import io.github.anilbeesetti.nextlib.mediainfo.VideoStream
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.common.extensions.toPrivateLogSummary
import one.only.player.core.database.dao.MediaMetadataUpdate
import one.only.player.core.database.dao.MediumDao
import one.only.player.core.database.entities.AudioStreamInfoEntity
import one.only.player.core.database.entities.SubtitleStreamInfoEntity
import one.only.player.core.database.entities.VideoStreamInfoEntity

class LocalMediaInfoSynchronizer @Inject constructor(
    private val mediumDao: MediumDao,
    private val imageLoader: Lazy<ImageLoader>,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.IO) private val dispatcher: CoroutineDispatcher,
) : MediaInfoSynchronizer {

    private val pendingSyncUris = LinkedHashSet<String>()
    private val activeSyncUris = HashSet<String>()
    private val pendingWrites = ArrayList<MediaMetadataUpdate>()

    // 记录同一会话内已确认探测失败的文件指纹，显式刷新通过代次立即失效。
    private val probedFingerprints = HashMap<String, CachedProbeFailure>()
    private val probedCacheGeneration = AtomicLong(0L)
    private val mutex = Mutex()
    private var isProcessorRunning = false

    override fun sync(uri: Uri) {
        syncAll(listOf(uri))
    }

    override fun syncAll(uris: List<Uri>) {
        val uriStrings = uris.map(Uri::toString).distinct()
        if (uriStrings.isEmpty()) return

        applicationScope.launch(dispatcher) {
            val shouldStartProcessor = mutex.withLock {
                var hasNewPendingUri = false
                uriStrings.forEach { uriString ->
                    if (uriString in activeSyncUris || uriString in pendingSyncUris) return@forEach

                    pendingSyncUris += uriString
                    hasNewPendingUri = true
                }

                if (hasNewPendingUri && !isProcessorRunning) {
                    isProcessorRunning = true
                    true
                } else {
                    false
                }
            }

            if (shouldStartProcessor) {
                launchProcessor()
            }
        }
    }

    override fun invalidateProbedCache() {
        probedCacheGeneration.incrementAndGet()
        applicationScope.launch(dispatcher) {
            mutex.withLock {
                probedFingerprints.clear()
            }
        }
    }

    override suspend fun clearThumbnailsCache() {
        val loader = imageLoader.get()
        loader.diskCache?.clear()
        loader.memoryCache?.clear()
    }

    override suspend fun clearVideoCache() {
        clearThumbnailsCache()
        withContext(dispatcher) {
            VIDEO_CACHE_DIR_NAMES.forEach { dirName ->
                File(context.cacheDir, dirName).deleteRecursively()
            }
            File(context.filesDir, "thumbnails").deleteRecursively()
        }
    }

    private suspend fun launchProcessor() {
        try {
            applicationScope.launch(dispatcher) {
                processPendingSyncs()
            }
        } catch (throwable: Throwable) {
            mutex.withLock { isProcessorRunning = false }
            throw throwable
        }
    }

    private suspend fun processPendingSyncs() {
        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(MIN_WORKERS, MAX_WORKERS)
        try {
            coroutineScope {
                repeat(workerCount) {
                    launch(dispatcher) {
                        drainQueueWorker()
                    }
                }
            }
        } finally {
            try {
                flushPendingWrites(force = true)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                Logger.error(TAG, "Failed to flush final media info batch", throwable)
            } finally {
                // 在保证执行的 NonCancellable 路径内释放或交接所有权，避免异常/取消导致队列永久卡死。
                withContext(NonCancellable) {
                    val shouldRestart = mutex.withLock {
                        if (pendingSyncUris.isEmpty() || !applicationScope.isActive) {
                            isProcessorRunning = false
                            false
                        } else {
                            true
                        }
                    }
                    if (shouldRestart) {
                        launchProcessor()
                    }
                }
            }
        }
    }

    private suspend fun drainQueueWorker() {
        while (true) {
            val nextUriString = mutex.withLock {
                val next = pendingSyncUris.firstOrNull() ?: return@withLock null
                pendingSyncUris.remove(next)
                activeSyncUris += next
                next
            } ?: return

            try {
                val payload = extractMediaInfoPayload(nextUriString.toUri())
                if (payload != null) {
                    enqueueWriteAndMaybeFlush(payload)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                Logger.error(TAG, "Unexpected error while syncing media info", throwable)
            } finally {
                withContext(NonCancellable) {
                    mutex.withLock {
                        activeSyncUris.remove(nextUriString)
                    }
                }
            }
        }
    }

    private suspend fun enqueueWriteAndMaybeFlush(payload: MediaMetadataUpdate) {
        val batchToFlush = mutex.withLock {
            pendingWrites.add(payload)
            if (pendingWrites.size >= WRITE_BATCH_SIZE || (pendingSyncUris.isEmpty() && activeSyncUris.size <= 1)) {
                ArrayList(pendingWrites).also { pendingWrites.clear() }
            } else {
                null
            }
        }
        if (batchToFlush != null) {
            persistBatch(batchToFlush)
        }
    }

    private suspend fun flushPendingWrites(force: Boolean) {
        val batchToFlush = mutex.withLock {
            if (pendingWrites.isEmpty()) return@withLock null
            if (!force && pendingWrites.size < WRITE_BATCH_SIZE) return@withLock null
            ArrayList(pendingWrites).also { pendingWrites.clear() }
        } ?: return
        persistBatch(batchToFlush)
    }

    private suspend fun persistBatch(batch: List<MediaMetadataUpdate>) {
        if (batch.isEmpty()) return
        try {
            mediumDao.updateMediaInfoWithStreams(batch)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            Logger.error(TAG, "Failed to persist media info batch size=${batch.size}", throwable)
            // 持久化失败时保留有界批次以便下次写入重试，不中断处理器所有权交接。
            mutex.withLock {
                val remainingCapacity = (MAX_PENDING_WRITES_RETENTION - pendingWrites.size).coerceAtLeast(0)
                if (remainingCapacity > 0) {
                    pendingWrites.addAll(batch.take(remainingCapacity))
                }
            }
        }
    }

    // 全部走 FFmpeg，不使用 MediaMetadataRetriever
    private suspend fun extractMediaInfoPayload(uri: Uri): MediaMetadataUpdate? {
        val uriString = uri.toString()
        val generationBeforeProbe = probedCacheGeneration.get()
        val medium = mediumDao.getWithInfo(uriString) ?: return null
        val mediumEntity = medium.mediumEntity
        val needsMetadata = mediumEntity.duration <= 0 || mediumEntity.width <= 0 || mediumEntity.height <= 0
        val needsStreamInfo = medium.videoStreamInfo == null

        if (!needsMetadata && !needsStreamInfo) return null

        val fingerprint = FileFingerprint(modified = mediumEntity.modified, size = mediumEntity.size)
        val wasAlreadyProbed = mutex.withLock {
            val cached = probedFingerprints[uriString]
            cached != null && cached.generation == generationBeforeProbe && cached.fingerprint == fingerprint
        }
        if (wasAlreadyProbed) return null

        // 在应用边界先确认输入可读，避免 nextlib 吞掉 FileNotFoundException 后再抛 NPE 被误判为持久格式错误。
        if (!canOpenMediaSource(uri)) return null

        val mediaInfo = try {
            if (uri.scheme == "file") {
                val path = uri.path ?: throw IllegalArgumentException("No path in file URI: ${uri.toPrivateLogSummary()}")
                MediaInfoBuilder().from(filePath = path).build()
            } else {
                MediaInfoBuilder().from(context = context, uri = uri).build()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            Logger.error(TAG, "Failed to read media info for ${uri.toPrivateLogSummary()}", throwable)
            return null
        }

        if (mediaInfo == null) {
            if (canOpenMediaSource(uri)) {
                recordProbedFingerprint(uriString, fingerprint, generationBeforeProbe)
            }
            return null
        }

        return try {
            val probedDuration = if (needsMetadata) mediaInfo.duration.takeIf { it > 0 } ?: 0L else 0L
            val probedWidth = if (needsMetadata) mediaInfo.videoStream?.frameWidth?.takeIf { it > 0 } ?: 0 else 0
            val probedHeight = if (needsMetadata) mediaInfo.videoStream?.frameHeight?.takeIf { it > 0 } ?: 0 else 0
            val resolvedDuration = if (probedDuration > 0L) probedDuration else mediumEntity.duration
            val resolvedWidth = if (probedWidth > 0) probedWidth else mediumEntity.width
            val resolvedHeight = if (probedHeight > 0) probedHeight else mediumEntity.height
            val probedFormat = if (needsStreamInfo) mediaInfo.format else null

            val payload = if (needsStreamInfo) {
                val videoStreamInfo = mediaInfo.videoStream?.toVideoStreamInfoEntity(mediumEntity.uriString)
                val audioStreamsInfo = mediaInfo.audioStreams.map {
                    it.toAudioStreamInfoEntity(mediumEntity.uriString)
                }
                val subtitleStreamsInfo = mediaInfo.subtitleStreams.map {
                    it.toSubtitleStreamInfoEntity(mediumEntity.uriString)
                }
                MediaMetadataUpdate(
                    uriString = mediumEntity.uriString,
                    path = mediumEntity.path,
                    modified = mediumEntity.modified,
                    size = mediumEntity.size,
                    duration = probedDuration,
                    width = probedWidth,
                    height = probedHeight,
                    format = probedFormat,
                    videoStream = videoStreamInfo,
                    audioStreams = audioStreamsInfo,
                    subtitleStreams = subtitleStreamsInfo,
                )
            } else if (probedDuration > 0L || probedWidth > 0 || probedHeight > 0) {
                MediaMetadataUpdate(
                    uriString = mediumEntity.uriString,
                    path = mediumEntity.path,
                    modified = mediumEntity.modified,
                    size = mediumEntity.size,
                    duration = probedDuration,
                    width = probedWidth,
                    height = probedHeight,
                    format = null,
                    videoStream = null,
                    audioStreams = emptyList(),
                    subtitleStreams = emptyList(),
                )
            } else {
                null
            }

            if (resolvedDuration <= 0 || resolvedWidth <= 0 || resolvedHeight <= 0) {
                recordProbedFingerprint(uriString, fingerprint, generationBeforeProbe)
            }
            Logger.info(TAG, "performSync ok uri=${uri.toPrivateLogSummary()} duration=$resolvedDuration")
            payload
        } finally {
            mediaInfo.release()
        }
    }

    private fun canOpenMediaSource(uri: Uri): Boolean = try {
        if (uri.scheme == "file") {
            val file = uri.path?.let(::File) ?: return false
            file.isFile && file.canRead()
        } else {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        }
    } catch (_: SecurityException) {
        false
    } catch (_: IOException) {
        false
    } catch (_: Exception) {
        false
    }

    private suspend fun recordProbedFingerprint(
        uriString: String,
        fingerprint: FileFingerprint,
        generation: Long,
    ) {
        if (probedCacheGeneration.get() != generation) return
        mutex.withLock {
            if (probedCacheGeneration.get() != generation) return@withLock
            if (probedFingerprints.size >= MAX_PROBED_FINGERPRINT_CACHE) {
                probedFingerprints.clear()
            }
            probedFingerprints[uriString] = CachedProbeFailure(
                fingerprint = fingerprint,
                generation = generation,
            )
        }
    }

    private data class FileFingerprint(
        val modified: Long,
        val size: Long,
    )

    private data class CachedProbeFailure(
        val fingerprint: FileFingerprint,
        val generation: Long,
    )

    companion object {
        private const val TAG = "MediaInfoSynchronizer"
        private const val MIN_WORKERS = 2
        private const val MAX_WORKERS = 4
        private const val WRITE_BATCH_SIZE = 16
        private const val MAX_PENDING_WRITES_RETENTION = 128
        private const val MAX_PROBED_FINGERPRINT_CACHE = 4096
        private val VIDEO_CACHE_DIR_NAMES = setOf(
            "mkv-cues",
            "media_snapshots",
            "subtitles",
        )
    }
}

private fun VideoStream.toVideoStreamInfoEntity(mediumUri: String) = VideoStreamInfoEntity(
    index = index,
    title = title,
    codecName = codecName,
    language = language,
    disposition = disposition,
    bitRate = bitRate,
    frameRate = frameRate,
    frameWidth = frameWidth,
    frameHeight = frameHeight,
    mediumUri = mediumUri,
)

private fun AudioStream.toAudioStreamInfoEntity(mediumUri: String) = AudioStreamInfoEntity(
    index = index,
    title = title,
    codecName = codecName,
    language = language,
    disposition = disposition,
    bitRate = bitRate,
    sampleFormat = sampleFormat,
    sampleRate = sampleRate,
    channels = channels,
    channelLayout = channelLayout,
    mediumUri = mediumUri,
)

private fun SubtitleStream.toSubtitleStreamInfoEntity(mediumUri: String) = SubtitleStreamInfoEntity(
    index = index,
    title = title,
    codecName = codecName,
    language = language,
    disposition = disposition,
    mediumUri = mediumUri,
)
