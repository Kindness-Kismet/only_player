package one.only.player.feature.player.smartskip

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.only.player.core.common.Logger
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.SmartSkipRepository
import one.only.player.core.model.SmartSkipMediaDetection
import one.only.player.core.model.Video

// 使用同目录相邻剧集的头尾 5 分钟音频指纹自动识别片头和片尾，并同时缓存两集结果。
@Singleton
class SmartSkipAudioDetector @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val smartSkipRepository: SmartSkipRepository,
) {
    private companion object {
        const val TAG = "SmartSkipAudioDetector"
        const val MAX_NEIGHBORS = 2
        const val MIN_DURATION_RATIO = 0.45
        const val MAX_DURATION_RATIO = 2.20
    }

    private val extractor by lazy { AudioFeatureExtractor(context) }

    suspend fun detectForMedia(
        mediaUri: String,
        folderPath: String,
        durationMs: Long,
        forceRedetect: Boolean = false,
    ): SmartSkipMediaDetection? = withContext(Dispatchers.Default) {
        try {
            if (durationMs < ChapterSmartSkipDetector.MIN_VIDEO_DURATION_MS) return@withContext null
            val folderVideos = mediaRepository.getVideosFromFolderOnce(folderPath)
                .sortedWith(naturalNameComparator())
            val currentIndex = folderVideos.indexOfFirst { it.uriString == mediaUri }
            if (currentIndex < 0) return@withContext null

            val currentVideo = folderVideos[currentIndex]
            val currentMeta = resolveFileMeta(currentVideo)
            if (!forceRedetect) {
                val cached = smartSkipRepository.getDetection(mediaUri)
                if (cached != null && cached.fileLastModified == currentMeta.lastModified && cached.fileSize == currentMeta.size) {
                    return@withContext cached
                }
            }

            val startedMs = android.os.SystemClock.elapsedRealtime()
            val neighbors = selectNeighbors(folderVideos, currentIndex, durationMs)
            Logger.info(TAG, "Start detection uri=$mediaUri folderSize=${folderVideos.size} neighbors=${neighbors.size} force=$forceRedetect")
            if (neighbors.isEmpty()) return@withContext null

            val currentUri = Uri.parse(currentVideo.uriString)
            val currentFp = extractor.extract(currentUri, durationMs) ?: run {
                Logger.info(TAG, "Current fingerprint extraction returned null uri=$mediaUri")
                return@withContext null
            }
            Logger.info(
                TAG,
                "Extracted current fp introFrames=${currentFp.introWindow?.frameCount ?: 0} " +
                    "outroFrames=${currentFp.outroWindow?.frameCount ?: 0} " +
                    "elapsedMs=${android.os.SystemClock.elapsedRealtime() - startedMs}",
            )

            var introMatch: Pair<Long, Long>? = null
            var outroMatch: Pair<Long, Long>? = null
            val updates = ArrayList<SmartSkipMediaDetection>(neighbors.size + 1)
            val now = System.currentTimeMillis()

            for (neighbor in neighbors) {
                val neighborDuration = if (neighbor.duration > 0L) neighbor.duration else durationMs
                val neighborFp = extractor.extract(Uri.parse(neighbor.uriString), neighborDuration) ?: continue
                Logger.info(
                    TAG,
                    "Extracted neighbor=${neighbor.nameWithExtension} " +
                        "introFrames=${neighborFp.introWindow?.frameCount ?: 0} " +
                        "outroFrames=${neighborFp.outroWindow?.frameCount ?: 0}",
                )
                var neighborIntro: Pair<Long, Long>? = null
                var neighborOutro: Pair<Long, Long>? = null

                if (introMatch == null && currentFp.introWindow != null && neighborFp.introWindow != null) {
                    val matched = AudioFingerprintMatcher.match(currentFp.introWindow, neighborFp.introWindow)
                    if (matched != null) {
                        introMatch = matched.firstStartMs to matched.firstEndMs
                        neighborIntro = matched.secondStartMs to matched.secondEndMs
                        Logger.info(
                            TAG,
                            "Intro matched current=${matched.firstStartMs}..${matched.firstEndMs} " +
                                "neighbor=${matched.secondStartMs}..${matched.secondEndMs} " +
                                "bit=${"%.2f".format(matched.avgBitMatchRate)} cos=${"%.2f".format(matched.cosineSimilarity)}",
                        )
                    }
                }
                if (outroMatch == null && currentFp.outroWindow != null && neighborFp.outroWindow != null) {
                    val matched = AudioFingerprintMatcher.match(currentFp.outroWindow, neighborFp.outroWindow)
                    if (matched != null) {
                        outroMatch = matched.firstStartMs to matched.firstEndMs
                        neighborOutro = matched.secondStartMs to matched.secondEndMs
                        Logger.info(
                            TAG,
                            "Outro matched current=${matched.firstStartMs}..${matched.firstEndMs} " +
                                "neighbor=${matched.secondStartMs}..${matched.secondEndMs} " +
                                "bit=${"%.2f".format(matched.avgBitMatchRate)} cos=${"%.2f".format(matched.cosineSimilarity)}",
                        )
                    }
                }

                if (neighborIntro != null || neighborOutro != null) {
                    val neighborMeta = resolveFileMeta(neighbor)
                    val existing = smartSkipRepository.getDetection(neighbor.uriString)
                    updates.add(
                        SmartSkipMediaDetection(
                            mediaUri = neighbor.uriString,
                            fileLastModified = neighborMeta.lastModified,
                            fileSize = neighborMeta.size,
                            introStartMs = neighborIntro?.first ?: existing?.introStartMs,
                            introEndMs = neighborIntro?.second ?: existing?.introEndMs,
                            outroStartMs = neighborOutro?.first ?: existing?.outroStartMs,
                            outroEndMs = neighborOutro?.second ?: existing?.outroEndMs,
                            updatedAt = now,
                        ),
                    )
                }

                if (introMatch != null && outroMatch != null) break
            }

            val result = SmartSkipMediaDetection(
                mediaUri = mediaUri,
                fileLastModified = currentMeta.lastModified,
                fileSize = currentMeta.size,
                introStartMs = introMatch?.first,
                introEndMs = introMatch?.second,
                outroStartMs = outroMatch?.first,
                outroEndMs = outroMatch?.second,
                updatedAt = now,
            )
            updates.add(result)
            smartSkipRepository.saveDetections(updates)
            result
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Smart skip audio detection failed for $mediaUri", error)
            null
        }
    }

    private fun selectNeighbors(
        videos: List<Video>,
        currentIndex: Int,
        durationMs: Long,
    ): List<Video> {
        val candidates = ArrayList<Pair<Int, Video>>()
        for (idx in videos.indices) {
            if (idx == currentIndex) continue
            val candidate = videos[idx]
            if (candidate.duration > 0L) {
                val ratio = candidate.duration.toDouble() / durationMs.toDouble()
                if (ratio !in MIN_DURATION_RATIO..MAX_DURATION_RATIO) continue
            }
            candidates.add(abs(idx - currentIndex) to candidate)
        }
        return candidates
            .sortedBy { it.first }
            .take(MAX_NEIGHBORS)
            .map { it.second }
    }

    private fun resolveFileMeta(video: Video): FileMeta {
        val file = File(video.path)
        return if (file.exists()) {
            FileMeta(lastModified = file.lastModified(), size = file.length())
        } else {
            FileMeta(lastModified = video.dateModified, size = video.size)
        }
    }

    private fun naturalNameComparator(): Comparator<Video> = Comparator { a, b ->
        compareNatural(a.nameWithExtension, b.nameWithExtension)
    }

    private fun compareNatural(first: String, second: String): Int {
        var i = 0
        var j = 0
        while (i < first.length && j < second.length) {
            val c1 = first[i]
            val c2 = second[j]
            if (c1.isDigit() && c2.isDigit()) {
                var end1 = i
                while (end1 < first.length && first[end1].isDigit()) end1 += 1
                var end2 = j
                while (end2 < second.length && second[end2].isDigit()) end2 += 1
                val num1 = first.substring(i, end1).toBigIntegerOrNull()
                val num2 = second.substring(j, end2).toBigIntegerOrNull()
                if (num1 != null && num2 != null && num1 != num2) {
                    return num1.compareTo(num2)
                }
                i = end1
                j = end2
            } else {
                val cmp = c1.lowercaseChar().compareTo(c2.lowercaseChar())
                if (cmp != 0) return cmp
                i += 1
                j += 1
            }
        }
        return first.length.compareTo(second.length)
    }

    private data class FileMeta(
        val lastModified: Long,
        val size: Long,
    )
}
