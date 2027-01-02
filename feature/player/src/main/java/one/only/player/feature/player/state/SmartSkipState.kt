package one.only.player.feature.player.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.data.repository.SmartSkipRepository
import one.only.player.core.model.SmartSkipFolderRule
import one.only.player.core.model.SmartSkipMediaDetection
import one.only.player.core.model.SmartSkipSegment
import one.only.player.core.model.SmartSkipSegmentSource
import one.only.player.core.model.StoragePath
import one.only.player.feature.player.model.extractVideoChapters
import one.only.player.feature.player.smartskip.ChapterSmartSkipDetector
import one.only.player.feature.player.smartskip.SmartSkipAudioDetector

enum class SmartSkipKind {
    INTRO,
    OUTRO,
}

data class SmartSkipUndoPrompt(
    val kind: SmartSkipKind,
    val fromMediaId: String?,
    val fromMediaIndex: Int,
    val fromPositionMs: Long,
    val jumpedToNextItem: Boolean,
    val createdAtElapsedMs: Long,
    val durationMs: Long = SmartSkipState.UNDO_TIMEOUT_MS,
)

// 由 PlayerService 持有的智能跳过状态机，统一解析区间优先级、防重复触发与 5 秒撤销窗口。
@Singleton
@Stable
class SmartSkipState @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val smartSkipRepository: SmartSkipRepository,
    private val mediaRepository: MediaRepository,
    private val audioDetector: SmartSkipAudioDetector,
    private val abLoopState: AbLoopState,
) {
    private var player: Player? = null
    private var scope: CoroutineScope? = null
    private var observationJob: Job? = null
    private var prefJob: Job? = null
    private var mediaDataJob: Job? = null
    private var detectionJob: Job? = null
    private var activeDetectionUri: String? = null
    private var undoExpiryJob: Job? = null

    private var isSeekingProvider: () -> Boolean = { false }
    private var sessionMediaId: String? = null
    private var sessionMediaUri: String? = null
    private var sessionDurationMs: Long = 0L

    private var folderRule: SmartSkipFolderRule? = null
    private var chapterIntro: SmartSkipSegment? = null
    private var chapterOutro: SmartSkipSegment? = null
    private var audioDetection: SmartSkipMediaDetection? = null

    private var introSuppressed = false
    private var outroSuppressed = false
    private var suppressOutroForMediaId: String? = null

    private var internalSeekDepth = 0
    private var internalSeekUntilElapsedMs = 0L
    private var transitionGuardUntilElapsedMs = 0L
    private var hasEvaluatedInitialResumePosition = false
    private var isInternalOutroTransition = false
    private var lastUndoFromMediaIndex = C.INDEX_UNSET

    var isEnabled: Boolean by mutableStateOf(false)
        private set

    var currentFolderPath: StoragePath? by mutableStateOf(null)
        private set

    var currentFolderRuleIntroMs: Long by mutableStateOf(0L)
        private set

    var currentFolderRuleOutroMs: Long by mutableStateOf(0L)
        private set

    var resolvedIntro: SmartSkipSegment? by mutableStateOf(null)
        private set

    var resolvedOutro: SmartSkipSegment? by mutableStateOf(null)
        private set

    var isDetectingAudio: Boolean by mutableStateOf(false)
        private set

    var undoPrompt: SmartSkipUndoPrompt? by mutableStateOf(null)
        private set

    var undoSequence: Int by mutableIntStateOf(0)
        private set

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val activePlayer = player ?: return
            val wasInternalTransition = isInternalOutroTransition
            isInternalOutroTransition = false
            handleMediaTransition(activePlayer, mediaItem, preserveUndoPrompt = wasInternalTransition)
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshChaptersAndResolve()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                refreshDurationIfChanged()
                refreshChaptersAndResolve()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason != Player.DISCONTINUITY_REASON_SEEK) return
            val now = android.os.SystemClock.elapsedRealtime()
            if (internalSeekDepth > 0 || now < internalSeekUntilElapsedMs) return
            handleUserSeek(newPosition.positionMs)
        }
    }

    fun bindPlayer(
        nextPlayer: Player,
        serviceScope: CoroutineScope,
    ) {
        release()
        player = nextPlayer
        scope = serviceScope
        nextPlayer.addListener(playerListener)
        isEnabled = preferencesRepository.playerPreferences.value.isSmartSkipEnabled

        prefJob = serviceScope.launch {
            preferencesRepository.playerPreferences
                .map { it.isSmartSkipEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    isEnabled = enabled
                    if (!enabled) {
                        detectionJob?.cancel()
                        isDetectingAudio = false
                        clearUndoPrompt()
                    } else {
                        maybeTriggerAudioDetection(forceRedetect = false)
                    }
                }
        }

        handleMediaTransition(nextPlayer, nextPlayer.currentMediaItem, preserveUndoPrompt = false)
        observationJob = serviceScope.launch { observeLoop(nextPlayer) }
    }

    fun release() {
        observationJob?.cancel()
        observationJob = null
        prefJob?.cancel()
        prefJob = null
        mediaDataJob?.cancel()
        mediaDataJob = null
        detectionJob?.cancel()
        detectionJob = null
        undoExpiryJob?.cancel()
        undoExpiryJob = null
        player?.removeListener(playerListener)
        player = null
        scope = null
        isSeekingProvider = { false }
        isDetectingAudio = false
        clearUndoPrompt()
    }

    fun updateSeekingProvider(provider: () -> Boolean) {
        isSeekingProvider = provider
    }

    // 显式通知一次用户主动定位（拖动结束、按键步进、章节/标记跳转），立即抑制落点所在区间。
    fun onManualSeekCommitted(targetPositionMs: Long) {
        handleUserSeek(targetPositionMs)
    }

    fun setSmartSkipEnabled(enabled: Boolean) {
        val activeScope = scope ?: return
        isEnabled = enabled
        activeScope.launch {
            preferencesRepository.updatePlayerPreferences { prefs ->
                prefs.copy(isSmartSkipEnabled = enabled)
            }
        }
        if (enabled) {
            maybeTriggerAudioDetection(forceRedetect = false)
        } else {
            detectionJob?.cancel()
            isDetectingAudio = false
            clearUndoPrompt()
        }
    }

    fun updateFolderRule(
        introDurationMs: Long,
        outroDurationMs: Long,
    ) {
        val folder = currentFolderPath ?: return
        val activeScope = scope ?: return
        val safeDuration = resolveCurrentDurationMs()
        val maxManualMs = maxManualRuleDurationMs(safeDuration)
        val clampedIntro = introDurationMs.coerceIn(0L, maxManualMs)
        val clampedOutro = outroDurationMs.coerceIn(0L, maxManualMs)
        val rule = SmartSkipFolderRule(
            folderPath = folder,
            introDurationMs = clampedIntro,
            outroDurationMs = clampedOutro,
            updatedAt = System.currentTimeMillis(),
        )
        folderRule = rule
        currentFolderRuleIntroMs = clampedIntro
        currentFolderRuleOutroMs = clampedOutro
        recomputeResolvedSegments()
        // 编辑中若当前位置正落在新区间内，先抑制以免调节过程立刻弹跳。
        val currentPos = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
        introSuppressed = resolvedIntro?.let { currentPos in it.startMs until it.endMs } == true
        outroSuppressed = resolvedOutro?.let { currentPos in it.startMs..it.endMs } == true
        activeScope.launch {
            smartSkipRepository.saveFolderRule(rule)
        }
    }

    fun clearFolderRule() {
        val folder = currentFolderPath ?: return
        val activeScope = scope ?: return
        folderRule = null
        currentFolderRuleIntroMs = 0L
        currentFolderRuleOutroMs = 0L
        recomputeResolvedSegments()
        activeScope.launch {
            smartSkipRepository.deleteFolderRule(folder)
        }
        maybeTriggerAudioDetection(forceRedetect = false)
    }

    fun redetectAudio() {
        val uri = sessionMediaUri ?: return
        val activeScope = scope ?: return
        audioDetection = null
        recomputeResolvedSegments()
        activeScope.launch {
            smartSkipRepository.deleteDetections(listOf(uri))
            maybeTriggerAudioDetection(forceRedetect = true)
        }
    }

    fun undoLastSkip(): Boolean {
        val prompt = undoPrompt ?: return false
        val activePlayer = player ?: return false
        clearUndoPrompt()
        when (prompt.kind) {
            SmartSkipKind.INTRO -> {
                introSuppressed = true
                performInternalSeek(activePlayer, prompt.fromPositionMs.coerceAtLeast(0L))
                if (!activePlayer.playWhenReady) activePlayer.play()
            }

            SmartSkipKind.OUTRO -> {
                if (prompt.jumpedToNextItem && prompt.fromMediaIndex != C.INDEX_UNSET && prompt.fromMediaIndex < activePlayer.mediaItemCount) {
                    suppressOutroForMediaId = prompt.fromMediaId
                    outroSuppressed = true
                    performInternalSeekToItem(activePlayer, prompt.fromMediaIndex, prompt.fromPositionMs.coerceAtLeast(0L))
                } else {
                    outroSuppressed = true
                    performInternalSeek(activePlayer, prompt.fromPositionMs.coerceAtLeast(0L))
                }
                activePlayer.play()
            }
        }
        return true
    }

    fun dismissUndoPrompt() {
        clearUndoPrompt()
    }

    fun maxManualRuleDurationMs(durationMs: Long = resolveCurrentDurationMs()): Long {
        if (durationMs <= 0L) return MANUAL_MAX_MS
        return min(MANUAL_MAX_MS, (durationMs * MANUAL_MAX_FRACTION).toLong()).coerceAtLeast(0L)
    }

    fun debugSnapshot(): String = buildString {
        append("enabled=").append(isEnabled)
        append(",folder=").append(currentFolderPath?.value.orEmpty())
        append(",ruleIntroMs=").append(currentFolderRuleIntroMs)
        append(",ruleOutroMs=").append(currentFolderRuleOutroMs)
        append(",intro=").append(resolvedIntro?.let { "${it.startMs}..${it.endMs}" } ?: "none")
        append(",introSource=").append(resolvedIntro?.source?.name ?: "NONE")
        append(",outro=").append(resolvedOutro?.let { "${it.startMs}..${it.endMs}" } ?: "none")
        append(",outroSource=").append(resolvedOutro?.source?.name ?: "NONE")
        append(",introSuppressed=").append(introSuppressed)
        append(",outroSuppressed=").append(outroSuppressed)
        append(",detecting=").append(isDetectingAudio)
        append(",undoKind=").append(undoPrompt?.kind?.name ?: "NONE")
        append(",mediaIndex=").append(player?.currentMediaItemIndex ?: -1)
        append(",positionMs=").append(player?.currentPosition?.coerceAtLeast(0L) ?: 0L)
        append(",durationMs=").append(resolveCurrentDurationMs())
    }

    private fun handleMediaTransition(
        activePlayer: Player,
        mediaItem: MediaItem?,
        preserveUndoPrompt: Boolean,
    ) {
        mediaDataJob?.cancel()
        detectionJob?.cancel()
        isDetectingAudio = false

        val nextMediaId = mediaItem?.mediaId
        val nextUri = mediaItem?.localConfiguration?.uri?.toString()
        sessionMediaId = nextMediaId
        sessionMediaUri = nextUri
        sessionDurationMs = resolvePlayerDurationMs(activePlayer)
        folderRule = null
        currentFolderRuleIntroMs = 0L
        currentFolderRuleOutroMs = 0L
        chapterIntro = null
        chapterOutro = null
        audioDetection = null
        introSuppressed = false
        outroSuppressed = nextMediaId != null && nextMediaId == suppressOutroForMediaId
        if (outroSuppressed) suppressOutroForMediaId = null
        transitionGuardUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + TRANSITION_GUARD_MS
        hasEvaluatedInitialResumePosition = false
        if (!preserveUndoPrompt) clearUndoPrompt()
        recomputeResolvedSegments()

        if (nextUri == null) return
        val activeScope = scope ?: return
        mediaDataJob = activeScope.launch {
            loadMediaContextAndObserve(nextUri)
        }
        refreshChaptersAndResolve()
    }

    private suspend fun loadMediaContextAndObserve(mediaUri: String) {
        try {
            val video = mediaRepository.getVideoByUri(mediaUri)
            val canonicalUri = video?.uriString ?: mediaUri
            val resolvedFolder = video?.parentPath?.takeIf(String::isNotBlank)?.let { raw ->
                StoragePath.of(raw.canonicalPathOrSelf())
            }
            if (sessionMediaUri != mediaUri) return
            sessionMediaUri = canonicalUri
            if (sessionDurationMs <= 0L && (video?.duration ?: 0L) > 0L) {
                sessionDurationMs = video!!.duration
            }
            currentFolderPath = resolvedFolder
            Logger.info(
                TAG,
                "Loaded context uri=$canonicalUri folder=${resolvedFolder?.value} durationMs=$sessionDurationMs",
            )

            if (resolvedFolder != null) {
                folderRule = smartSkipRepository.getFolderRule(resolvedFolder)
                currentFolderRuleIntroMs = folderRule?.introDurationMs ?: 0L
                currentFolderRuleOutroMs = folderRule?.outroDurationMs ?: 0L
            }
            audioDetection = smartSkipRepository.getDetection(canonicalUri)
            recomputeResolvedSegments()
            maybeTriggerAudioDetection(forceRedetect = false)

            if (resolvedFolder != null) {
                smartSkipRepository.observeFolderRule(resolvedFolder).collect { latest ->
                    if (sessionMediaUri != canonicalUri) return@collect
                    folderRule = latest
                    currentFolderRuleIntroMs = latest?.introDurationMs ?: 0L
                    currentFolderRuleOutroMs = latest?.outroDurationMs ?: 0L
                    recomputeResolvedSegments()
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to load smart skip context for $mediaUri", error)
        }
    }

    private fun maybeTriggerAudioDetection(forceRedetect: Boolean) {
        if (!isEnabled) return
        val uri = sessionMediaUri ?: return
        val folder = currentFolderPath?.value ?: return
        val durationMs = resolveCurrentDurationMs()
        if (durationMs < ChapterSmartSkipDetector.MIN_VIDEO_DURATION_MS) return

        val needIntro = (folderRule?.introDurationMs ?: 0L) <= 0L && chapterIntro == null
        val needOutro = (folderRule?.outroDurationMs ?: 0L) <= 0L && chapterOutro == null
        if (!forceRedetect && !needIntro && !needOutro) return

        val activeScope = scope ?: return
        if (!forceRedetect && detectionJob?.isActive == true && activeDetectionUri == uri) return
        Logger.info(TAG, "Trigger audio detection uri=$uri folder=$folder durationMs=$durationMs force=$forceRedetect")
        detectionJob?.cancel()
        activeDetectionUri = uri
        detectionJob = activeScope.launch {
            isDetectingAudio = true
            try {
                val detected = audioDetector.detectForMedia(
                    mediaUri = uri,
                    folderPath = folder,
                    durationMs = durationMs,
                    forceRedetect = forceRedetect,
                )
                if (sessionMediaUri == uri) {
                    audioDetection = detected
                    recomputeResolvedSegments()
                }
            } finally {
                if (activeDetectionUri == uri) {
                    activeDetectionUri = null
                }
                if (sessionMediaUri == uri) {
                    isDetectingAudio = false
                }
            }
        }
    }

    private fun refreshChaptersAndResolve() {
        val activePlayer = player ?: return
        val durationMs = resolvePlayerDurationMs(activePlayer)
        if (durationMs <= 0L) return
        val chapters = activePlayer.extractVideoChapters()
        val match = ChapterSmartSkipDetector.detectFromChapters(chapters, durationMs)
        chapterIntro = match.intro
        chapterOutro = match.outro
        recomputeResolvedSegments()
    }

    private fun refreshDurationIfChanged() {
        val activePlayer = player ?: return
        val latestDuration = resolvePlayerDurationMs(activePlayer)
        if (latestDuration > 0L && latestDuration != sessionDurationMs) {
            sessionDurationMs = latestDuration
            recomputeResolvedSegments()
            maybeTriggerAudioDetection(forceRedetect = false)
        }
    }

    private fun recomputeResolvedSegments() {
        val durationMs = resolveCurrentDurationMs()
        if (durationMs <= 0L) {
            resolvedIntro = null
            resolvedOutro = null
            return
        }

        val ruleIntro = (folderRule?.introDurationMs ?: 0L)
            .takeIf { it > 0L }
            ?.coerceAtMost(maxManualRuleDurationMs(durationMs))
            ?.takeIf { it >= MIN_RULE_SEGMENT_MS }
            ?.let { SmartSkipSegment(0L, it, SmartSkipSegmentSource.FOLDER_RULE) }

        val ruleOutro = (folderRule?.outroDurationMs ?: 0L)
            .takeIf { it > 0L }
            ?.coerceAtMost(maxManualRuleDurationMs(durationMs))
            ?.takeIf { it >= MIN_RULE_SEGMENT_MS }
            ?.let {
                val startMs = (durationMs - it).coerceAtLeast(0L)
                SmartSkipSegment(startMs, durationMs, SmartSkipSegmentSource.FOLDER_RULE)
            }

        val detectedIntro = audioDetection?.let { det ->
            val s = det.introStartMs ?: return@let null
            val e = det.introEndMs ?: return@let null
            if (e > s && s >= 0L && e <= durationMs) {
                SmartSkipSegment(s, e, SmartSkipSegmentSource.AUDIO_MATCH)
            } else {
                null
            }
        }

        val detectedOutro = audioDetection?.let { det ->
            val s = det.outroStartMs ?: return@let null
            val e = det.outroEndMs ?: return@let null
            if (e > s && s >= 0L && e <= durationMs) {
                SmartSkipSegment(s, e, SmartSkipSegmentSource.AUDIO_MATCH)
            } else {
                null
            }
        }

        resolvedIntro = ruleIntro ?: chapterIntro ?: detectedIntro
        val candidateOutro = ruleOutro ?: chapterOutro ?: detectedOutro
        resolvedOutro = candidateOutro?.takeIf { outro ->
            val introEnd = resolvedIntro?.endMs ?: 0L
            outro.startMs > introEnd
        }
    }

    private fun handleUserSeek(targetPositionMs: Long) {
        val intro = resolvedIntro
        if (intro != null && targetPositionMs in intro.startMs until intro.endMs) {
            introSuppressed = true
        }
        val outro = resolvedOutro
        if (outro != null && targetPositionMs in outro.startMs..outro.endMs) {
            outroSuppressed = true
        }
    }

    private suspend fun observeLoop(activePlayer: Player) {
        while (true) {
            if (!isEnabled || abLoopState.isActive || isSeekingProvider() || !activePlayer.isPlaying) {
                delay(POLL_IDLE_MS)
                continue
            }
            if (activePlayer.playbackState != Player.STATE_READY ||
                android.os.SystemClock.elapsedRealtime() < transitionGuardUntilElapsedMs
            ) {
                delay(POLL_IDLE_MS)
                continue
            }
            val durationMs = resolvePlayerDurationMs(activePlayer)
            if (durationMs <= 0L) {
                delay(POLL_IDLE_MS)
                continue
            }
            val positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
            if (!hasEvaluatedInitialResumePosition && (resolvedIntro != null || resolvedOutro != null)) {
                hasEvaluatedInitialResumePosition = true
                // 恢复播放若已停在片尾或片头中段，抑制首次自动跳过避免直接切集或打断观看。
                if (resolvedOutro?.let { positionMs >= it.startMs } == true) {
                    outroSuppressed = true
                }
                if (resolvedIntro?.let { positionMs > it.startMs + RESUME_INTRO_GRACE_MS && positionMs < it.endMs } == true) {
                    introSuppressed = true
                }
            }
            checkAndSkipIfNeeded(activePlayer, positionMs, durationMs)
            delay(POLL_ACTIVE_MS)
        }
    }

    private fun checkAndSkipIfNeeded(
        activePlayer: Player,
        positionMs: Long,
        durationMs: Long,
    ) {
        val intro = resolvedIntro
        if (!introSuppressed && intro != null && positionMs >= intro.startMs && positionMs < intro.endMs - SKIP_GUARD_MARGIN_MS) {
            introSuppressed = true
            val fromIndex = activePlayer.currentMediaItemIndex
            val fromId = sessionMediaId
            val hasActiveCrossEpisodeOutroUndo = undoPrompt?.let {
                it.kind == SmartSkipKind.OUTRO && it.jumpedToNextItem
            } == true
            performInternalSeek(activePlayer, intro.endMs)
            // 跨集跳过片尾后紧接着自动跳新集片头时，保留上一集片尾的撤销入口。
            if (!hasActiveCrossEpisodeOutroUndo) {
                showUndoPrompt(
                    SmartSkipUndoPrompt(
                        kind = SmartSkipKind.INTRO,
                        fromMediaId = fromId,
                        fromMediaIndex = fromIndex,
                        fromPositionMs = positionMs,
                        jumpedToNextItem = false,
                        createdAtElapsedMs = android.os.SystemClock.elapsedRealtime(),
                    ),
                )
            }
            return
        }

        val outro = resolvedOutro
        if (!outroSuppressed && outro != null && positionMs >= outro.startMs && positionMs < outro.endMs - SKIP_GUARD_MARGIN_MS) {
            outroSuppressed = true
            val fromIndex = activePlayer.currentMediaItemIndex
            val fromId = sessionMediaId
            val hasPostCredits = outro.endMs < durationMs - POST_CREDITS_GAP_MS
            when {
                hasPostCredits -> {
                    performInternalSeek(activePlayer, outro.endMs)
                    showUndoPrompt(
                        SmartSkipUndoPrompt(
                            kind = SmartSkipKind.OUTRO,
                            fromMediaId = fromId,
                            fromMediaIndex = fromIndex,
                            fromPositionMs = positionMs,
                            jumpedToNextItem = false,
                            createdAtElapsedMs = android.os.SystemClock.elapsedRealtime(),
                        ),
                    )
                }

                activePlayer.hasNextMediaItem() -> {
                    lastUndoFromMediaIndex = fromIndex
                    isInternalOutroTransition = true
                    showUndoPrompt(
                        SmartSkipUndoPrompt(
                            kind = SmartSkipKind.OUTRO,
                            fromMediaId = fromId,
                            fromMediaIndex = fromIndex,
                            fromPositionMs = positionMs,
                            jumpedToNextItem = true,
                            createdAtElapsedMs = android.os.SystemClock.elapsedRealtime(),
                        ),
                    )
                    activePlayer.seekToNextMediaItem()
                }

                activePlayer.repeatMode == Player.REPEAT_MODE_ONE -> {
                    performInternalSeek(activePlayer, 0L)
                    showUndoPrompt(
                        SmartSkipUndoPrompt(
                            kind = SmartSkipKind.OUTRO,
                            fromMediaId = fromId,
                            fromMediaIndex = fromIndex,
                            fromPositionMs = positionMs,
                            jumpedToNextItem = false,
                            createdAtElapsedMs = android.os.SystemClock.elapsedRealtime(),
                        ),
                    )
                }

                else -> {
                    // 单视频或队列末集停在结尾前，保留 5 秒撤销窗口避免直接退出播放页。
                    val holdPos = (durationMs - END_HOLD_MARGIN_MS).coerceAtLeast(outro.startMs)
                    performInternalSeek(activePlayer, holdPos)
                    activePlayer.pause()
                    showUndoPrompt(
                        SmartSkipUndoPrompt(
                            kind = SmartSkipKind.OUTRO,
                            fromMediaId = fromId,
                            fromMediaIndex = fromIndex,
                            fromPositionMs = positionMs,
                            jumpedToNextItem = false,
                            createdAtElapsedMs = android.os.SystemClock.elapsedRealtime(),
                        ),
                    )
                }
            }
        }
    }

    private fun performInternalSeek(activePlayer: Player, targetMs: Long) {
        internalSeekDepth += 1
        internalSeekUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + INTERNAL_SEEK_GRACE_MS
        try {
            activePlayer.seekTo(targetMs)
        } finally {
            internalSeekDepth = (internalSeekDepth - 1).coerceAtLeast(0)
        }
    }

    private fun performInternalSeekToItem(
        activePlayer: Player,
        mediaIndex: Int,
        targetMs: Long,
    ) {
        internalSeekDepth += 1
        internalSeekUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + INTERNAL_SEEK_GRACE_MS
        try {
            activePlayer.seekTo(mediaIndex, targetMs)
        } finally {
            internalSeekDepth = (internalSeekDepth - 1).coerceAtLeast(0)
        }
    }

    private fun showUndoPrompt(prompt: SmartSkipUndoPrompt) {
        undoPrompt = prompt
        undoSequence += 1
        undoExpiryJob?.cancel()
        val activeScope = scope ?: return
        undoExpiryJob = activeScope.launch {
            delay(prompt.durationMs)
            if (undoPrompt == prompt) {
                undoPrompt = null
            }
        }
    }

    private fun clearUndoPrompt() {
        undoExpiryJob?.cancel()
        undoExpiryJob = null
        undoPrompt = null
    }

    private fun resolveCurrentDurationMs(): Long {
        val activePlayer = player
        val live = if (activePlayer != null) resolvePlayerDurationMs(activePlayer) else 0L
        return if (live > 0L) live else sessionDurationMs
    }

    private fun resolvePlayerDurationMs(activePlayer: Player): Long {
        val raw = activePlayer.duration
        return if (raw != C.TIME_UNSET && raw > 0L) raw else 0L
    }

    companion object {
        private const val TAG = "SmartSkipState"
        const val UNDO_TIMEOUT_MS = 5_000L
        private const val MANUAL_MAX_MS = 600_000L
        private const val MANUAL_MAX_FRACTION = 0.40
        private const val MIN_RULE_SEGMENT_MS = 1_000L
        private const val SKIP_GUARD_MARGIN_MS = 1_200L
        private const val POST_CREDITS_GAP_MS = 3_000L
        private const val END_HOLD_MARGIN_MS = 300L
        private const val INTERNAL_SEEK_GRACE_MS = 450L
        private const val TRANSITION_GUARD_MS = 500L
        private const val RESUME_INTRO_GRACE_MS = 5_000L
        private const val POLL_ACTIVE_MS = 200L
        private const val POLL_IDLE_MS = 300L
    }
}
