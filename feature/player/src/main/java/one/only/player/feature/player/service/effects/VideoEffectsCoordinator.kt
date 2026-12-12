package one.only.player.feature.player.service.effects

import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.VideoFrameProcessor
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import one.only.player.core.common.Logger
import one.only.player.core.model.DecoderPriority
import one.only.player.core.model.PlayerPreferences
import one.only.player.feature.player.extensions.copy
import one.only.player.feature.player.extensions.isVideoEffectsAvailable

internal class VideoEffectsCoordinator(
    private val scope: CoroutineScope,
    private val currentPreferencesProvider: () -> PlayerPreferences,
    private val currentPlayerProvider: () -> ExoPlayer?,
    initialDecoderPriority: DecoderPriority = DecoderPriority.AUTOMATIC,
) {

    private var currentState = VideoEffectsState(
        filters = VideoFilterPreferences.default(),
        decoderPriority = initialDecoderPriority,
    )
    private var activeDenoiseEffect: VideoDenoiseEffect? = null
    private var activeDebandEffect: VideoDebandEffect? = null
    private var activeSpline36Effect: Spline36ScalerEffect? = null
    private var activeFilterEffect: VideoFiltersEffect? = null
    private var activeColorTemperatureEffect: ColorTemperatureEffect? = null
    private var isCurrentVideoHdr = false
    private var hasRenderedFirstFrameForCurrentItem = false
    private var pendingJob: Job? = null
    private var transition = VideoFilterTransition.default()

    var currentFormat: Format? = null
        private set
    var currentDecoderName: String? = null
        private set
    var activeDecoderPriority: DecoderPriority = initialDecoderPriority
        private set

    val isCurrentHdr: Boolean
        get() = isCurrentVideoHdr

    val isEffectActive: Boolean
        get() = isAvailable() &&
            currentState.filters.shouldCreateEffect() &&
            (
                activeFilterEffect != null ||
                    activeDenoiseEffect != null ||
                    activeDebandEffect != null ||
                    activeSpline36Effect != null ||
                    activeColorTemperatureEffect != null
                )

    fun setDecoderPriority(decoderPriority: DecoderPriority) {
        activeDecoderPriority = decoderPriority
    }

    fun resetForMediaItem(player: ExoPlayer?) {
        currentFormat = null
        currentDecoderName = null
        isCurrentVideoHdr = false
        hasRenderedFirstFrameForCurrentItem = false
        updateAvailability(player ?: return)
    }

    fun resetPipeline() {
        pendingJob?.cancel()
        pendingJob = null
        val viewportWidth = currentState.viewportWidth
        val viewportHeight = currentState.viewportHeight
        currentState = VideoEffectsState(
            filters = VideoFilterPreferences.default(),
            decoderPriority = activeDecoderPriority,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )
        activeDenoiseEffect = null
        activeDebandEffect = null
        activeSpline36Effect = null
        activeFilterEffect = null
        activeColorTemperatureEffect = null
        transition = VideoFilterTransition.default()
    }

    fun setDecoderName(decoderName: String) {
        currentDecoderName = decoderName
    }

    fun onVideoInputFormatChanged(
        player: ExoPlayer?,
        format: Format,
    ) {
        currentFormat = format
        isCurrentVideoHdr = format.isHdrVideoFormat()
        player?.let(::updateAvailability)
    }

    fun markFirstFrameRendered(
        player: ExoPlayer,
        format: Format?,
        preferences: PlayerPreferences,
    ) {
        isCurrentVideoHdr = format?.isHdrVideoFormat() == true
        if (hasRenderedFirstFrameForCurrentItem) return
        hasRenderedFirstFrameForCurrentItem = true
        apply(player, preferences, force = false)
    }

    fun apply(preferences: PlayerPreferences) {
        val player = currentPlayer() ?: return
        apply(player, preferences)
    }

    fun apply(
        player: ExoPlayer,
        preferences: PlayerPreferences,
        force: Boolean = false,
    ) {
        schedule(
            player = player,
            videoFilters = preferences.toVideoFilterPreferences(),
            viewportWidth = currentState.viewportWidth,
            viewportHeight = currentState.viewportHeight,
            delayMs = 0L,
            logPrefix = "Apply",
            force = force,
        )
    }

    fun preview(
        player: ExoPlayer?,
        preferences: PlayerPreferences,
    ) {
        if (player == null) return
        schedule(
            player = player,
            videoFilters = preferences.toVideoFilterPreferences(),
            viewportWidth = currentState.viewportWidth,
            viewportHeight = currentState.viewportHeight,
            delayMs = VIDEO_FILTER_PREVIEW_DELAY_MS,
            logPrefix = "Preview",
        )
    }

    fun setViewportSize(
        player: ExoPlayer?,
        width: Int,
        height: Int,
    ) {
        if (width <= 0 || height <= 0) return
        if (currentState.viewportWidth == width && currentState.viewportHeight == height) return

        val targetPlayer = player ?: currentPlayer()
        val filters = currentPreferencesProvider().toVideoFilterPreferences()
        if (targetPlayer == null || !filters.shouldCreateEffect() || !filters.shouldUseSpline36Scaler) {
            currentState = currentState.copy(viewportWidth = width, viewportHeight = height)
            return
        }

        schedule(
            player = targetPlayer,
            videoFilters = filters,
            viewportWidth = width,
            viewportHeight = height,
            delayMs = 0L,
            logPrefix = "Viewport",
            force = true,
        )
    }

    fun updateAvailability(player: ExoPlayer) {
        val currentMediaItem = player.currentMediaItem ?: return
        val isVideoEffectsAvailable = isAvailable()
        if (currentMediaItem.mediaMetadata.isVideoEffectsAvailable == isVideoEffectsAvailable) return

        player.replaceMediaItem(
            player.currentMediaItemIndex,
            currentMediaItem.copy(isVideoEffectsAvailable = isVideoEffectsAvailable),
        )
        Logger.debug(TAG, "Video effects availability: available=$isVideoEffectsAvailable decoder=$activeDecoderPriority")
    }

    fun isAvailable(): Boolean = shouldApplyVideoEffects(activeDecoderPriority, currentFormat)

    private fun schedule(
        player: ExoPlayer,
        videoFilters: VideoFilterPreferences,
        viewportWidth: Int,
        viewportHeight: Int,
        delayMs: Long,
        logPrefix: String,
        force: Boolean = false,
    ) {
        pendingJob?.cancel()
        val targetState = VideoEffectsState(
            filters = videoFilters,
            decoderPriority = activeDecoderPriority,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            isPipelineInitialized = isAvailable() && videoFilters.shouldCreateEffect(),
        )
        if (!force && currentState == targetState) return

        // 播放器创建时同步初始化管线，确保先于 prepare 执行。
        if (delayMs == 0L) {
            applyScheduledEffects(
                player = player,
                videoFilters = videoFilters,
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                logPrefix = logPrefix,
            )
            return
        }

        pendingJob = scope.launch {
            delay(delayMs)
            applyScheduledEffects(
                player = player,
                videoFilters = videoFilters,
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                logPrefix = logPrefix,
            )
        }.also { job ->
            job.invokeOnCompletion {
                if (pendingJob == job) pendingJob = null
            }
        }
    }

    private fun applyScheduledEffects(
        player: ExoPlayer,
        videoFilters: VideoFilterPreferences,
        viewportWidth: Int,
        viewportHeight: Int,
        logPrefix: String,
    ) {
        val decoderPriority = activeDecoderPriority
        val transitionStartMs = android.os.SystemClock.elapsedRealtime()
        val nextTransition = if (player.playWhenReady) {
            transition.to(
                targetFilters = videoFilters,
                startMs = transitionStartMs,
                durationMs = VIDEO_FILTER_TRANSITION_DURATION_MS,
            )
        } else {
            VideoFilterTransition(
                startFilters = videoFilters,
                targetFilters = videoFilters,
                startMs = transitionStartMs,
            )
        }
        applyEffects(
            player = player,
            videoFilters = videoFilters,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            decoderPriority = decoderPriority,
            nextTransition = nextTransition,
        )
        Logger.debug(
            TAG,
            "$logPrefix video effects: filters=$videoFilters viewport=${viewportWidth}x$viewportHeight effect=$isEffectActive",
        )
    }

    private fun applyEffects(
        player: ExoPlayer,
        videoFilters: VideoFilterPreferences,
        viewportWidth: Int,
        viewportHeight: Int,
        decoderPriority: DecoderPriority,
        nextTransition: VideoFilterTransition,
    ) {
        if (!isAvailable()) {
            currentState = VideoEffectsState(
                filters = videoFilters,
                decoderPriority = decoderPriority,
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
            )
            updateAvailability(player)
            return
        }

        val shouldUseFilter = shouldUseFilterEffect(videoFilters, decoderPriority)
        val shouldUseDenoise = shouldUseFilter && videoFilters.denoise > 0f
        val shouldUseDeband = shouldUseFilter && videoFilters.deband > 0f
        val shouldUseSpline36 = shouldUseFilter && videoFilters.shouldUseSpline36Scaler
        val shouldUseColorTemperature = shouldUseFilter && videoFilters.colorTemperature > 0f
        val hasViewportChangedForSpline36 = shouldUseSpline36 &&
            (currentState.viewportWidth != viewportWidth || currentState.viewportHeight != viewportHeight)

        // 效果链结构不变时复用现有实例，避免滑动条拖动触发管线重建
        val canUpdateActiveEffects = shouldUseFilter &&
            activeFilterEffect != null &&
            (activeDenoiseEffect != null) == shouldUseDenoise &&
            (activeDebandEffect != null) == shouldUseDeband &&
            (activeSpline36Effect != null) == shouldUseSpline36 &&
            (activeColorTemperatureEffect != null) == shouldUseColorTemperature &&
            !hasViewportChangedForSpline36
        if (canUpdateActiveEffects) {
            transition = nextTransition
            activeDenoiseEffect?.updateTransition(nextTransition)
            activeDebandEffect?.updateTransition(nextTransition)
            activeFilterEffect?.updateTransition(nextTransition)
            activeColorTemperatureEffect?.updateTransition(nextTransition)
            currentState = VideoEffectsState(
                filters = videoFilters,
                decoderPriority = decoderPriority,
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                isPipelineInitialized = true,
            )
            refreshPausedFrame(player)
            updateAvailability(player)
            return
        }

        val effects = buildEffects(
            nextTransition = nextTransition,
            decoderPriority = decoderPriority,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )
        val hasOutputPathChanged = currentState.isPipelineInitialized != effects.isNotEmpty()
        transition = if (effects.isEmpty()) VideoFilterTransition.default() else nextTransition
        currentState = VideoEffectsState(
            filters = videoFilters,
            decoderPriority = decoderPriority,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            isPipelineInitialized = effects.isNotEmpty(),
        )
        activeDenoiseEffect = effects.filterIsInstance<VideoDenoiseEffect>().firstOrNull()
        activeDebandEffect = effects.filterIsInstance<VideoDebandEffect>().firstOrNull()
        activeSpline36Effect = effects.filterIsInstance<Spline36ScalerEffect>().firstOrNull()
        activeFilterEffect = effects.filterIsInstance<VideoFiltersEffect>().firstOrNull()
        activeColorTemperatureEffect = effects.filterIsInstance<ColorTemperatureEffect>().firstOrNull()
        player.setVideoEffects(effects)
        // 路径切换由轨道重选重新送帧；同一路径更换效果链才主动刷新。
        if (!hasOutputPathChanged && effects.isNotEmpty()) refreshPausedFrame(player, shouldReloadFrame = true)
        updateAvailability(player)
    }

    private fun refreshPausedFrame(
        player: ExoPlayer,
        shouldReloadFrame: Boolean = false,
    ) {
        if (player.playWhenReady) return
        if (player.playbackState != Player.STATE_READY) return
        // 新效果链需要重新送入当前帧，已有实例只需重绘参数。
        if (!shouldReloadFrame) {
            player.setVideoEffects(VideoFrameProcessor.REDRAW)
            return
        }
        val position = player.currentPosition
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        val targetPosition = duration
            ?.let { (position + PAUSED_FRAME_REFRESH_OFFSET_MS).coerceAtMost(it) }
            ?.takeIf { it != position }
            ?: (position - PAUSED_FRAME_REFRESH_OFFSET_MS).coerceAtLeast(0L)
        if (targetPosition == position) return
        player.seekTo(targetPosition)
        player.seekTo(position)
    }

    private fun buildEffects(
        nextTransition: VideoFilterTransition,
        decoderPriority: DecoderPriority,
        viewportWidth: Int,
        viewportHeight: Int,
    ): List<Effect> {
        val targetFilters = nextTransition.targetFilters
        if (!shouldUseFilterEffect(targetFilters, decoderPriority)) return emptyList()

        val effects = mutableListOf<Effect>()
        if (targetFilters.denoise > 0f) {
            effects += VideoDenoiseEffect(
                transition = nextTransition,
                transitionDurationMs = VIDEO_FILTER_TRANSITION_DURATION_MS,
            )
        }
        if (targetFilters.deband > 0f) {
            effects += VideoDebandEffect(
                transition = nextTransition,
                transitionDurationMs = VIDEO_FILTER_TRANSITION_DURATION_MS,
            )
        }
        if (targetFilters.shouldUseSpline36Scaler) {
            effects += Spline36ScalerEffect(
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
            )
        }
        effects += VideoFiltersEffect(
            transition = nextTransition,
            transitionDurationMs = VIDEO_FILTER_TRANSITION_DURATION_MS,
        )
        if (targetFilters.colorTemperature > 0f) {
            effects += ColorTemperatureEffect(
                transition = nextTransition,
                transitionDurationMs = VIDEO_FILTER_TRANSITION_DURATION_MS,
            )
        }
        return effects
    }

    private fun shouldUseFilterEffect(
        filters: VideoFilterPreferences,
        decoderPriority: DecoderPriority,
    ): Boolean = shouldApplyVideoEffects(decoderPriority) && filters.shouldCreateEffect()

    private fun currentPlayer(): ExoPlayer? = currentPlayerProvider()

    private companion object {
        private const val TAG = "VideoEffectsCoordinator"
        private const val VIDEO_FILTER_PREVIEW_DELAY_MS = 40L
        private const val VIDEO_FILTER_TRANSITION_DURATION_MS = 160L
        private const val PAUSED_FRAME_REFRESH_OFFSET_MS = 50L
    }
}

