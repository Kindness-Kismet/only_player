package one.only.player.feature.player.service.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.only.player.core.common.PlaybackProgressLog
import one.only.player.core.data.repository.MediaRepository
import one.only.player.feature.player.extensions.positionMs

@UnstableApi
internal class PlaybackProgressDiagnostics(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val playbackStateCoordinator: PlaybackStateCoordinator,
    private val hasReachedReady: (String?) -> Boolean,
) {
    private val serviceId = nextServiceId.incrementAndGet()
    private val pendingSaves = AtomicInteger()

    fun launchSave(mediaItem: MediaItem, positionMs: Long, reason: String) {
        val log = PlaybackProgressLog(
            action = "position.save",
            context = "serviceId=$serviceId mediaId=${PlaybackProgressLog.mediaId(mediaItem.mediaId)} " +
                "positionMs=$positionMs reason=$reason",
        )
        pendingSaves.incrementAndGet()
        val job = scope.launch(CoroutineName("progress-save-${log.operationId}")) {
            log.record("started")
            val playbackStateUri = playbackStateCoordinator.resolvePlaybackStateUri(mediaItem)
            log.record("resolved", "stateId=${PlaybackProgressLog.mediaId(playbackStateUri)}")
            mediaRepository.updateMediumPosition(uri = playbackStateUri, position = positionMs)
        }
        // 即使协程尚未开始就被取消，也保留请求的最终状态。
        job.invokeOnCompletion { cause ->
            log.complete(cause, "pendingSaves=${pendingSaves.decrementAndGet()}")
        }
    }

    fun recordSkippedSave(mediaItem: MediaItem?, positionMs: Long, reason: String) {
        PlaybackProgressLog.event(
            "position.save.skipped",
            "serviceId=$serviceId ${mediaSummary(mediaItem)} positionMs=$positionMs reason=$reason",
        )
    }

    fun record(event: String, player: Player?, details: String = "") {
        val mediaItem = player?.currentMediaItem
        PlaybackProgressLog.event(
            event,
            "serviceId=$serviceId ${mediaSummary(mediaItem)} positionMs=${player?.currentPosition} " +
                "durationMs=${player?.duration} playbackState=${player?.playbackState} " +
                "isPlaying=${player?.isPlaying} playWhenReady=${player?.playWhenReady} " +
                "queueSize=${player?.mediaItemCount} hasReachedReady=${hasReachedReady(mediaItem?.mediaId)} " +
                "pendingSaves=${pendingSaves.get()} $details",
        )
    }

    fun recordResume(mediaItem: MediaItem, resume: String, positionMs: Long?, transitionReason: Int) {
        PlaybackProgressLog.event(
            "resume.selected",
            "serviceId=$serviceId ${mediaSummary(mediaItem)} resume=$resume " +
                "metadataPositionMs=${mediaItem.mediaMetadata.positionMs} resumePositionMs=$positionMs " +
                "transitionReason=$transitionReason",
        )
    }

    private fun mediaSummary(mediaItem: MediaItem?): String {
        val stateKey = mediaItem?.let { playbackStateCoordinator.playbackStateCandidates(it).first() }
        return "mediaId=${PlaybackProgressLog.mediaId(mediaItem?.mediaId)} candidateStateId=${PlaybackProgressLog.mediaId(stateKey)}"
    }

    private companion object {
        val nextServiceId = AtomicLong()
    }
}
