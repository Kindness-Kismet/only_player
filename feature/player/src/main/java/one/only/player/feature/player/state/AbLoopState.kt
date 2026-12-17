package one.only.player.feature.player.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AbLoopEndpoint {
    START,
    END,
}

sealed interface AbLoopFeedback {
    data class BouncedToStart(val startMs: Long) : AbLoopFeedback

    data class Completed(val totalIterations: Int) : AbLoopFeedback

    data class EndpointUpdated(
        val endpoint: AbLoopEndpoint,
        val positionMs: Long,
    ) : AbLoopFeedback
}

@Singleton
@Stable
class AbLoopState @Inject constructor() {
    private var player: Player? = null
    private var observationJob: Job? = null
    private var onActiveChanged: () -> Unit = {}
    private var isSeekingProvider: () -> Boolean = { false }
    private var loopMediaId: String? = null
    private var shouldResumeAtMediaEnd: Boolean = false
    private var shouldPlayAfterBoundary: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isActive && mediaItem?.mediaId != loopMediaId) deactivate()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && player?.playbackState == Player.STATE_ENDED && isActive && shouldPlayAfterBoundary) {
                shouldResumeAtMediaEnd = true
                if (canBounce()) handleReachedEnd(shouldResumePlayback = true)
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason != Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                shouldPlayAfterBoundary = playWhenReady
                if (!playWhenReady) shouldResumeAtMediaEnd = false
                return
            }
            if (player?.playWhenReady == false && isActive && shouldPlayAfterBoundary) {
                shouldResumeAtMediaEnd = true
                if (canBounce()) handleReachedEnd(shouldResumePlayback = true)
            }
        }
    }

    // 服务持有实际播放器与观察任务，界面仅编辑共享区间状态。
    fun bindPlayer(
        nextPlayer: Player,
        scope: CoroutineScope,
        onActiveChanged: () -> Unit,
    ) {
        shouldPlayAfterBoundary = player?.playWhenReady ?: nextPlayer.playWhenReady
        player?.removeListener(playerListener)
        observationJob?.cancel()
        player = nextPlayer
        this.onActiveChanged = onActiveChanged
        nextPlayer.addListener(playerListener)
        onActiveChanged()
        observationJob = scope.launch { observe(nextPlayer) }
    }

    fun release() {
        observationJob?.cancel()
        observationJob = null
        player?.removeListener(playerListener)
        deactivate()
        player = null
        onActiveChanged = {}
        isSeekingProvider = { false }
    }

    fun updateSeekingProvider(provider: () -> Boolean) {
        isSeekingProvider = provider
    }
    var isActive: Boolean by mutableStateOf(false)
        private set

    var startMs: Long by mutableLongStateOf(0L)
        private set

    var endMs: Long by mutableLongStateOf(0L)
        private set

    var activeEnd: AbLoopEndpoint by mutableStateOf(AbLoopEndpoint.START)
        private set

    // 0 表示无限循环；正整数表示总循环轮次
    var loopLimit: Int by mutableIntStateOf(0)
        private set

    var currentIteration: Int by mutableIntStateOf(1)
        private set

    var isPortraitCollapsed: Boolean by mutableStateOf(false)
        private set

    var feedback: AbLoopFeedback? by mutableStateOf(null)
        private set

    var feedbackSequence: Int by mutableIntStateOf(0)
        private set

    var isDraggingHandle: Boolean by mutableStateOf(false)
        private set

    val segmentDurationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)

    fun activate(
        durationMs: Long,
        currentPositionMs: Long,
    ): Boolean {
        val currentPlayer = player ?: return false
        if (!currentPlayer.isCurrentMediaItemSeekable || currentPlayer.currentMediaItem == null) return false
        val safeDuration = resolveDurationMs(durationMs)
        if (safeDuration < MIN_PLAYABLE_DURATION_MS) return false

        val minGap = minGapFor(safeDuration)
        val defaultWindow = (safeDuration / 4L).coerceIn(minGap, DEFAULT_WINDOW_MS).coerceAtMost(safeDuration)
        val clampedCurrent = currentPositionMs.coerceIn(0L, safeDuration)
        val targetStart = if (clampedCurrent + minGap <= safeDuration) {
            clampedCurrent
        } else {
            (safeDuration - defaultWindow).coerceAtLeast(0L)
        }
        val targetEnd = (targetStart + defaultWindow).coerceAtMost(safeDuration)
            .coerceAtLeast((targetStart + minGap).coerceAtMost(safeDuration))

        startMs = targetStart
        endMs = targetEnd
        activeEnd = AbLoopEndpoint.START
        loopLimit = 0
        currentIteration = 1
        isPortraitCollapsed = false
        loopMediaId = currentPlayer.currentMediaItem?.mediaId
        feedback = null
        updateActive(true)
        alignPlaybackWithRange()
        return true
    }

    fun deactivate() {
        updateActive(false)
        loopMediaId = null
        shouldResumeAtMediaEnd = false
        isDraggingHandle = false
        isPortraitCollapsed = false
        currentIteration = 1
        feedback = null
    }

    fun selectEndpoint(endpoint: AbLoopEndpoint) {
        activeEnd = endpoint
    }

    fun updatePortraitCollapsed(isCollapsed: Boolean) {
        isPortraitCollapsed = isCollapsed
    }

    fun updateDraggingHandle(isDragging: Boolean) {
        val isDragCompleted = isDraggingHandle && !isDragging
        isDraggingHandle = isDragging
        if (isDragCompleted) alignPlaybackWithRange()
    }

    fun setStart(
        positionMs: Long,
        durationMs: Long,
        shouldSeekPreview: Boolean = false,
    ) {
        val safeDuration = resolveDurationMs(durationMs)
        if (safeDuration < MIN_PLAYABLE_DURATION_MS) return
        val minGap = minGapFor(safeDuration)
        val maxStart = (endMs - minGap).coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxStart)
        startMs = clamped
        activeEnd = AbLoopEndpoint.START
        if (shouldSeekPreview) {
            player?.seekTo(clamped)
        }
        if (!isDraggingHandle) alignPlaybackWithRange()
    }

    fun setEnd(
        positionMs: Long,
        durationMs: Long,
        shouldSeekPreview: Boolean = false,
    ) {
        val safeDuration = resolveDurationMs(durationMs)
        if (safeDuration < MIN_PLAYABLE_DURATION_MS) return
        val minGap = minGapFor(safeDuration)
        val minEnd = (startMs + minGap).coerceAtMost(safeDuration)
        val clamped = positionMs.coerceIn(minEnd, safeDuration)
        endMs = clamped
        activeEnd = AbLoopEndpoint.END
        if (shouldSeekPreview) {
            val previewPos = (clamped - END_PREVIEW_OFFSET_MS).coerceAtLeast(startMs)
            player?.seekTo(previewPos)
        }
        if (!isDraggingHandle) alignPlaybackWithRange()
    }

    fun setRange(
        newStartMs: Long,
        newEndMs: Long,
        durationMs: Long,
        limit: Int? = null,
        isCollapsed: Boolean? = null,
    ): Boolean {
        val currentPlayer = player ?: return false
        if (!currentPlayer.isCurrentMediaItemSeekable || currentPlayer.currentMediaItem == null) return false
        val safeDuration = resolveDurationMs(durationMs)
        if (safeDuration < MIN_PLAYABLE_DURATION_MS) return false
        val minGap = minGapFor(safeDuration)
        val orderedStart = newStartMs.coerceIn(0L, (safeDuration - minGap).coerceAtLeast(0L))
        val orderedEnd = newEndMs.coerceIn((orderedStart + minGap).coerceAtMost(safeDuration), safeDuration)
        if (orderedEnd <= orderedStart) return false

        startMs = orderedStart
        endMs = orderedEnd
        if (limit != null) {
            loopLimit = limit.coerceAtLeast(0)
            currentIteration = 1
        }
        if (isCollapsed != null) {
            isPortraitCollapsed = isCollapsed
        }
        loopMediaId = currentPlayer.currentMediaItem?.mediaId
        updateActive(true)
        alignPlaybackWithRange()
        return true
    }

    fun nudgeActiveEndpoint(
        deltaMs: Long,
        durationMs: Long,
    ) {
        if (!isActive) return
        when (activeEnd) {
            AbLoopEndpoint.START -> {
                setStart(startMs + deltaMs, durationMs, shouldSeekPreview = true)
                emitFeedback(AbLoopFeedback.EndpointUpdated(AbLoopEndpoint.START, startMs))
            }

            AbLoopEndpoint.END -> {
                setEnd(endMs + deltaMs, durationMs, shouldSeekPreview = true)
                emitFeedback(AbLoopFeedback.EndpointUpdated(AbLoopEndpoint.END, endMs))
            }
        }
    }

    fun markActiveEndpointAtCurrentPosition(durationMs: Long) {
        if (!isActive) return
        val safeDuration = resolveDurationMs(durationMs)
        if (safeDuration < MIN_PLAYABLE_DURATION_MS) return
        val minGap = minGapFor(safeDuration)
        val nowMs = (player?.currentPosition ?: return).coerceIn(0L, safeDuration)

        when (activeEnd) {
            AbLoopEndpoint.START -> {
                val targetStart = nowMs.coerceAtMost((safeDuration - minGap).coerceAtLeast(0L))
                startMs = targetStart
                if (endMs < targetStart + minGap) {
                    endMs = (targetStart + minGap).coerceAtMost(safeDuration)
                }
                emitFeedback(AbLoopFeedback.EndpointUpdated(AbLoopEndpoint.START, startMs))
            }

            AbLoopEndpoint.END -> {
                val targetEnd = nowMs.coerceAtLeast(minGap.coerceAtMost(safeDuration))
                endMs = targetEnd
                if (startMs > targetEnd - minGap) {
                    startMs = (targetEnd - minGap).coerceAtLeast(0L)
                }
                emitFeedback(AbLoopFeedback.EndpointUpdated(AbLoopEndpoint.END, endMs))
            }
        }
        alignPlaybackWithRange()
    }

    fun cycleLoopLimit() {
        val currentIndex = LOOP_LIMIT_PRESETS.indexOf(loopLimit)
        loopLimit = LOOP_LIMIT_PRESETS[(currentIndex + 1) % LOOP_LIMIT_PRESETS.size]
        currentIteration = 1
    }

    fun clearFeedback() {
        feedback = null
    }

    fun debugSnapshot(): String = buildString {
        append("active=").append(isActive)
        append(",startMs=").append(startMs)
        append(",endMs=").append(endMs)
        append(",activeEnd=").append(activeEnd.name)
        append(",limit=").append(loopLimit)
        append(",iteration=").append(currentIteration)
        append(",collapsed=").append(isPortraitCollapsed)
        append(",positionMs=").append(player?.currentPosition ?: 0L)
        append(",isPlaying=").append(player?.isPlaying == true)
        append(",dragging=").append(isDraggingHandle)
    }

    private fun updateActive(isEnabled: Boolean) {
        if (isActive == isEnabled) return
        isActive = isEnabled
        onActiveChanged()
    }

    private fun canBounce(): Boolean = isActive && !isDraggingHandle && !isSeekingProvider()

    // 前方区间与区间内继续播放，滞后区间在启用或端点编辑完成时从 A 开始。
    private fun alignPlaybackWithRange() {
        if (!isActive || isDraggingHandle) return
        val currentPlayer = player ?: return
        if (currentPlayer.currentPosition < endMs) return
        val shouldResumePlayback = shouldResumeAtMediaEnd
        shouldResumeAtMediaEnd = false
        currentIteration = 1
        currentPlayer.seekTo(startMs)
        if (shouldResumePlayback) currentPlayer.play()
        emitFeedback(AbLoopFeedback.BouncedToStart(startMs))
    }

    private suspend fun observe(currentPlayer: Player) {
        while (true) {
            if (canBounce() && shouldResumeAtMediaEnd) {
                handleReachedEnd(shouldResumePlayback = true)
            }
            if (!canBounce() || !currentPlayer.isPlaying) {
                delay(if (isActive) POLL_INTERVAL_ACTIVE_MS else POLL_INTERVAL_IDLE_MS)
                continue
            }
            val remainingMs = endMs - currentPlayer.currentPosition
            if (remainingMs <= 0L) {
                handleReachedEnd(shouldResumePlayback = true)
                delay(POLL_INTERVAL_ACTIVE_MS)
                continue
            }
            val untilEndMs = (remainingMs / currentPlayer.playbackParameters.speed).toLong()
            delay(untilEndMs.coerceIn(1L, POLL_INTERVAL_ACTIVE_MS))
        }
    }

    private fun handleReachedEnd(shouldResumePlayback: Boolean) {
        val currentPlayer = player ?: return
        // 回弹后的过期结束回调按实际位置过滤，确保每次到达 B 只增加一轮。
        if (currentPlayer.currentPosition < endMs) {
            shouldResumeAtMediaEnd = false
            // Media3 的末尾自动暂停可能晚于回弹 seek 到达，只恢复播放意图。
            if (shouldResumePlayback && shouldPlayAfterBoundary && !currentPlayer.playWhenReady) currentPlayer.play()
            return
        }
        shouldResumeAtMediaEnd = false

        if (loopLimit > 0 && currentIteration >= loopLimit) {
            val completedTotal = loopLimit
            deactivate()
            emitFeedback(AbLoopFeedback.Completed(completedTotal))
            return
        }

        currentIteration += 1
        currentPlayer.seekTo(startMs)
        if (shouldResumePlayback) {
            currentPlayer.play()
        }
        emitFeedback(AbLoopFeedback.BouncedToStart(startMs))
    }

    private fun emitFeedback(nextFeedback: AbLoopFeedback) {
        feedback = nextFeedback
        feedbackSequence += 1
    }

    private fun resolveDurationMs(hintDurationMs: Long): Long {
        if (hintDurationMs > 0L) return hintDurationMs
        val playerDuration = player?.duration ?: return 0L
        return if (playerDuration != C.TIME_UNSET && playerDuration > 0L) playerDuration else 0L
    }

    private fun minGapFor(durationMs: Long): Long = MIN_SEGMENT_MS.coerceAtMost((durationMs / 2L).coerceAtLeast(1L))

    companion object {
        const val NUDGE_STEP_MS = 500L
        private const val MIN_PLAYABLE_DURATION_MS = 200L
        private const val MIN_SEGMENT_MS = 1_000L
        private const val DEFAULT_WINDOW_MS = 30_000L
        private const val END_PREVIEW_OFFSET_MS = 1_000L
        private const val POLL_INTERVAL_ACTIVE_MS = 50L
        private const val POLL_INTERVAL_IDLE_MS = 250L
        private val LOOP_LIMIT_PRESETS = listOf(0, 3, 5, 10)
    }
}