internal fun PlayerPreferences.toVideoFilterPreferences(): VideoFilterPreferences {
    if (!shouldApplyVideoFilters) return VideoFilterPreferences.default()

    return VideoFilterPreferences(
        shouldApply = true,
        brightness = videoBrightness.coerceIn(PlayerPreferences.MIN_VIDEO_BRIGHTNESS, PlayerPreferences.MAX_VIDEO_BRIGHTNESS),
        contrast = videoContrast.coerceIn(PlayerPreferences.MIN_VIDEO_CONTRAST, PlayerPreferences.MAX_VIDEO_CONTRAST),
        saturation = videoSaturation.coerceIn(PlayerPreferences.MIN_VIDEO_SATURATION, PlayerPreferences.MAX_VIDEO_SATURATION),
        hue = videoHue.coerceIn(PlayerPreferences.MIN_VIDEO_HUE, PlayerPreferences.MAX_VIDEO_HUE),
        gamma = videoGamma.coerceIn(PlayerPreferences.MIN_VIDEO_GAMMA, PlayerPreferences.MAX_VIDEO_GAMMA),
        sharpening = videoSharpening.coerceIn(PlayerPreferences.DEFAULT_VIDEO_SHARPENING, PlayerPreferences.MAX_VIDEO_SHARPENING),
        lineArt = videoLineArt.coerceIn(PlayerPreferences.DEFAULT_VIDEO_LINE_ART, PlayerPreferences.MAX_VIDEO_LINE_ART),
        deband = videoDeband.coerceIn(PlayerPreferences.DEFAULT_VIDEO_DEBAND, PlayerPreferences.MAX_VIDEO_DEBAND),
        denoise = videoDenoise.coerceIn(PlayerPreferences.DEFAULT_VIDEO_DENOISE, PlayerPreferences.MAX_VIDEO_DENOISE),
        colorTemperature = videoColorTemperature.coerceIn(
            PlayerPreferences.DEFAULT_VIDEO_COLOR_TEMPERATURE,
            PlayerPreferences.MAX_VIDEO_COLOR_TEMPERATURE,
        ),
        shouldUseSpline36Scaler = shouldUseSpline36Scaler,
    )
}

internal fun Format.isHdrVideoFormat(): Boolean {
    val transfer = colorInfo?.colorTransfer
    return isDolbyVisionVideoFormat() || transfer == C.COLOR_TRANSFER_ST2084 || transfer == C.COLOR_TRANSFER_HLG
}
