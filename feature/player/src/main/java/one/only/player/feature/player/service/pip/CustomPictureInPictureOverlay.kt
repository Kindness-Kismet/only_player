package one.only.player.feature.player.service.pip

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt
import one.only.player.core.common.Logger
import one.only.player.core.model.CustomPictureInPictureStyle
import one.only.player.core.ui.R as coreUiR
import one.only.player.feature.player.PlayerActivity
import one.only.player.feature.player.R

// 自绘悬浮画中画：支持四套样式、120fps 控件显隐尺寸过渡动画与横竖屏/满屏边界自适应。
@OptIn(UnstableApi::class)
internal class CustomPictureInPictureOverlay(
    private val context: Context,
    private val onStopPlayback: () -> Unit,
    private val isDarkTheme: () -> Boolean,
    private val resolveStyle: () -> CustomPictureInPictureStyle,
) {
    companion object {
        private const val TAG = "CustomPipOverlay"
        private const val CONTROLS_HIDE_DELAY_MS = 3200L
        private const val PROGRESS_POLL_INTERVAL_MS = 250L
        private const val TRANSITION_DURATION_MS = 285L
        private const val MICRO_EXPAND_DURATION_MS = 305L
        private const val FULL_SPAN_PULSE_DURATION_MS = 240L
        private const val FULL_SPAN_PULSE_PEAK_FRACTION = 0.38f
        private const val FULL_SPAN_PULSE_MIN_SCALE = 0.986f
        private const val SUBTITLE_BOTTOM_DEFAULT_FRACTION = 0.07f
        private const val SUBTITLE_BOTTOM_HUD_EXPANDED_FRACTION = 0.26f

        private val EASE_OUT_EXPO = PathInterpolator(0.22f, 1f, 0.36f, 1f)
        private val ARGB_EVALUATOR = ArgbEvaluator()
    }

    private data class StyleSignature(
        val style: CustomPictureInPictureStyle,
        val isDockSideMode: Boolean,
        val detachedPlacement: DetachedIslandPlacement,
    )

    private val overlayContext: Context = createOverlayContext(context)
    private val windowManager: WindowManager = overlayContext.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val density: Float
        get() = overlayContext.resources.displayMetrics.density

    private var rootView: PipWindowLayout? = null
    private var windowLayoutParams: WindowManager.LayoutParams? = null
    private var videoContainerView: FrameLayout? = null
    private var videoUnderlayView: View? = null
    private var playerView: PlayerView? = null

    private var mainCardView: PipClipCardLayout? = null
    private var detachedIslandCardView: PipClipCardLayout? = null
    private var dockControlsView: View? = null
    private var passiveProgressView: PipPassiveProgressView? = null
    private var hudOverlayView: View? = null
    private var hudTopRowView: View? = null
    private var hudCenterRowView: View? = null
    private var hudBottomColView: View? = null
    private var cornerBarView: View? = null
    private var shutterTopWingView: View? = null
    private var shutterBottomWingView: View? = null

    private var seekBarView: PipSeekBarView? = null
    private var timeTextView: TextView? = null
    private var durationTextView: TextView? = null
    private var titleTextView: TextView? = null
    private var playPauseButtonView: ImageButton? = null
    private var subtitleButtonView: ImageButton? = null
    private val interactiveButtons = mutableListOf<View>()
    private val chromeContainers = mutableListOf<View>()

    private var attachedPlayer: Player? = null
    private var playerListener: Player.Listener? = null
    private var activeStyle: CustomPictureInPictureStyle = CustomPictureInPictureStyle.DOCK_MORPH
    private var builtSignature: StyleSignature? = null
    private var currentGeometry: PipSchemeGeometry? = null

    private var userVideoWidthPx: Int = 0
    private var anchorVideoX: Int = 0
    private var anchorVideoY: Int = 0
    private var areControlsVisible = true
    private var transitionFraction = 1f
    private var isSubtitlesVisible = true
    private var isScrubbingProgress = false
    private var isConfigurationCallbackRegistered = false
    private var transitionAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null

    private val hideControlsRunnable = Runnable { setControlsVisible(isVisible = false, shouldAnimate = true) }
    private val progressUpdateRunnable = object : Runnable {
        override fun run() {
            if (rootView == null || isScrubbingProgress) return
            val needsPassiveUpdates = activeStyle == CustomPictureInPictureStyle.DOCK_MORPH && !areControlsVisible
            if (!areControlsVisible && !needsPassiveUpdates) return
            syncPlaybackProgress()
            mainHandler.postDelayed(this, PROGRESS_POLL_INTERVAL_MS)
        }
    }

    private val configurationCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            mainHandler.post {
                if (rootView == null) return@post
                cancelRunningAnimations()
                applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = true)
            }
        }

        override fun onLowMemory() = Unit
    }

    fun show(player: Player): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        activeStyle = resolveStyle()
        if (rootView != null) {
            applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = true)
            attachPlayer(player)
            showControlsTemporarily(shouldAnimate = false)
            return true
        }

        val safe = currentSafeBounds()
        userVideoWidthPx = CustomPipLayoutEngine.clampVideoWidth(
            desiredWidth = dp(CustomPipMetrics.DEFAULT_VIDEO_WIDTH_DP),
            safeBounds = safe,
            density = density,
        )
        val initialVideoH = CustomPipLayoutEngine.videoHeightFor(userVideoWidthPx)
        anchorVideoX = (safe.right - userVideoWidthPx).coerceAtLeast(safe.left)
        anchorVideoY = (safe.bottom - initialVideoH - dp(36)).coerceAtLeast(safe.top)
        areControlsVisible = true
        transitionFraction = 1f

        val host = PipWindowLayout(overlayContext).apply {
            contentDescription = context.getString(coreUiR.string.custom_pip_drag)
        }
        val geometry = computeCurrentGeometry()
        currentGeometry = geometry
        buildStyleChrome(host, geometry)
        val settledRect = geometry.expandedWindowRect
        applySettledLayout(geometry = geometry, isExpanded = true)
        val params = createLayoutParams(settledRect)

        return try {
            windowManager.addView(host, params)
            rootView = host
            windowLayoutParams = params
            registerConfigurationCallbacks()
            attachPlayer(player)
            showControlsTemporarily(shouldAnimate = false)
            true
        } catch (exception: RuntimeException) {
            Logger.error(TAG, "Failed to show custom picture-in-picture overlay", exception)
            clearViewReferences()
            false
        }
    }

    fun replacePlayer(player: Player) {
        if (rootView == null) return
        attachPlayer(player)
    }

    fun updateStyle(style: CustomPictureInPictureStyle) {
        if (activeStyle == style) return
        activeStyle = style
        if (rootView == null) return
        mainHandler.post {
            if (rootView == null) return@post
            cancelRunningAnimations()
            applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = true)
            showControlsTemporarily(shouldAnimate = false)
        }
    }

    fun refreshTheme() {
        if (rootView == null) return
        mainHandler.post {
            if (rootView == null) return@post
            cancelRunningAnimations()
            applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = true)
        }
    }

    fun dismiss() {
        cancelRunningAnimations()
        mainHandler.removeCallbacks(hideControlsRunnable)
        mainHandler.removeCallbacks(progressUpdateRunnable)
        unregisterConfigurationCallbacks()
        attachedPlayer?.let { player ->
            playerListener?.let(player::removeListener)
        }
        playerListener = null
        attachedPlayer = null
        playerView?.player = null
        clearViewReferences()

        rootView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootView = null
        windowLayoutParams = null
        currentGeometry = null
        builtSignature = null
        areControlsVisible = true
        transitionFraction = 1f
        isScrubbingProgress = false
    }

    private fun clearViewReferences() {
        videoContainerView = null
        videoUnderlayView = null
        playerView = null
        clearChromeReferences()
    }

    private fun clearChromeReferences() {
        mainCardView = null
        detachedIslandCardView = null
        dockControlsView = null
        passiveProgressView = null
        hudOverlayView = null
        hudTopRowView = null
        hudCenterRowView = null
        hudBottomColView = null
        cornerBarView = null
        shutterTopWingView = null
        shutterBottomWingView = null
        seekBarView = null
        timeTextView = null
        durationTextView = null
        titleTextView = null
        playPauseButtonView = null
        subtitleButtonView = null
        interactiveButtons.clear()
        chromeContainers.clear()
    }

    private fun attachPlayer(player: Player) {
        if (attachedPlayer !== player) {
            attachedPlayer?.let { previousPlayer ->
                playerListener?.let(previousPlayer::removeListener)
            }
            attachedPlayer = player
            val listener = object : Player.Listener {
                override fun onEvents(
                    currentPlayer: Player,
                    events: Player.Events,
                ) {
                    if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                        updatePlayPauseButton(currentPlayer.isPlaying)
                    }
                    if (
                        events.containsAny(
                            Player.EVENT_PLAYBACK_STATE_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION,
                            Player.EVENT_POSITION_DISCONTINUITY,
                            Player.EVENT_IS_PLAYING_CHANGED,
                        )
                    ) {
                        syncPlaybackProgress()
                        syncVideoTitle()
                    }
                }
            }
            playerListener = listener
            player.addListener(listener)
        }
        playerView?.player = player
        playerView?.subtitleView?.setCues(player.currentCues.cues)
        updatePlayPauseButton(player.isPlaying)
        syncPlaybackProgress()
        syncVideoTitle()
        playerView?.let { view ->
            view.post {
                val theme = resolveTheme()
                forceOpaqueVideoSurface(view, theme.videoBackground)
                val targetW = currentGeometry?.let {
                    if (areControlsVisible) it.expandedVideoWidth else it.collapsedVideoWidth
                } ?: dp(CustomPipMetrics.DEFAULT_VIDEO_WIDTH_DP)
                configureSubtitleView(view, targetW, subtitleBottomFractionFor(transitionFraction))
            }
        }
    }

    private fun ensureVideoContainer(theme: CustomPipTheme): FrameLayout {
        val existing = videoContainerView
        if (existing != null) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            // 移除上次方案挂载在视频容器内的叠层视图，保留底色层与 PlayerView。
            for (index in existing.childCount - 1 downTo 0) {
                val child = existing.getChildAt(index)
                if (child !== videoUnderlayView && child !== playerView) {
                    existing.removeViewAt(index)
                }
            }
            videoUnderlayView?.setBackgroundColor(theme.videoBackground)
            playerView?.let { forceOpaqueVideoSurface(it, theme.videoBackground) }
            return existing
        }

        val container = FrameLayout(overlayContext)
        val underlay = View(overlayContext).apply {
            setBackgroundColor(theme.videoBackground)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        container.addView(
            underlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        val videoView = LayoutInflater.from(overlayContext).inflate(
            R.layout.view_custom_pip_player,
            container,
            false,
        ) as PlayerView
        videoView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        videoView.setKeepContentOnPlayerReset(true)
        forceOpaqueVideoSurface(videoView, theme.videoBackground)
        container.addView(
            videoView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        videoUnderlayView = underlay
        playerView = videoView
        videoContainerView = container
        return container
    }

    private fun buildStyleChrome(
        host: PipWindowLayout,
        geometry: PipSchemeGeometry,
    ) {
        val theme = resolveTheme()
        val videoContainer = ensureVideoContainer(theme)
        host.removeAllViews()
        clearChromeReferences()

        when (geometry.style) {
            CustomPictureInPictureStyle.DOCK_MORPH -> buildDockMorphChrome(host, videoContainer, geometry, theme)
            CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> buildMicroExpandHudChrome(host, videoContainer, theme)
            CustomPictureInPictureStyle.DETACHED_ISLAND -> buildDetachedIslandChrome(host, videoContainer, geometry, theme)
            CustomPictureInPictureStyle.SPLIT_SHUTTER -> buildSplitShutterChrome(host, videoContainer, theme)
        }

        builtSignature = StyleSignature(
            style = geometry.style,
            isDockSideMode = geometry.isDockSideMode,
            detachedPlacement = geometry.detachedPlacement,
        )
        attachedPlayer?.let { player ->
            updatePlayPauseButton(player.isPlaying)
            syncPlaybackProgress()
            syncVideoTitle()
        }
    }

    private fun buildDockMorphChrome(
        host: PipWindowLayout,
        videoContainer: FrameLayout,
        geometry: PipSchemeGeometry,
        theme: CustomPipTheme,
    ) {
        val card = PipClipCardLayout(overlayContext).apply {
            setBackgroundColor(theme.dockBackground)
            configureAppearance(
                cornerRadiusPx = dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat(),
                borderColor = theme.cardBorderColor,
                borderWidthPx = dp(1).toFloat(),
            )
        }
        mainCardView = card

        val passiveBar = PipPassiveProgressView(overlayContext).apply {
            applyColors(theme.passiveTrackColor, theme.passiveFillColor)
        }
        passiveProgressView = passiveBar
        videoContainer.addView(
            passiveBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(CustomPipMetrics.PASSIVE_BAR_HEIGHT_DP),
                Gravity.BOTTOM,
            ),
        )

        val contentLinear = LinearLayout(overlayContext).apply {
            orientation = if (geometry.isDockSideMode) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        contentLinear.addView(
            videoContainer,
            LinearLayout.LayoutParams(geometry.expandedVideoWidth, geometry.expandedVideoHeight),
        )

        val dockView = if (geometry.isDockSideMode) {
            createDockSideControls(theme)
        } else {
            createDockBottomControls(theme)
        }
        dockControlsView = dockView
        chromeContainers.add(dockView)
        val dockLp = if (geometry.isDockSideMode) {
            LinearLayout.LayoutParams(dp(CustomPipMetrics.DOCK_SIDE_WIDTH_DP), geometry.expandedVideoHeight)
        } else {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(CustomPipMetrics.DOCK_BOTTOM_HEIGHT_DP),
            )
        }
        contentLinear.addView(dockView, dockLp)
        card.addView(
            contentLinear,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        host.addView(card, FrameLayout.LayoutParams(geometry.expandedWindowRect.width(), geometry.expandedWindowRect.height()))
    }

    private fun createDockBottomControls(theme: CustomPipTheme): LinearLayout {
        val container = LinearLayout(overlayContext).apply {
            id = R.id.custom_pip_controls
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.dockBackground)
        }
        val seekBar = createSeekBar(
            trackColor = theme.trackColor,
            fillColor = theme.fillColor,
            thumbColor = theme.thumbColor,
            thumbRingColor = theme.thumbRingColor,
        )
        container.addView(
            seekBar,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(18)),
        )

        val row = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), dp(2))
        }

        val leftGroup = horizontalGroup()
        val openButton = createIconButton(
            id = R.id.custom_pip_open,
            icon = R.drawable.ic_fullscreen,
            contentDescription = context.getString(coreUiR.string.custom_pip_open_player),
            tintColor = theme.iconColor,
            sizeDp = 28,
            onClick = ::openPlayer,
        )
        val timeText = createTimeText(theme.mutedTextColor, 10.5f)
        timeTextView = timeText
        leftGroup.addView(openButton, LinearLayout.LayoutParams(dp(28), dp(28)))
        leftGroup.addView(
            timeText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = dp(3) },
        )

        val centerGroup = horizontalGroup(Gravity.CENTER)
        val prevButton = createIconButton(
            id = R.id.custom_pip_previous,
            icon = coreUiR.drawable.ic_skip_prev,
            contentDescription = context.getString(coreUiR.string.player_controls_previous),
            tintColor = theme.iconColor,
            sizeDp = 28,
            onClick = { attachedPlayer?.seekToPrevious() },
        )
        val playButton = createPillPlayButton(
            tintColor = theme.dockPlayIconColor,
            fillColor = theme.dockPlayFillColor,
            widthDp = 34,
            heightDp = 30,
            cornerRadiusDp = 15,
        )
        val nextButton = createIconButton(
            id = R.id.custom_pip_next,
            icon = coreUiR.drawable.ic_skip_next,
            contentDescription = context.getString(coreUiR.string.player_controls_next),
            tintColor = theme.iconColor,
            sizeDp = 28,
            onClick = { attachedPlayer?.seekToNext() },
        )
        centerGroup.addView(prevButton, LinearLayout.LayoutParams(dp(28), dp(28)))
        centerGroup.addView(
            playButton,
            LinearLayout.LayoutParams(dp(34), dp(30)).apply {
                marginStart = dp(5)
                marginEnd = dp(5)
            },
        )
        centerGroup.addView(nextButton, LinearLayout.LayoutParams(dp(28), dp(28)))

        val rightGroup = horizontalGroup()
        val subtitleButton = createIconButton(
            id = R.id.custom_pip_subtitles,
            icon = coreUiR.drawable.ic_subtitle_track,
            contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
            tintColor = if (isSubtitlesVisible) theme.accentColor else theme.iconColor,
            sizeDp = 28,
            onClick = ::toggleSubtitles,
        )
        subtitleButtonView = subtitleButton
        val closeButton = createIconButton(
            id = R.id.custom_pip_close,
            icon = coreUiR.drawable.ic_close,
            contentDescription = context.getString(coreUiR.string.player_panel_close),
            tintColor = theme.iconColor,
            sizeDp = 28,
            onClick = ::closeAndStop,
        )
        rightGroup.addView(subtitleButton, LinearLayout.LayoutParams(dp(28), dp(28)))
        rightGroup.addView(
            closeButton,
            LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginStart = dp(3) },
        )

        row.addView(leftGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT))
        row.addView(centerGroup, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        row.addView(rightGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT))
        container.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)))
        return container
    }

    private fun createDockSideControls(theme: CustomPipTheme): LinearLayout {
        val column = LinearLayout(overlayContext).apply {
            id = R.id.custom_pip_controls
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(theme.dockBackground)
            setPadding(0, dp(8), 0, dp(8))
        }
        val items = listOf(
            createIconButton(
                id = R.id.custom_pip_close,
                icon = coreUiR.drawable.ic_close,
                contentDescription = context.getString(coreUiR.string.player_panel_close),
                tintColor = theme.iconColor,
                sizeDp = 28,
                onClick = ::closeAndStop,
            ) to Pair(28, 28),
            createIconButton(
                id = R.id.custom_pip_previous,
                icon = coreUiR.drawable.ic_skip_prev,
                contentDescription = context.getString(coreUiR.string.player_controls_previous),
                tintColor = theme.iconColor,
                sizeDp = 28,
                onClick = { attachedPlayer?.seekToPrevious() },
            ) to Pair(28, 28),
            createPillPlayButton(
                tintColor = theme.dockPlayIconColor,
                fillColor = theme.dockPlayFillColor,
                widthDp = 34,
                heightDp = 30,
                cornerRadiusDp = 15,
            ) to Pair(34, 30),
            createIconButton(
                id = R.id.custom_pip_next,
                icon = coreUiR.drawable.ic_skip_next,
                contentDescription = context.getString(coreUiR.string.player_controls_next),
                tintColor = theme.iconColor,
                sizeDp = 28,
                onClick = { attachedPlayer?.seekToNext() },
            ) to Pair(28, 28),
            createIconButton(
                id = R.id.custom_pip_subtitles,
                icon = coreUiR.drawable.ic_subtitle_track,
                contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
                tintColor = if (isSubtitlesVisible) theme.accentColor else theme.iconColor,
                sizeDp = 28,
                onClick = ::toggleSubtitles,
            ).also { subtitleButtonView = it } to Pair(28, 28),
            createIconButton(
                id = R.id.custom_pip_open,
                icon = R.drawable.ic_fullscreen,
                contentDescription = context.getString(coreUiR.string.custom_pip_open_player),
                tintColor = theme.iconColor,
                sizeDp = 28,
                onClick = ::openPlayer,
            ) to Pair(28, 28),
        )
        items.forEachIndexed { index, (button, size) ->
            column.addView(button, LinearLayout.LayoutParams(dp(size.first), dp(size.second)))
            if (index < items.lastIndex) {
                column.addView(View(overlayContext), LinearLayout.LayoutParams(1, 0, 1f))
            }
        }
        return column
    }

    private fun buildMicroExpandHudChrome(
        host: PipWindowLayout,
        videoContainer: FrameLayout,
        theme: CustomPipTheme,
    ) {
        val card = PipClipCardLayout(overlayContext).apply {
            setBackgroundColor(theme.videoBackground)
            configureAppearance(
                cornerRadiusPx = dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat(),
                borderColor = theme.hudCollapsedBorderColor,
                borderWidthPx = dp(1).toFloat(),
            )
        }
        mainCardView = card

        val hud = LinearLayout(overlayContext).apply {
            id = R.id.custom_pip_controls
            orientation = LinearLayout.VERTICAL
            background = PipHudScrimDrawable()
            setPadding(dp(10), dp(9), dp(10), dp(6))
        }
        hudOverlayView = hud

        val topRow = horizontalGroup().apply {
            val openButton = createGlassButton(
                id = R.id.custom_pip_open,
                icon = R.drawable.ic_fullscreen,
                contentDescription = context.getString(coreUiR.string.custom_pip_open_player),
                isLarge = false,
                isAccentActive = false,
                onClick = ::openPlayer,
            )
            val subtitleButton = createGlassButton(
                id = R.id.custom_pip_subtitles,
                icon = coreUiR.drawable.ic_subtitle_track,
                contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
                isLarge = false,
                isAccentActive = isSubtitlesVisible,
                onClick = ::toggleSubtitles,
            ).also { subtitleButtonView = it }
            val closeButton = createGlassButton(
                id = R.id.custom_pip_close,
                icon = coreUiR.drawable.ic_close,
                contentDescription = context.getString(coreUiR.string.player_panel_close),
                isLarge = false,
                isAccentActive = false,
                onClick = ::closeAndStop,
            )
            addView(openButton, LinearLayout.LayoutParams(dp(28), dp(28)))
            addView(View(overlayContext), LinearLayout.LayoutParams(0, 1, 1f))
            addView(subtitleButton, LinearLayout.LayoutParams(dp(28), dp(28)))
            addView(closeButton, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginStart = dp(6) })
        }
        hudTopRowView = topRow

        val centerRow = horizontalGroup(Gravity.CENTER).apply {
            val prevButton = createGlassButton(
                id = R.id.custom_pip_previous,
                icon = coreUiR.drawable.ic_skip_prev,
                contentDescription = context.getString(coreUiR.string.player_controls_previous),
                isLarge = false,
                isAccentActive = false,
                onClick = { attachedPlayer?.seekToPrevious() },
            )
            val playButton = createGlassButton(
                id = R.id.custom_pip_play_pause,
                icon = coreUiR.drawable.ic_play,
                contentDescription = context.getString(coreUiR.string.player_controls_play_pause),
                isLarge = true,
                isAccentActive = false,
                onClick = ::togglePlayPause,
            ).also { playPauseButtonView = it }
            val nextButton = createGlassButton(
                id = R.id.custom_pip_next,
                icon = coreUiR.drawable.ic_skip_next,
                contentDescription = context.getString(coreUiR.string.player_controls_next),
                isLarge = false,
                isAccentActive = false,
                onClick = { attachedPlayer?.seekToNext() },
            )
            addView(prevButton, LinearLayout.LayoutParams(dp(28), dp(28)))
            addView(
                playButton,
                LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginStart = dp(14)
                    marginEnd = dp(14)
                },
            )
            addView(nextButton, LinearLayout.LayoutParams(dp(28), dp(28)))
        }
        hudCenterRowView = centerRow

        val bottomCol = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.VERTICAL
        }
        val metaRow = horizontalGroup().apply {
            setPadding(dp(6), 0, dp(6), 0)
            val currentText = createTimeText(0xDBFFFFFF.toInt(), 10f)
            val totalText = createTimeText(0xDBFFFFFF.toInt(), 10f)
            timeTextView = currentText
            durationTextView = totalText
            addView(currentText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(View(overlayContext), LinearLayout.LayoutParams(0, 1, 1f))
            addView(totalText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val seekBar = createSeekBar(
            trackColor = CustomPipTheme.HUD_TRACK_COLOR,
            fillColor = CustomPipTheme.HUD_FILL_COLOR,
            thumbColor = CustomPipTheme.HUD_THUMB_COLOR,
            thumbRingColor = CustomPipTheme.HUD_THUMB_RING_COLOR,
        )
        bottomCol.addView(metaRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        bottomCol.addView(seekBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(18)))
        hudBottomColView = bottomCol

        hud.addView(topRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        hud.addView(centerRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        hud.addView(bottomCol, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        videoContainer.addView(
            hud,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        card.addView(
            videoContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        host.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun buildDetachedIslandChrome(
        host: PipWindowLayout,
        videoContainer: FrameLayout,
        geometry: PipSchemeGeometry,
        theme: CustomPipTheme,
    ) {
        val videoCard = PipClipCardLayout(overlayContext).apply {
            setBackgroundColor(theme.videoBackground)
            configureAppearance(
                cornerRadiusPx = dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat(),
                borderColor = theme.videoCardBorderColor,
                borderWidthPx = dp(1).toFloat(),
            )
        }
        mainCardView = videoCard

        val cornerBar = horizontalGroup().apply {
            val openButton = createGlassButton(
                id = R.id.custom_pip_open,
                icon = R.drawable.ic_fullscreen,
                contentDescription = context.getString(coreUiR.string.custom_pip_open_player),
                isLarge = false,
                isAccentActive = false,
                onClick = ::openPlayer,
            )
            val closeButton = createGlassButton(
                id = R.id.custom_pip_close,
                icon = coreUiR.drawable.ic_close,
                contentDescription = context.getString(coreUiR.string.player_panel_close),
                isLarge = false,
                isAccentActive = false,
                onClick = ::closeAndStop,
            )
            addView(openButton, LinearLayout.LayoutParams(dp(28), dp(28)))
            addView(View(overlayContext), LinearLayout.LayoutParams(0, 1, 1f))
            addView(closeButton, LinearLayout.LayoutParams(dp(28), dp(28)))
        }
        cornerBarView = cornerBar
        videoContainer.addView(
            cornerBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            ).apply {
                setMargins(dp(8), dp(8), dp(8), 0)
            },
        )
        videoCard.addView(
            videoContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        host.addView(videoCard, FrameLayout.LayoutParams(geometry.collapsedVideoWidth, geometry.collapsedVideoHeight))

        val isSideIsland = geometry.detachedPlacement == DetachedIslandPlacement.LEFT ||
            geometry.detachedPlacement == DetachedIslandPlacement.RIGHT
        val islandRadius = dp(
            if (isSideIsland) CustomPipMetrics.SIDE_ISLAND_CORNER_RADIUS_DP else CustomPipMetrics.ISLAND_CORNER_RADIUS_DP,
        ).toFloat()
        val islandCard = PipClipCardLayout(overlayContext).apply {
            id = R.id.custom_pip_controls
            setBackgroundColor(theme.islandBackground)
            configureAppearance(
                cornerRadiusPx = islandRadius,
                borderColor = theme.islandBorderColor,
                borderWidthPx = dp(1).toFloat(),
            )
        }
        detachedIslandCardView = islandCard
        chromeContainers.add(islandCard)

        if (isSideIsland) {
            islandCard.addView(
                createDetachedSideIslandContent(theme),
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            host.addView(
                islandCard,
                FrameLayout.LayoutParams(
                    dp(CustomPipMetrics.ISLAND_SIDE_WIDTH_DP),
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            return
        }

        islandCard.addView(
            createDetachedHorizontalIslandContent(theme),
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        if (geometry.detachedPlacement == DetachedIslandPlacement.EMBEDDED) {
            videoContainer.addView(
                islandCard,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(CustomPipMetrics.ISLAND_HORIZONTAL_HEIGHT_DP),
                    Gravity.BOTTOM,
                ).apply {
                    setMargins(dp(8), 0, dp(8), dp(8))
                },
            )
        } else {
            host.addView(
                islandCard,
                FrameLayout.LayoutParams(
                    geometry.collapsedVideoWidth,
                    dp(CustomPipMetrics.ISLAND_HORIZONTAL_HEIGHT_DP),
                ),
            )
        }
    }

    private fun createDetachedHorizontalIslandContent(theme: CustomPipTheme): LinearLayout {
        val column = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(3), dp(10), dp(4))
        }
        val seekBar = createSeekBar(
            trackColor = theme.trackColor,
            fillColor = theme.fillColor,
            thumbColor = theme.thumbColor,
            thumbRingColor = theme.thumbRingColor,
        )
        column.addView(seekBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16)))

        val row = horizontalGroup().apply {
            val timeText = createTimeText(theme.mutedTextColor, 10.5f).apply {
                minWidth = dp(34)
            }
            timeTextView = timeText
            val centerGroup = horizontalGroup(Gravity.CENTER).apply {
                val prevButton = createIconButton(
                    id = R.id.custom_pip_previous,
                    icon = coreUiR.drawable.ic_skip_prev,
                    contentDescription = context.getString(coreUiR.string.player_controls_previous),
                    tintColor = theme.iconColor,
                    sizeDp = 26,
                    onClick = { attachedPlayer?.seekToPrevious() },
                )
                val playButton = createPillPlayButton(
                    tintColor = theme.islandPlayIconColor,
                    fillColor = theme.islandPlayFillColor,
                    widthDp = 32,
                    heightDp = 26,
                    cornerRadiusDp = 13,
                )
                val nextButton = createIconButton(
                    id = R.id.custom_pip_next,
                    icon = coreUiR.drawable.ic_skip_next,
                    contentDescription = context.getString(coreUiR.string.player_controls_next),
                    tintColor = theme.iconColor,
                    sizeDp = 26,
                    onClick = { attachedPlayer?.seekToNext() },
                )
                addView(prevButton, LinearLayout.LayoutParams(dp(26), dp(26)))
                addView(
                    playButton,
                    LinearLayout.LayoutParams(dp(32), dp(26)).apply {
                        marginStart = dp(6)
                        marginEnd = dp(6)
                    },
                )
                addView(nextButton, LinearLayout.LayoutParams(dp(26), dp(26)))
            }
            val subtitleButton = createIconButton(
                id = R.id.custom_pip_subtitles,
                icon = coreUiR.drawable.ic_subtitle_track,
                contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
                tintColor = if (isSubtitlesVisible) theme.accentColor else theme.iconColor,
                sizeDp = 26,
                onClick = ::toggleSubtitles,
            ).also { subtitleButtonView = it }

            addView(timeText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(centerGroup, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            addView(subtitleButton, LinearLayout.LayoutParams(dp(26), dp(26)))
        }
        column.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)))
        return column
    }

    private fun createDetachedSideIslandContent(theme: CustomPipTheme): LinearLayout {
        val column = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(10), 0, dp(10))
        }
        val prevButton = createIconButton(
            id = R.id.custom_pip_previous,
            icon = coreUiR.drawable.ic_skip_prev,
            contentDescription = context.getString(coreUiR.string.player_controls_previous),
            tintColor = theme.iconColor,
            sizeDp = 26,
            onClick = { attachedPlayer?.seekToPrevious() },
        )
        val playButton = createPillPlayButton(
            tintColor = theme.islandPlayIconColor,
            fillColor = theme.islandPlayFillColor,
            widthDp = 32,
            heightDp = 26,
            cornerRadiusDp = 13,
        )
        val nextButton = createIconButton(
            id = R.id.custom_pip_next,
            icon = coreUiR.drawable.ic_skip_next,
            contentDescription = context.getString(coreUiR.string.player_controls_next),
            tintColor = theme.iconColor,
            sizeDp = 26,
            onClick = { attachedPlayer?.seekToNext() },
        )
        val subtitleButton = createIconButton(
            id = R.id.custom_pip_subtitles,
            icon = coreUiR.drawable.ic_subtitle_track,
            contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
            tintColor = if (isSubtitlesVisible) theme.accentColor else theme.iconColor,
            sizeDp = 26,
            onClick = ::toggleSubtitles,
        ).also { subtitleButtonView = it }
        val timeText = createTimeText(theme.mutedTextColor, 9.5f)
        timeTextView = timeText

        val gap = dp(8)
        column.addView(prevButton, LinearLayout.LayoutParams(dp(26), dp(26)))
        column.addView(playButton, LinearLayout.LayoutParams(dp(32), dp(26)).apply { topMargin = gap })
        column.addView(nextButton, LinearLayout.LayoutParams(dp(26), dp(26)).apply { topMargin = gap })
        column.addView(subtitleButton, LinearLayout.LayoutParams(dp(26), dp(26)).apply { topMargin = gap })
        column.addView(
            timeText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = gap },
        )
        return column
    }

    private fun buildSplitShutterChrome(
        host: PipWindowLayout,
        videoContainer: FrameLayout,
        theme: CustomPipTheme,
    ) {
        val card = PipClipCardLayout(overlayContext).apply {
            setBackgroundColor(theme.shutterBackground)
            configureAppearance(
                cornerRadiusPx = dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat(),
                borderColor = theme.cardBorderColor,
                borderWidthPx = dp(1).toFloat(),
            )
        }
        mainCardView = card

        val column = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.VERTICAL
        }

        val topWing = horizontalGroup().apply {
            setBackgroundColor(theme.shutterBackground)
            setPadding(dp(10), 0, dp(10), 0)
            val title = TextView(overlayContext).apply {
                setTextColor(theme.titleTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
            }
            titleTextView = title
            val subtitleButton = createIconButton(
                id = R.id.custom_pip_subtitles,
                icon = coreUiR.drawable.ic_subtitle_track,
                contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
                tintColor = if (isSubtitlesVisible) theme.accentColor else theme.iconColor,
                sizeDp = 26,
                onClick = ::toggleSubtitles,
            ).also { subtitleButtonView = it }
            val openButton = createIconButton(
                id = R.id.custom_pip_open,
                icon = R.drawable.ic_fullscreen,
                contentDescription = context.getString(coreUiR.string.custom_pip_open_player),
                tintColor = theme.iconColor,
                sizeDp = 26,
                onClick = ::openPlayer,
            )
            val closeButton = createIconButton(
                id = R.id.custom_pip_close,
                icon = coreUiR.drawable.ic_close,
                contentDescription = context.getString(coreUiR.string.player_panel_close),
                tintColor = theme.iconColor,
                sizeDp = 26,
                onClick = ::closeAndStop,
            )
            addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
            addView(subtitleButton, LinearLayout.LayoutParams(dp(26), dp(26)))
            addView(openButton, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(2) })
            addView(closeButton, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(2) })
        }
        shutterTopWingView = topWing
        chromeContainers.add(topWing)

        val bottomWing = horizontalGroup().apply {
            id = R.id.custom_pip_controls
            setBackgroundColor(theme.shutterBackground)
            setPadding(dp(9), 0, dp(9), 0)
            val playButton = createPillPlayButton(
                tintColor = theme.dockPlayIconColor,
                fillColor = theme.dockPlayFillColor,
                widthDp = 30,
                heightDp = 30,
                cornerRadiusDp = 15,
            )
            val seekBar = createSeekBar(
                trackColor = theme.trackColor,
                fillColor = theme.fillColor,
                thumbColor = theme.thumbColor,
                thumbRingColor = theme.thumbRingColor,
            )
            val timeText = createTimeText(theme.mutedTextColor, 10.5f)
            timeTextView = timeText
            val nextButton = createIconButton(
                id = R.id.custom_pip_next,
                icon = coreUiR.drawable.ic_skip_next,
                contentDescription = context.getString(coreUiR.string.player_controls_next),
                tintColor = theme.iconColor,
                sizeDp = 26,
                onClick = { attachedPlayer?.seekToNext() },
            )
            addView(playButton, LinearLayout.LayoutParams(dp(30), dp(30)))
            addView(
                seekBar,
                LinearLayout.LayoutParams(0, dp(20), 1f).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                },
            )
            addView(
                timeText,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(4) },
            )
            addView(nextButton, LinearLayout.LayoutParams(dp(26), dp(26)))
        }
        shutterBottomWingView = bottomWing
        chromeContainers.add(bottomWing)

        column.addView(topWing, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(CustomPipMetrics.SHUTTER_TOP_HEIGHT_DP)))
        column.addView(videoContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(bottomWing, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(CustomPipMetrics.SHUTTER_BOTTOM_HEIGHT_DP)))
        card.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        host.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun applyStyleAndGeometry(
        shouldAnimate: Boolean,
        shouldForceRebuildChrome: Boolean,
    ) {
        val host = rootView ?: return
        val geometry = computeCurrentGeometry()
        currentGeometry = geometry
        val targetSignature = StyleSignature(
            style = geometry.style,
            isDockSideMode = geometry.isDockSideMode,
            detachedPlacement = geometry.detachedPlacement,
        )
        if (shouldForceRebuildChrome || builtSignature != targetSignature) {
            buildStyleChrome(host, geometry)
        }
        if (shouldAnimate) {
            startTransitionAnimation(geometry = geometry, isTargetExpanded = areControlsVisible)
        } else {
            transitionFraction = if (areControlsVisible) 1f else 0f
            applySettledLayout(geometry = geometry, isExpanded = areControlsVisible)
            commitWindowRect(if (areControlsVisible) geometry.expandedWindowRect else geometry.collapsedWindowRect)
        }
    }

    private fun startTransitionAnimation(
        geometry: PipSchemeGeometry,
        isTargetExpanded: Boolean,
    ) {
        cancelRunningAnimations()
        val fromFraction = transitionFraction
        val toFraction = if (isTargetExpanded) 1f else 0f

        val isFullSpanMicro = geometry.style == CustomPictureInPictureStyle.MICRO_EXPAND_HUD &&
            geometry.isMicroExpandFullSpan
        if (isFullSpanMicro) {
            applySettledLayout(geometry = geometry, isExpanded = true)
            commitWindowRect(geometry.collapsedWindowRect)
            applyAnimationFrame(geometry = geometry, fraction = fromFraction, isAnimating = true)
            triggerFullSpanPulse()
            val animator = ValueAnimator.ofFloat(fromFraction, toFraction).apply {
                duration = TRANSITION_DURATION_MS
                interpolator = EASE_OUT_EXPO
                addUpdateListener { anim ->
                    transitionFraction = anim.animatedValue as Float
                    applyAnimationFrame(geometry = geometry, fraction = transitionFraction, isAnimating = true)
                }
                addListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            transitionAnimator = null
                            transitionFraction = toFraction
                            applySettledLayout(geometry = geometry, isExpanded = isTargetExpanded)
                        }
                    },
                )
            }
            transitionAnimator = animator
            animator.start()
            return
        }

        prepareAnimatedLayout(geometry)
        commitWindowRect(geometry.unionWindowRect)
        applyAnimationFrame(geometry = geometry, fraction = fromFraction, isAnimating = true)

        val durationMs = if (geometry.style == CustomPictureInPictureStyle.MICRO_EXPAND_HUD) {
            MICRO_EXPAND_DURATION_MS
        } else {
            TRANSITION_DURATION_MS
        }
        val animator = ValueAnimator.ofFloat(fromFraction, toFraction).apply {
            duration = durationMs
            interpolator = EASE_OUT_EXPO
            addUpdateListener { anim ->
                transitionFraction = anim.animatedValue as Float
                applyAnimationFrame(geometry = geometry, fraction = transitionFraction, isAnimating = true)
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        transitionAnimator = null
                        transitionFraction = toFraction
                        val settled = currentGeometry ?: geometry
                        applySettledLayout(geometry = settled, isExpanded = isTargetExpanded)
                        commitWindowRect(
                            if (isTargetExpanded) settled.expandedWindowRect else settled.collapsedWindowRect,
                        )
                    }
                },
            )
        }
        transitionAnimator = animator
        animator.start()
    }

    private fun triggerFullSpanPulse() {
        val card = mainCardView ?: return
        pulseAnimator?.cancel()
        card.pivotX = card.width / 2f
        card.pivotY = card.height / 2f
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FULL_SPAN_PULSE_DURATION_MS
            interpolator = EASE_OUT_EXPO
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                val scale = if (t <= FULL_SPAN_PULSE_PEAK_FRACTION) {
                    val p = t / FULL_SPAN_PULSE_PEAK_FRACTION
                    lerp(1f, FULL_SPAN_PULSE_MIN_SCALE, p)
                } else {
                    val p = (t - FULL_SPAN_PULSE_PEAK_FRACTION) / (1f - FULL_SPAN_PULSE_PEAK_FRACTION)
                    lerp(FULL_SPAN_PULSE_MIN_SCALE, 1f, p)
                }
                card.scaleX = scale
                card.scaleY = scale
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        card.scaleX = 1f
                        card.scaleY = 1f
                        pulseAnimator = null
                    }
                },
            )
        }
        pulseAnimator = animator
        animator.start()
    }

    // 过渡动画开始前把内部卡片一次性定格到展开尺寸，帧更新阶段仅做 GPU 变换与轮廓裁切。
    private fun prepareAnimatedLayout(geometry: PipSchemeGeometry) {
        val card = mainCardView ?: return
        card.scaleX = 1f
        card.scaleY = 1f
        when (geometry.style) {
            CustomPictureInPictureStyle.DOCK_MORPH -> {
                setViewSize(card, geometry.expandedWindowRect.width(), geometry.expandedWindowRect.height())
                setViewSize(videoContainerView, geometry.expandedVideoWidth, geometry.expandedVideoHeight)
                dockControlsView?.visibility = View.VISIBLE
            }

            CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> {
                setViewSize(card, geometry.expandedVideoWidth, geometry.expandedVideoHeight)
                card.pivotX = 0f
                card.pivotY = 0f
                hudOverlayView?.visibility = View.VISIBLE
            }

            CustomPictureInPictureStyle.DETACHED_ISLAND -> {
                val union = geometry.unionWindowRect
                val videoLeft = geometry.collapsedWindowRect.left - union.left
                val videoTop = geometry.collapsedWindowRect.top - union.top
                setViewSize(card, geometry.collapsedVideoWidth, geometry.collapsedVideoHeight)
                card.translationX = videoLeft.toFloat()
                card.translationY = videoTop.toFloat()
                cornerBarView?.visibility = View.VISIBLE
                detachedIslandCardView?.let { island ->
                    island.visibility = View.VISIBLE
                    if (geometry.detachedPlacement != DetachedIslandPlacement.EMBEDDED) {
                        val isSide = geometry.detachedPlacement == DetachedIslandPlacement.LEFT ||
                            geometry.detachedPlacement == DetachedIslandPlacement.RIGHT
                        val islandW = if (isSide) dp(CustomPipMetrics.ISLAND_SIDE_WIDTH_DP) else geometry.collapsedVideoWidth
                        val islandH = if (isSide) FrameLayout.LayoutParams.WRAP_CONTENT else dp(CustomPipMetrics.ISLAND_HORIZONTAL_HEIGHT_DP)
                        setViewSize(island, islandW, islandH)
                        val exp = geometry.expandedWindowRect
                        val baseX = (exp.left + geometry.detachedIslandOffsetX) - union.left
                        val baseY = if (isSide) {
                            val measuredH = measureSideIslandHeight(island)
                            (exp.top + (geometry.collapsedVideoHeight - measuredH) / 2) - union.top
                        } else {
                            (exp.top + geometry.detachedIslandOffsetY) - union.top
                        }
                        island.setTag(R.id.custom_pip_controls, Pair(baseX.toFloat(), baseY.toFloat()))
                    }
                }
            }

            CustomPictureInPictureStyle.SPLIT_SHUTTER -> {
                setViewSize(card, geometry.expandedWindowRect.width(), geometry.expandedWindowRect.height())
                card.pivotX = 0f
                card.pivotY = 0f
                shutterTopWingView?.visibility = View.VISIBLE
                shutterBottomWingView?.visibility = View.VISIBLE
            }
        }
    }

    private fun applyAnimationFrame(
        geometry: PipSchemeGeometry,
        fraction: Float,
        isAnimating: Boolean,
    ) {
        val p = fraction.coerceIn(0f, 1f)
        val union = geometry.unionWindowRect
        val col = geometry.collapsedWindowRect
        val exp = geometry.expandedWindowRect
        val card = mainCardView ?: return

        when (geometry.style) {
            CustomPictureInPictureStyle.DOCK_MORPH -> {
                val curX = lerp(col.left.toFloat(), exp.left.toFloat(), p)
                val curY = lerp(col.top.toFloat(), exp.top.toFloat(), p)
                val curW = lerp(col.width().toFloat(), exp.width().toFloat(), p).roundToInt()
                val curH = lerp(col.height().toFloat(), exp.height().toFloat(), p).roundToInt()
                card.translationX = curX - union.left
                card.translationY = curY - union.top
                card.setAnimatedClip(0, 0, curW, curH, dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat())
                val dockAlpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                dockControlsView?.apply {
                    alpha = dockAlpha
                    if (geometry.isDockSideMode) {
                        translationX = -dp(6) * (1f - p)
                        translationY = 0f
                    } else {
                        translationX = 0f
                        translationY = -dp(6) * (1f - p)
                    }
                }
                passiveProgressView?.alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
            }

            CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> {
                val theme = resolveTheme()
                if (!geometry.isMicroExpandFullSpan) {
                    val curX = lerp(col.left.toFloat(), exp.left.toFloat(), p)
                    val curY = lerp(col.top.toFloat(), exp.top.toFloat(), p)
                    val curW = lerp(col.width().toFloat(), exp.width().toFloat(), p)
                    val curH = lerp(col.height().toFloat(), exp.height().toFloat(), p)
                    card.translationX = curX - union.left
                    card.translationY = curY - union.top
                    card.scaleX = (curW / exp.width().coerceAtLeast(1)).coerceAtLeast(0.1f)
                    card.scaleY = (curH / exp.height().coerceAtLeast(1)).coerceAtLeast(0.1f)
                }
                val cornerPx = lerp(
                    dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat(),
                    dp(CustomPipMetrics.HUD_EXPANDED_CORNER_RADIUS_DP).toFloat(),
                    p,
                )
                val blendedBorder = ARGB_EVALUATOR.evaluate(
                    p,
                    theme.hudCollapsedBorderColor,
                    theme.hudExpandedBorderColor,
                ) as Int
                card.configureAppearance(cornerPx, blendedBorder, dp(1).toFloat())
                hudOverlayView?.alpha = p
                hudTopRowView?.translationY = -dp(7) * (1f - p)
                val centerScale = lerp(0.84f, 1f, p)
                hudCenterRowView?.scaleX = centerScale
                hudCenterRowView?.scaleY = centerScale
                hudBottomColView?.translationY = dp(7) * (1f - p)
                playerView?.subtitleView?.setBottomPaddingFraction(subtitleBottomFractionFor(p))
            }

            CustomPictureInPictureStyle.DETACHED_ISLAND -> {
                cornerBarView?.apply {
                    alpha = p
                    translationY = -dp(4) * (1f - p)
                }
                detachedIslandCardView?.let { island ->
                    val islandAlpha = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
                    val scale = lerp(0.92f, 1f, p)
                    island.alpha = islandAlpha
                    island.scaleX = scale
                    island.scaleY = scale
                    if (geometry.detachedPlacement == DetachedIslandPlacement.EMBEDDED) {
                        island.translationX = 0f
                        island.translationY = dp(10) * (1f - p)
                    } else {
                        val base = (island.getTag(R.id.custom_pip_controls) as? Pair<*, *>)
                        val baseX = (base?.first as? Float) ?: 0f
                        val baseY = (base?.second as? Float) ?: 0f
                        val slideOffsetX = when (geometry.detachedPlacement) {
                            DetachedIslandPlacement.RIGHT -> -dp(12) * (1f - p)
                            DetachedIslandPlacement.LEFT -> dp(12) * (1f - p)
                            else -> 0f
                        }
                        val slideOffsetY = when (geometry.detachedPlacement) {
                            DetachedIslandPlacement.BELOW -> -dp(14) * (1f - p)
                            DetachedIslandPlacement.ABOVE -> dp(14) * (1f - p)
                            else -> 0f
                        }
                        island.translationX = baseX + slideOffsetX
                        island.translationY = baseY + slideOffsetY
                    }
                }
            }

            CustomPictureInPictureStyle.SPLIT_SHUTTER -> {
                val topWingH = dp(CustomPipMetrics.SHUTTER_TOP_HEIGHT_DP)
                val bottomWingH = dp(CustomPipMetrics.SHUTTER_BOTTOM_HEIGHT_DP)
                val curX = lerp(col.left.toFloat(), exp.left.toFloat(), p)
                val curY = lerp(col.top.toFloat(), exp.top.toFloat(), p)
                val curW = lerp(col.width().toFloat(), exp.width().toFloat(), p)
                val curScale = (curW / exp.width().coerceAtLeast(1)).coerceAtLeast(0.1f)
                val clipTop = (topWingH * (1f - p)).roundToInt()
                val clipBottom = (topWingH + geometry.expandedVideoHeight + bottomWingH * p).roundToInt()
                card.scaleX = curScale
                card.scaleY = curScale
                card.translationX = curX - union.left
                card.translationY = curY - union.top - clipTop * curScale
                card.setAnimatedClip(
                    left = 0,
                    top = clipTop,
                    right = exp.width(),
                    bottom = clipBottom,
                    cornerRadiusPx = dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat(),
                )
                val wingAlpha = ((p - 0.1f) / 0.9f).coerceIn(0f, 1f)
                shutterTopWingView?.alpha = wingAlpha
                shutterBottomWingView?.alpha = wingAlpha
            }
        }
        if (!isAnimating) {
            card.invalidateOutline()
        }
    }

    private fun applySettledLayout(
        geometry: PipSchemeGeometry,
        isExpanded: Boolean,
    ) {
        val card = mainCardView ?: return
        val theme = resolveTheme()
        card.scaleX = 1f
        card.scaleY = 1f
        card.translationX = 0f
        card.translationY = 0f

        when (geometry.style) {
            CustomPictureInPictureStyle.DOCK_MORPH -> {
                val targetRect = if (isExpanded) geometry.expandedWindowRect else geometry.collapsedWindowRect
                setViewSize(card, targetRect.width(), targetRect.height())
                setViewSize(videoContainerView, geometry.collapsedVideoWidth, geometry.collapsedVideoHeight)
                if (geometry.isDockSideMode) {
                    setViewSize(dockControlsView, dp(CustomPipMetrics.DOCK_SIDE_WIDTH_DP), geometry.collapsedVideoHeight)
                }
                card.resetClipToFullBounds(dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat())
                dockControlsView?.apply {
                    visibility = if (isExpanded) View.VISIBLE else View.GONE
                    alpha = if (isExpanded) 1f else 0f
                    translationX = 0f
                    translationY = 0f
                }
                passiveProgressView?.apply {
                    visibility = View.VISIBLE
                    alpha = if (isExpanded) 0f else 1f
                }
                updateTimeVisibility(geometry.collapsedVideoWidth)
            }

            CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> {
                val targetW = if (isExpanded) geometry.expandedVideoWidth else geometry.collapsedVideoWidth
                val targetH = if (isExpanded) geometry.expandedVideoHeight else geometry.collapsedVideoHeight
                setViewSize(card, targetW, targetH)
                val radiusPx = dp(
                    if (isExpanded) CustomPipMetrics.HUD_EXPANDED_CORNER_RADIUS_DP else CustomPipMetrics.CARD_CORNER_RADIUS_DP,
                ).toFloat()
                card.configureAppearance(
                    cornerRadiusPx = radiusPx,
                    borderColor = if (isExpanded) theme.hudExpandedBorderColor else theme.hudCollapsedBorderColor,
                    borderWidthPx = dp(1).toFloat(),
                )
                card.resetClipToFullBounds(radiusPx)
                hudOverlayView?.apply {
                    visibility = if (isExpanded) View.VISIBLE else View.GONE
                    alpha = if (isExpanded) 1f else 0f
                }
                hudTopRowView?.translationY = 0f
                hudCenterRowView?.scaleX = 1f
                hudCenterRowView?.scaleY = 1f
                hudBottomColView?.translationY = 0f
            }

            CustomPictureInPictureStyle.DETACHED_ISLAND -> {
                setViewSize(card, geometry.collapsedVideoWidth, geometry.collapsedVideoHeight)
                card.resetClipToFullBounds(dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat())
                card.translationX = if (isExpanded) geometry.detachedVideoOffsetX.toFloat() else 0f
                card.translationY = if (isExpanded) geometry.detachedVideoOffsetY.toFloat() else 0f
                cornerBarView?.apply {
                    visibility = if (isExpanded) View.VISIBLE else View.GONE
                    alpha = if (isExpanded) 1f else 0f
                    translationY = 0f
                }
                detachedIslandCardView?.let { island ->
                    island.visibility = if (isExpanded) View.VISIBLE else View.GONE
                    island.alpha = if (isExpanded) 1f else 0f
                    island.scaleX = 1f
                    island.scaleY = 1f
                    if (geometry.detachedPlacement == DetachedIslandPlacement.EMBEDDED) {
                        island.translationX = 0f
                        island.translationY = 0f
                    } else {
                        val isSide = geometry.detachedPlacement == DetachedIslandPlacement.LEFT ||
                            geometry.detachedPlacement == DetachedIslandPlacement.RIGHT
                        val islandW = if (isSide) dp(CustomPipMetrics.ISLAND_SIDE_WIDTH_DP) else geometry.collapsedVideoWidth
                        val islandH = if (isSide) FrameLayout.LayoutParams.WRAP_CONTENT else dp(CustomPipMetrics.ISLAND_HORIZONTAL_HEIGHT_DP)
                        setViewSize(island, islandW, islandH)
                        island.translationX = geometry.detachedIslandOffsetX.toFloat()
                        island.translationY = if (isSide) {
                            val measuredH = measureSideIslandHeight(island)
                            ((geometry.collapsedVideoHeight - measuredH) / 2f).coerceAtLeast(0f)
                        } else {
                            geometry.detachedIslandOffsetY.toFloat()
                        }
                    }
                }
            }

            CustomPictureInPictureStyle.SPLIT_SHUTTER -> {
                val targetRect = if (isExpanded) geometry.expandedWindowRect else geometry.collapsedWindowRect
                setViewSize(card, targetRect.width(), targetRect.height())
                card.resetClipToFullBounds(dp(CustomPipMetrics.CARD_CORNER_RADIUS_DP).toFloat())
                shutterTopWingView?.apply {
                    visibility = if (isExpanded) View.VISIBLE else View.GONE
                    alpha = if (isExpanded) 1f else 0f
                }
                shutterBottomWingView?.apply {
                    visibility = if (isExpanded) View.VISIBLE else View.GONE
                    alpha = if (isExpanded) 1f else 0f
                }
            }
        }

        val activeVideoWidth = if (isExpanded) geometry.expandedVideoWidth else geometry.collapsedVideoWidth
        playerView?.let { view ->
            configureSubtitleView(view, activeVideoWidth, subtitleBottomFractionFor(if (isExpanded) 1f else 0f))
        }
    }

    private fun updateTimeVisibility(videoWidthPx: Int) {
        if (activeStyle != CustomPictureInPictureStyle.DOCK_MORPH) return
        val widthDp = videoWidthPx / density
        timeTextView?.visibility = if (widthDp >= CustomPipMetrics.TIME_LABEL_MIN_WIDTH_DP) View.VISIBLE else View.GONE
    }

    private fun subtitleBottomFractionFor(fraction: Float): Float {
        if (activeStyle != CustomPictureInPictureStyle.MICRO_EXPAND_HUD) {
            return SUBTITLE_BOTTOM_DEFAULT_FRACTION
        }
        return lerp(SUBTITLE_BOTTOM_DEFAULT_FRACTION, SUBTITLE_BOTTOM_HUD_EXPANDED_FRACTION, fraction)
    }

    private fun createLayoutParams(rect: Rect): WindowManager.LayoutParams = WindowManager.LayoutParams(
        rect.width(),
        rect.height(),
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = rect.left
        y = rect.top
        title = context.getString(coreUiR.string.pip_mode_custom)
        alpha = 1f
    }

    private fun commitWindowRect(rect: Rect) {
        val params = windowLayoutParams ?: return
        val view = rootView ?: return
        if (
            params.width == rect.width() &&
            params.height == rect.height() &&
            params.x == rect.left &&
            params.y == rect.top
        ) {
            return
        }
        params.width = rect.width()
        params.height = rect.height()
        params.x = rect.left
        params.y = rect.top
        windowManager.updateViewLayout(view, params)
    }

    private fun computeCurrentGeometry(): PipSchemeGeometry = CustomPipLayoutEngine.computeGeometry(
        style = activeStyle,
        safeBounds = currentSafeBounds(),
        userVideoWidthPx = userVideoWidthPx,
        anchorVideoX = anchorVideoX,
        anchorVideoY = anchorVideoY,
        density = density,
    )

    private fun currentSafeBounds(): Rect {
        val metrics = windowManager.maximumWindowMetrics
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        return CustomPipLayoutEngine.safeBounds(
            screenBounds = Rect(metrics.bounds),
            insetLeft = insets.left,
            insetTop = insets.top,
            insetRight = insets.right,
            insetBottom = insets.bottom,
            density = density,
        )
    }

    private fun toggleControls() {
        if (areControlsVisible) {
            setControlsVisible(isVisible = false, shouldAnimate = true)
        } else {
            showControlsTemporarily(shouldAnimate = true)
        }
    }

    private fun showControlsTemporarily(shouldAnimate: Boolean = true) {
        setControlsVisible(isVisible = true, shouldAnimate = shouldAnimate)
        mainHandler.removeCallbacks(hideControlsRunnable)
        mainHandler.postDelayed(hideControlsRunnable, CONTROLS_HIDE_DELAY_MS)
    }

    private fun setControlsVisible(
        isVisible: Boolean,
        shouldAnimate: Boolean,
    ) {
        val didChange = areControlsVisible != isVisible
        areControlsVisible = isVisible
        if (isVisible) {
            syncPlaybackProgress()
            scheduleProgressUpdates()
        } else {
            mainHandler.removeCallbacks(hideControlsRunnable)
            if (activeStyle == CustomPictureInPictureStyle.DOCK_MORPH) {
                scheduleProgressUpdates()
            } else {
                mainHandler.removeCallbacks(progressUpdateRunnable)
            }
        }
        if (didChange) {
            applyStyleAndGeometry(shouldAnimate = shouldAnimate, shouldForceRebuildChrome = false)
        }
    }

    private fun scheduleProgressUpdates() {
        mainHandler.removeCallbacks(progressUpdateRunnable)
        mainHandler.postDelayed(progressUpdateRunnable, PROGRESS_POLL_INTERVAL_MS)
    }

    private fun cancelRunningAnimations() {
        transitionAnimator?.let { anim ->
            anim.removeAllListeners()
            anim.cancel()
        }
        transitionAnimator = null
        pulseAnimator?.let { anim ->
            anim.removeAllListeners()
            anim.cancel()
        }
        pulseAnimator = null
    }

    private fun createSeekBar(
        trackColor: Int,
        fillColor: Int,
        thumbColor: Int,
        thumbRingColor: Int,
    ): PipSeekBarView = PipSeekBarView(overlayContext).apply {
        id = R.id.custom_pip_seek_bar
        contentDescription = context.getString(coreUiR.string.custom_pip_seek_bar)
        applyColors(
            trackColor = trackColor,
            fillColor = fillColor,
            thumbColor = thumbColor,
            thumbRingColor = thumbRingColor,
        )
        onScrubStart = {
            isScrubbingProgress = true
            mainHandler.removeCallbacks(hideControlsRunnable)
            mainHandler.removeCallbacks(progressUpdateRunnable)
        }
        onScrubChange = { positionMs ->
            timeTextView?.text = formatTime(positionMs)
        }
        onScrubEnd = { positionMs ->
            isScrubbingProgress = false
            attachedPlayer?.seekTo(positionMs)
            syncPlaybackProgress()
            showControlsTemporarily(shouldAnimate = false)
        }
        seekBarView = this
    }

    private fun createIconButton(
        id: Int,
        @DrawableRes icon: Int,
        contentDescription: String,
        tintColor: Int,
        sizeDp: Int,
        onClick: () -> Unit,
    ): ImageButton = ImageButton(overlayContext).apply {
        this.id = id
        setImageResource(icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        imageTintList = ColorStateList.valueOf(tintColor)
        background = null
        this.contentDescription = contentDescription
        val padding = dp((sizeDp * 0.22f).roundToInt())
        setPadding(padding, padding, padding, padding)
        setOnClickListener {
            showControlsTemporarily(shouldAnimate = false)
            onClick()
        }
        interactiveButtons.add(this)
    }

    private fun createPillPlayButton(
        tintColor: Int,
        fillColor: Int,
        widthDp: Int,
        heightDp: Int,
        cornerRadiusDp: Int,
    ): ImageButton = ImageButton(overlayContext).apply {
        id = R.id.custom_pip_play_pause
        setImageResource(coreUiR.drawable.ic_play)
        scaleType = ImageView.ScaleType.FIT_CENTER
        imageTintList = ColorStateList.valueOf(tintColor)
        background = roundedSurfaceDrawable(fillColor, dp(cornerRadiusDp).toFloat())
        contentDescription = context.getString(coreUiR.string.player_controls_play_pause)
        val padH = dp((widthDp * 0.22f).roundToInt())
        val padV = dp((heightDp * 0.20f).roundToInt())
        setPadding(padH, padV, padH, padV)
        setOnClickListener {
            showControlsTemporarily(shouldAnimate = false)
            togglePlayPause()
        }
        playPauseButtonView = this
        interactiveButtons.add(this)
    }

    private fun createGlassButton(
        id: Int,
        @DrawableRes icon: Int,
        contentDescription: String,
        isLarge: Boolean,
        isAccentActive: Boolean,
        onClick: () -> Unit,
    ): ImageButton = ImageButton(overlayContext).apply {
        this.id = id
        setImageResource(icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        imageTintList = ColorStateList.valueOf(
            if (isAccentActive) CustomPipTheme.GLASS_ACCENT else CustomPipTheme.GLASS_ICON,
        )
        background = glassButtonDrawable(
            isLarge = isLarge,
            isAccentActive = isAccentActive,
            strokeWidthPx = dp(1),
        )
        this.contentDescription = contentDescription
        val padding = dp(if (isLarge) 9 else 6)
        setPadding(padding, padding, padding, padding)
        setOnClickListener {
            showControlsTemporarily(shouldAnimate = false)
            onClick()
        }
        interactiveButtons.add(this)
    }

    private fun createTimeText(
        textColor: Int,
        sizeSp: Float,
    ): TextView = TextView(overlayContext).apply {
        id = R.id.custom_pip_time
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        fontFeatureSettings = "tnum"
        text = "00:00"
        maxLines = 1
    }

    private fun horizontalGroup(gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout = LinearLayout(overlayContext).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
    }

    private fun togglePlayPause() {
        attachedPlayer?.let { player ->
            if (player.isPlaying) player.pause() else player.play()
        }
    }

    private fun closeAndStop() {
        dismiss()
        onStopPlayback()
    }

    private fun toggleSubtitles() {
        isSubtitlesVisible = !isSubtitlesVisible
        playerView?.subtitleView?.visibility = if (isSubtitlesVisible) View.VISIBLE else View.GONE
        updateSubtitleButtonAppearance()
    }

    private fun updateSubtitleButtonAppearance() {
        val button = subtitleButtonView ?: return
        val theme = resolveTheme()
        if (activeStyle == CustomPictureInPictureStyle.MICRO_EXPAND_HUD) {
            button.imageTintList = ColorStateList.valueOf(
                if (isSubtitlesVisible) CustomPipTheme.GLASS_ACCENT else CustomPipTheme.GLASS_ICON,
            )
            button.background = glassButtonDrawable(
                isLarge = false,
                isAccentActive = isSubtitlesVisible,
                strokeWidthPx = dp(1),
            )
            return
        }
        button.imageTintList = ColorStateList.valueOf(
            if (isSubtitlesVisible) theme.accentColor else theme.iconColor,
        )
    }

    private fun updatePlayPauseButton(isPlaying: Boolean) {
        playPauseButtonView?.setImageResource(
            if (isPlaying) coreUiR.drawable.ic_pause else coreUiR.drawable.ic_play,
        )
    }

    private fun syncPlaybackProgress() {
        val player = attachedPlayer ?: return
        val durationMs = player.duration.takeIf { it > 0L } ?: 0L
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        seekBarView?.updateProgress(positionMs = positionMs, durationMs = durationMs)
        passiveProgressView?.updateProgress(positionMs = positionMs, durationMs = durationMs)
        if (!isScrubbingProgress) {
            timeTextView?.text = formatTime(positionMs)
        }
        durationTextView?.text = formatTime(durationMs)
    }

    private fun syncVideoTitle() {
        val titleView = titleTextView ?: return
        val item = attachedPlayer?.currentMediaItem
        val metadataTitle = item?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
        val fallbackTitle = item?.localConfiguration?.uri?.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
        titleView.text = metadataTitle ?: fallbackTitle ?: context.getString(coreUiR.string.pip_mode_custom)
    }

    private fun configureSubtitleView(
        videoView: PlayerView,
        windowWidthPx: Int,
        bottomPaddingFraction: Float,
    ) {
        val subtitleView = videoView.subtitleView ?: return
        val widthDp = windowWidthPx / density
        val textSizeSp = (widthDp * 0.044f).coerceIn(11f, 15f)
        subtitleView.setApplyEmbeddedStyles(false)
        subtitleView.setApplyEmbeddedFontSizes(false)
        subtitleView.setStyle(
            CaptionStyleCompat(
                Color.WHITE,
                Color.TRANSPARENT,
                Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                0xD9000000.toInt(),
                Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            ),
        )
        subtitleView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        subtitleView.setBottomPaddingFraction(bottomPaddingFraction)
        subtitleView.visibility = if (isSubtitlesVisible) View.VISIBLE else View.GONE
    }

    private fun forceOpaqueVideoSurface(
        videoView: PlayerView,
        backgroundColor: Int,
    ) {
        videoView.setBackgroundColor(backgroundColor)
        videoView.setShutterBackgroundColor(backgroundColor)
        videoView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        when (val surface = videoView.videoSurfaceView) {
            is TextureView -> surface.isOpaque = true
            is SurfaceView -> {
                surface.setZOrderOnTop(false)
                surface.holder.setFormat(PixelFormat.OPAQUE)
            }
        }
    }

    private fun openPlayer() {
        val playbackUri = attachedPlayer?.currentMediaItem?.localConfiguration?.uri
        dismiss()
        context.startActivity(
            Intent(context, PlayerActivity::class.java).apply {
                if (playbackUri != null) {
                    action = Intent.ACTION_VIEW
                    data = playbackUri
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
        )
    }

    private fun resolveTheme(): CustomPipTheme = CustomPipTheme.resolve(isDarkTheme())

    private fun createOverlayContext(baseContext: Context): Context {
        val displayManager = baseContext.getSystemService(DisplayManager::class.java)
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return baseContext
        return baseContext
            .createDisplayContext(defaultDisplay)
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }

    private fun measureSideIslandHeight(island: View): Int {
        if (island.height > 0) return island.height
        val widthSpec = View.MeasureSpec.makeMeasureSpec(
            dp(CustomPipMetrics.ISLAND_SIDE_WIDTH_DP),
            View.MeasureSpec.EXACTLY,
        )
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        island.measure(widthSpec, heightSpec)
        return island.measuredHeight.takeIf { it > 0 } ?: dp(164)
    }

    private fun setViewSize(
        view: View?,
        width: Int,
        height: Int,
    ) {
        val target = view ?: return
        val lp = target.layoutParams ?: return
        if (lp.width == width && lp.height == height) return
        lp.width = width
        lp.height = height
        target.layoutParams = lp
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun lerp(
        start: Float,
        end: Float,
        fraction: Float,
    ): Float = start + (end - start) * fraction

    private fun formatTime(positionMs: Long): String {
        val totalSeconds = positionMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun registerConfigurationCallbacks() {
        if (isConfigurationCallbackRegistered) return
        context.applicationContext.registerComponentCallbacks(configurationCallbacks)
        isConfigurationCallbackRegistered = true
    }

    private fun unregisterConfigurationCallbacks() {
        if (!isConfigurationCallbackRegistered) return
        context.applicationContext.unregisterComponentCallbacks(configurationCallbacks)
        isConfigurationCallbackRegistered = false
    }

    private fun updateAnchorFromDraggedWindow(
        windowX: Int,
        windowY: Int,
    ) {
        val geometry = currentGeometry ?: return
        if (!areControlsVisible) {
            anchorVideoX = windowX
            anchorVideoY = windowY
            return
        }
        when (geometry.style) {
            CustomPictureInPictureStyle.DOCK_MORPH -> {
                anchorVideoX = windowX
                anchorVideoY = windowY
            }

            CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> {
                anchorVideoX = windowX + (geometry.expandedVideoWidth - geometry.collapsedVideoWidth) / 2
                anchorVideoY = windowY + (geometry.expandedVideoHeight - geometry.collapsedVideoHeight) / 2
            }

            CustomPictureInPictureStyle.DETACHED_ISLAND -> {
                anchorVideoX = windowX + geometry.detachedVideoOffsetX
                anchorVideoY = windowY + geometry.detachedVideoOffsetY
            }

            CustomPictureInPictureStyle.SPLIT_SHUTTER -> {
                anchorVideoX = windowX + (geometry.expandedVideoWidth - geometry.collapsedVideoWidth) / 2
                anchorVideoY = windowY +
                    dp(CustomPipMetrics.SHUTTER_TOP_HEIGHT_DP) +
                    (geometry.expandedVideoHeight - geometry.collapsedVideoHeight) / 2
            }
        }
    }

    private inner class PipWindowLayout(
        context: Context,
    ) : FrameLayout(context) {
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private val scaleDetector = ScaleGestureDetector(context, ScaleListener()).apply {
            isQuickScaleEnabled = false
        }
        private var isScaling = false
        private var isDragging = false
        private var isForwardingSeek = false
        private var didMove = false
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0
        private var startUserWidth = 0
        private var startAnchorX = 0
        private var startAnchorY = 0
        private var startFocusX = 0f
        private var startFocusY = 0f
        private var startSpan = 1f

        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                captureStart(event)
                isForwardingSeek = isEventOnView(seekBarView, event)
            }

            if (isForwardingSeek) {
                val handled = super.dispatchTouchEvent(event)
                if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    isForwardingSeek = false
                }
                return handled
            }

            scaleDetector.onTouchEvent(event)
            if (isScaling || event.pointerCount >= 2) {
                if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    isScaling = false
                }
                return true
            }

            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val distance = hypot(
                        (event.rawX - downRawX).toDouble(),
                        (event.rawY - downRawY).toDouble(),
                    )
                    if (!isDragging && distance > touchSlop) {
                        isDragging = true
                        didMove = true
                        if (transitionAnimator != null) {
                            cancelRunningAnimations()
                            applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = false)
                        }
                    }
                    if (isDragging) {
                        dragWindowTo(
                            rawX = startX + (event.rawX - downRawX).roundToInt(),
                            rawY = startY + (event.rawY - downRawY).roundToInt(),
                        )
                        return true
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (didMove) {
                        if (activeStyle == CustomPictureInPictureStyle.DETACHED_ISLAND && areControlsVisible) {
                            applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = false)
                        }
                        return true
                    }
                    val isOnButton = interactiveButtons.any { isEventOnView(it, event) }
                    val isOnChrome = areControlsVisible && chromeContainers.any { isEventOnView(it, event) }
                    super.dispatchTouchEvent(event)
                    if (isOnButton) return true
                    if (isOnChrome) {
                        showControlsTemporarily(shouldAnimate = false)
                    } else {
                        toggleControls()
                    }
                    return true
                }

                MotionEvent.ACTION_CANCEL -> isDragging = false
            }

            if (!isDragging) {
                return super.dispatchTouchEvent(event)
            }
            return true
        }

        private fun captureStart(event: MotionEvent) {
            val params = windowLayoutParams
            isScaling = false
            isDragging = false
            isForwardingSeek = false
            didMove = false
            downRawX = event.rawX
            downRawY = event.rawY
            startX = params?.x ?: 0
            startY = params?.y ?: 0
            startUserWidth = userVideoWidthPx
            startAnchorX = anchorVideoX
            startAnchorY = anchorVideoY
        }

        private fun dragWindowTo(
            rawX: Int,
            rawY: Int,
        ) {
            val params = windowLayoutParams ?: return
            val safe = currentSafeBounds()
            val maxX = (safe.right - params.width).coerceAtLeast(safe.left)
            val maxY = (safe.bottom - params.height).coerceAtLeast(safe.top)
            val clampedX = rawX.coerceIn(safe.left, maxX)
            val clampedY = rawY.coerceIn(safe.top, maxY)
            commitWindowRect(Rect(clampedX, clampedY, clampedX + params.width, clampedY + params.height))
            updateAnchorFromDraggedWindow(clampedX, clampedY)
        }

        private fun isEventOnView(
            view: View?,
            event: MotionEvent,
        ): Boolean {
            if (view == null || view.visibility != VISIBLE || view.alpha < 0.5f) return false
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            val x = event.rawX
            val y = event.rawY
            return x >= location[0] &&
                x < location[0] + view.width &&
                y >= location[1] &&
                y < location[1] + view.height
        }

        private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                if (windowLayoutParams == null) return false
                cancelRunningAnimations()
                isScaling = true
                didMove = true
                startUserWidth = userVideoWidthPx
                startAnchorX = anchorVideoX
                startAnchorY = anchorVideoY
                startFocusX = detector.focusX
                startFocusY = detector.focusY
                startSpan = detector.currentSpan.coerceAtLeast(1f)
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val safe = currentSafeBounds()
                val scale = detector.currentSpan / startSpan
                val nextUserWidth = CustomPipLayoutEngine.clampVideoWidth(
                    desiredWidth = (startUserWidth * scale).roundToInt(),
                    safeBounds = safe,
                    density = density,
                )
                val widthRatio = if (startUserWidth == 0) 1f else nextUserWidth.toFloat() / startUserWidth
                userVideoWidthPx = nextUserWidth
                anchorVideoX = (startAnchorX + startFocusX - startFocusX * widthRatio).roundToInt()
                anchorVideoY = (startAnchorY + startFocusY - startFocusY * widthRatio).roundToInt()
                applyStyleAndGeometry(shouldAnimate = false, shouldForceRebuildChrome = false)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    }
}
