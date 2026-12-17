package one.only.player.feature.player.service.pip

import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import android.view.ViewOutlineProvider
import android.view.WindowManager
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
import one.only.player.core.ui.R as coreUiR
import one.only.player.feature.player.PlayerActivity
import one.only.player.feature.player.R

// 自定义悬浮画中画（方案 B · 底部独立控制托盘）：隐藏控栏时为纯视频窗口（不显示进度条），展开后底部滑出可拖拽进度轨与控制托盘。
@OptIn(UnstableApi::class)
internal class CustomPictureInPictureOverlay(
    private val context: Context,
    private val onStopPlayback: () -> Unit,
    private val isDarkTheme: () -> Boolean,
) {
    companion object {
        private const val TAG = "CustomPipOverlay"
        private const val WINDOW_ASPECT = 16f / 9f
        private const val WINDOW_WIDTH_DP = 296
        private const val WINDOW_MIN_WIDTH_DP = 176
        private const val WINDOW_MARGIN_DP = 12
        private const val WINDOW_CORNER_RADIUS_DP = 18
        private const val SEEK_BAR_HEIGHT_DP = 14
        private const val DOCK_ROW_HEIGHT_DP = 40
        private const val DOCK_TOTAL_HEIGHT_DP = SEEK_BAR_HEIGHT_DP + DOCK_ROW_HEIGHT_DP
        private const val TIME_LABEL_MIN_WIDTH_DP = 236
        private const val CONTROLS_HIDE_DELAY_MS = 3200L
        private const val PROGRESS_POLL_INTERVAL_MS = 250L
        private const val BUTTON_SIZE_DP = 28
        private const val PLAY_BUTTON_SIZE_DP = 32
        private const val SUBTITLE_BOTTOM_PADDING_FRACTION = 0.06f

        private const val DARK_VIDEO_BG = 0xFF0E1016.toInt()
        private const val DARK_DOCK_COLOR = 0xFF171A22.toInt()
        private const val DARK_BORDER_COLOR = 0x24FFFFFF
        private const val DARK_ICON_COLOR = 0xFFEEF2FF.toInt()
        private const val DARK_MUTED_COLOR = 0xFF94A3B8.toInt()
        private const val DARK_PLAY_FILL = 0x38818CF8
        private const val DARK_PLAY_ICON = 0xFFA5B4FC.toInt()
        private const val DARK_ACCENT_COLOR = 0xFF38BDF8.toInt()
        private const val DARK_TRACK_COLOR = 0x29FFFFFF
        private const val DARK_FILL_START = 0xFF38BDF8.toInt()
        private const val DARK_FILL_END = 0xFF818CF8.toInt()
        private const val DARK_THUMB_COLOR = 0xFFFFFFFF.toInt()
        private const val DARK_THUMB_RING = 0x4D000000

        private const val LIGHT_VIDEO_BG = 0xFF10131A.toInt()
        private const val LIGHT_DOCK_COLOR = 0xFFFBFCFE.toInt()
        private const val LIGHT_BORDER_COLOR = 0x1F0F172A
        private const val LIGHT_ICON_COLOR = 0xFF111827.toInt()
        private const val LIGHT_MUTED_COLOR = 0xFF64748B.toInt()
        private const val LIGHT_PLAY_FILL = 0x1F2563EB
        private const val LIGHT_PLAY_ICON = 0xFF2563EB.toInt()
        private const val LIGHT_ACCENT_COLOR = 0xFF2563EB.toInt()
        private const val LIGHT_TRACK_COLOR = 0x1F0F172A
        private const val LIGHT_FILL_START = 0xFF2563EB.toInt()
        private const val LIGHT_FILL_END = 0xFF4F46E5.toInt()
        private const val LIGHT_THUMB_COLOR = 0xFF2563EB.toInt()
        private const val LIGHT_THUMB_RING = 0xFFFFFFFF.toInt()
    }

    private data class OverlayTheme(
        val videoBackground: Int,
        val dockColor: Int,
        val borderColor: Int,
        val iconColor: Int,
        val mutedColor: Int,
        val playFill: Int,
        val playIconColor: Int,
        val accentColor: Int,
        val trackColor: Int,
        val fillStartColor: Int,
        val fillEndColor: Int,
        val thumbColor: Int,
        val thumbRingColor: Int,
    )

    private data class OverlaySize(
        val width: Int,
        val videoHeight: Int,
        val totalHeight: Int,
    )

    private val overlayContext: Context = createOverlayContext(context)
    private val windowManager: WindowManager = overlayContext.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rootView: PipWindowLayout? = null
    private var videoContainerView: FrameLayout? = null
    private var playerView: PlayerView? = null
    private var backgroundView: View? = null
    private var controlsView: LinearLayout? = null
    private var seekBarView: PipSeekBarView? = null
    private var timeTextView: TextView? = null
    private var subtitleButtonView: ImageButton? = null
    private var attachedPlayer: Player? = null
    private var playerListener: Player.Listener? = null
    private var windowLayoutParams: WindowManager.LayoutParams? = null
    private var areControlsVisible = true
    private var isSubtitlesVisible = true
    private var isScrubbingProgress = false
    private var isConfigurationCallbackRegistered = false

    private val hideControlsRunnable = Runnable { setControlsVisible(isVisible = false) }
    private val progressUpdateRunnable = object : Runnable {
        override fun run() {
            if (!areControlsVisible || isScrubbingProgress || rootView == null) return
            syncPlaybackProgress()
            mainHandler.postDelayed(this, PROGRESS_POLL_INTERVAL_MS)
        }
    }

    private val configurationCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            mainHandler.post {
                applyTheme()
                val params = windowLayoutParams ?: return@post
                updateWindowLayout(
                    desiredWidth = params.width,
                    x = params.x,
                    y = params.y,
                )
            }
        }

        override fun onLowMemory() = Unit
    }

    fun show(player: Player): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        if (rootView != null) {
            applyTheme()
            attachPlayer(player)
            showControlsTemporarily()
            return true
        }

        val overlayView = createOverlayView()
        val params = createLayoutParams()
        return try {
            windowManager.addView(overlayView, params)
            rootView = overlayView
            windowLayoutParams = params
            registerConfigurationCallbacks()
            applyLayoutMetrics(params.width)
            attachPlayer(player)
            showControlsTemporarily()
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

    fun dismiss() {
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
        areControlsVisible = true
        isScrubbingProgress = false
    }

    private fun clearViewReferences() {
        videoContainerView = null
        playerView = null
        backgroundView = null
        controlsView = null
        seekBarView = null
        timeTextView = null
        subtitleButtonView = null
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
        playerView?.let { view ->
            view.post {
                val theme = resolveTheme()
                forceOpaqueVideoSurface(view, theme.videoBackground)
                configureSubtitleView(view, windowLayoutParams?.width ?: dp(WINDOW_WIDTH_DP))
            }
        }
    }

    private fun createOverlayView(): PipWindowLayout {
        val theme = resolveTheme()
        val root = PipWindowLayout(overlayContext).apply {
            background = windowBackground(theme)
            foreground = windowBorderForeground(theme)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(
                    view: View,
                    outline: Outline,
                ) {
                    outline.setRoundRect(
                        0,
                        0,
                        view.width,
                        view.height,
                        dp(WINDOW_CORNER_RADIUS_DP).toFloat(),
                    )
                }
            }
            clipToOutline = true
            elevation = 0f
            translationZ = 0f
            outlineAmbientShadowColor = Color.TRANSPARENT
            outlineSpotShadowColor = Color.TRANSPARENT
            contentDescription = context.getString(coreUiR.string.custom_pip_drag)
        }

        val column = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.VERTICAL
        }

        val videoContainer = FrameLayout(overlayContext)
        videoContainerView = videoContainer

        val underlay = View(overlayContext).apply {
            setBackgroundColor(theme.videoBackground)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        backgroundView = underlay
        videoContainer.addView(
            underlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val videoView = LayoutInflater.from(overlayContext).inflate(
            R.layout.view_custom_pip_player,
            videoContainer,
            false,
        ) as PlayerView
        videoView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        videoView.setKeepContentOnPlayerReset(true)
        forceOpaqueVideoSurface(videoView, theme.videoBackground)
        configureSubtitleView(videoView, dp(WINDOW_WIDTH_DP))
        playerView = videoView
        videoContainer.addView(
            videoView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val initialVideoHeight = (dp(WINDOW_WIDTH_DP) / WINDOW_ASPECT).roundToInt()
        column.addView(
            videoContainer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                initialVideoHeight,
            ),
        )

        val controls = createDockControls(theme)
        controlsView = controls
        column.addView(
            controls,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        root.addView(
            column,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        return root
    }

    private fun createDockControls(theme: OverlayTheme): LinearLayout {
        val container = LinearLayout(overlayContext).apply {
            id = R.id.custom_pip_controls
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.dockColor)
        }

        val seekBar = PipSeekBarView(overlayContext).apply {
            id = R.id.custom_pip_seek_bar
            contentDescription = context.getString(coreUiR.string.custom_pip_seek_bar)
            applyColors(
                trackColor = theme.trackColor,
                fillStartColor = theme.fillStartColor,
                fillEndColor = theme.fillEndColor,
                thumbColor = theme.thumbColor,
                thumbRingColor = theme.thumbRingColor,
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
                showControlsTemporarily()
            }
        }
        seekBarView = seekBar
        container.addView(
            seekBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(SEEK_BAR_HEIGHT_DP),
            ),
        )

        val dockRow = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), dp(2))
        }

        val leftGroup = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val openButton = dockButton(
            icon = R.drawable.ic_fullscreen,
            contentDescription = context.getString(coreUiR.string.custom_pip_open_player),
            tintColor = theme.iconColor,
            onClick = ::openPlayer,
        ).apply { id = R.id.custom_pip_open }
        val timeText = TextView(overlayContext).apply {
            id = R.id.custom_pip_time
            setTextColor(theme.mutedColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            fontFeatureSettings = "tnum"
            text = "00:00"
            maxLines = 1
        }
        timeTextView = timeText
        leftGroup.addView(openButton, LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)))
        leftGroup.addView(
            timeText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = dp(4)
            },
        )

        val centerGroup = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val previousButton = dockButton(
            icon = coreUiR.drawable.ic_skip_prev,
            contentDescription = context.getString(coreUiR.string.player_controls_previous),
            tintColor = theme.iconColor,
            onClick = { attachedPlayer?.seekToPrevious() },
        ).apply { id = R.id.custom_pip_previous }
        val playPauseButton = dockButton(
            icon = coreUiR.drawable.ic_play,
            contentDescription = context.getString(coreUiR.string.player_controls_play_pause),
            tintColor = theme.playIconColor,
            fillColor = theme.playFill,
            sizeDp = PLAY_BUTTON_SIZE_DP,
            onClick = {
                attachedPlayer?.let { player ->
                    if (player.isPlaying) player.pause() else player.play()
                }
            },
        ).apply { id = R.id.custom_pip_play_pause }
        val nextButton = dockButton(
            icon = coreUiR.drawable.ic_skip_next,
            contentDescription = context.getString(coreUiR.string.player_controls_next),
            tintColor = theme.iconColor,
            onClick = { attachedPlayer?.seekToNext() },
        ).apply { id = R.id.custom_pip_next }
        centerGroup.addView(previousButton, LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)))
        centerGroup.addView(
            playPauseButton,
            LinearLayout.LayoutParams(dp(PLAY_BUTTON_SIZE_DP), dp(PLAY_BUTTON_SIZE_DP)).apply {
                marginStart = dp(6)
                marginEnd = dp(6)
            },
        )
        centerGroup.addView(nextButton, LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)))

        val rightGroup = LinearLayout(overlayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val subtitleButton = dockButton(
            icon = coreUiR.drawable.ic_subtitle_track,
            contentDescription = context.getString(coreUiR.string.custom_pip_toggle_subtitles),
            tintColor = if (isSubtitlesVisible) theme.accentColor else theme.mutedColor,
            onClick = ::toggleSubtitles,
        ).apply { id = R.id.custom_pip_subtitles }
        subtitleButtonView = subtitleButton
        val closeButton = dockButton(
            icon = coreUiR.drawable.ic_close,
            contentDescription = context.getString(coreUiR.string.player_panel_close),
            tintColor = theme.iconColor,
            onClick = {
                dismiss()
                onStopPlayback()
            },
        ).apply { id = R.id.custom_pip_close }
        rightGroup.addView(subtitleButton, LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)))
        rightGroup.addView(
            closeButton,
            LinearLayout.LayoutParams(dp(BUTTON_SIZE_DP), dp(BUTTON_SIZE_DP)).apply {
                marginStart = dp(2)
            },
        )

        dockRow.addView(
            leftGroup,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        dockRow.addView(
            centerGroup,
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                1f,
            ),
        )
        dockRow.addView(
            rightGroup,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        container.addView(
            dockRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(DOCK_ROW_HEIGHT_DP),
            ),
        )
        return container
    }

    private fun dockButton(
        @DrawableRes icon: Int,
        contentDescription: String,
        tintColor: Int,
        fillColor: Int = Color.TRANSPARENT,
        sizeDp: Int = BUTTON_SIZE_DP,
        onClick: () -> Unit,
    ): ImageButton = ImageButton(overlayContext).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        imageTintList = ColorStateList.valueOf(tintColor)
        background = if (fillColor == Color.TRANSPARENT) null else circleBackground(fillColor)
        this.contentDescription = contentDescription
        val padding = dp((sizeDp * 0.22f).roundToInt())
        setPadding(padding, padding, padding, padding)
        setOnClickListener {
            showControlsTemporarily()
            onClick()
        }
    }

    private fun applyTheme() {
        val theme = resolveTheme()
        val root = rootView ?: return
        root.background = windowBackground(theme)
        root.foreground = windowBorderForeground(theme)
        backgroundView?.setBackgroundColor(theme.videoBackground)
        controlsView?.setBackgroundColor(theme.dockColor)
        playerView?.let { view -> forceOpaqueVideoSurface(view, theme.videoBackground) }
        seekBarView?.applyColors(
            trackColor = theme.trackColor,
            fillStartColor = theme.fillStartColor,
            fillEndColor = theme.fillEndColor,
            thumbColor = theme.thumbColor,
            thumbRingColor = theme.thumbRingColor,
        )
        timeTextView?.setTextColor(theme.mutedColor)

        val iconTint = ColorStateList.valueOf(theme.iconColor)
        val regularButtons = intArrayOf(
            R.id.custom_pip_open,
            R.id.custom_pip_close,
            R.id.custom_pip_previous,
            R.id.custom_pip_next,
        )
        regularButtons.forEach { id ->
            root.findViewById<ImageButton>(id)?.imageTintList = iconTint
        }
        root.findViewById<ImageButton>(R.id.custom_pip_play_pause)?.let { button ->
            button.imageTintList = ColorStateList.valueOf(theme.playIconColor)
            button.background = circleBackground(theme.playFill)
        }
        updateSubtitleButtonAppearance(theme)
    }

    private fun resolveTheme(): OverlayTheme = if (isDarkTheme()) {
        OverlayTheme(
            videoBackground = DARK_VIDEO_BG,
            dockColor = DARK_DOCK_COLOR,
            borderColor = DARK_BORDER_COLOR,
            iconColor = DARK_ICON_COLOR,
            mutedColor = DARK_MUTED_COLOR,
            playFill = DARK_PLAY_FILL,
            playIconColor = DARK_PLAY_ICON,
            accentColor = DARK_ACCENT_COLOR,
            trackColor = DARK_TRACK_COLOR,
            fillStartColor = DARK_FILL_START,
            fillEndColor = DARK_FILL_END,
            thumbColor = DARK_THUMB_COLOR,
            thumbRingColor = DARK_THUMB_RING,
        )
    } else {
        OverlayTheme(
            videoBackground = LIGHT_VIDEO_BG,
            dockColor = LIGHT_DOCK_COLOR,
            borderColor = LIGHT_BORDER_COLOR,
            iconColor = LIGHT_ICON_COLOR,
            mutedColor = LIGHT_MUTED_COLOR,
            playFill = LIGHT_PLAY_FILL,
            playIconColor = LIGHT_PLAY_ICON,
            accentColor = LIGHT_ACCENT_COLOR,
            trackColor = LIGHT_TRACK_COLOR,
            fillStartColor = LIGHT_FILL_START,
            fillEndColor = LIGHT_FILL_END,
            thumbColor = LIGHT_THUMB_COLOR,
            thumbRingColor = LIGHT_THUMB_RING,
        )
    }

    private fun windowBackground(theme: OverlayTheme): GradientDrawable = GradientDrawable().apply {
        setColor(theme.dockColor)
        cornerRadius = dp(WINDOW_CORNER_RADIUS_DP).toFloat()
    }

    private fun windowBorderForeground(theme: OverlayTheme): GradientDrawable = GradientDrawable().apply {
        setColor(Color.TRANSPARENT)
        cornerRadius = dp(WINDOW_CORNER_RADIUS_DP).toFloat()
        setStroke(dp(1).coerceAtLeast(1), theme.borderColor)
    }

    private fun configureSubtitleView(
        videoView: PlayerView,
        windowWidthPx: Int,
    ) {
        val subtitleView = videoView.subtitleView ?: return
        val widthDp = windowWidthPx / context.resources.displayMetrics.density
        // 小窗内按窗宽给出清晰可读的固定字号下限，并改用描边白字避免生硬黑底框。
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
        subtitleView.setBottomPaddingFraction(SUBTITLE_BOTTOM_PADDING_FRACTION)
        subtitleView.visibility = if (isSubtitlesVisible) View.VISIBLE else View.GONE
    }

    private fun toggleSubtitles() {
        isSubtitlesVisible = !isSubtitlesVisible
        playerView?.subtitleView?.visibility = if (isSubtitlesVisible) View.VISIBLE else View.GONE
        updateSubtitleButtonAppearance(resolveTheme())
    }

    private fun updateSubtitleButtonAppearance(theme: OverlayTheme) {
        subtitleButtonView?.imageTintList = ColorStateList.valueOf(
            if (isSubtitlesVisible) theme.accentColor else theme.mutedColor,
        )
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
        Logger.debug(
            TAG,
            "Custom pip surface=${videoView.videoSurfaceView?.javaClass?.simpleName}",
        )
    }

    private fun circleBackground(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun updatePlayPauseButton(isPlaying: Boolean) {
        val button = rootView?.findViewById<ImageButton>(R.id.custom_pip_play_pause) ?: return
        button.setImageResource(if (isPlaying) coreUiR.drawable.ic_pause else coreUiR.drawable.ic_play)
    }

    private fun syncPlaybackProgress() {
        val player = attachedPlayer ?: return
        val durationMs = player.duration.takeIf { it > 0L } ?: 0L
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        seekBarView?.updateProgress(positionMs = positionMs, durationMs = durationMs)
        if (!isScrubbingProgress) {
            timeTextView?.text = formatTime(positionMs)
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

    private fun toggleControls() {
        if (areControlsVisible) {
            setControlsVisible(isVisible = false)
        } else {
            showControlsTemporarily()
        }
    }

    private fun showControlsTemporarily() {
        setControlsVisible(isVisible = true)
        mainHandler.removeCallbacks(hideControlsRunnable)
        mainHandler.postDelayed(hideControlsRunnable, CONTROLS_HIDE_DELAY_MS)
    }

    private fun setControlsVisible(isVisible: Boolean) {
        val didChange = areControlsVisible != isVisible
        areControlsVisible = isVisible
        // 隐藏控栏时不展示进度条与托盘，仅保留纯视频画面与字幕。
        controlsView?.visibility = if (isVisible) View.VISIBLE else View.GONE

        if (isVisible) {
            syncPlaybackProgress()
            mainHandler.removeCallbacks(progressUpdateRunnable)
            mainHandler.postDelayed(progressUpdateRunnable, PROGRESS_POLL_INTERVAL_MS)
        } else {
            mainHandler.removeCallbacks(hideControlsRunnable)
            mainHandler.removeCallbacks(progressUpdateRunnable)
        }

        if (didChange) {
            val params = windowLayoutParams ?: return
            updateWindowLayout(
                desiredWidth = params.width,
                x = params.x,
                y = params.y,
            )
        }
    }

    private fun createLayoutParams(): WindowManager.LayoutParams {
        val bounds = screenBounds()
        val size = defaultWindowSize(bounds)
        val margin = dp(WINDOW_MARGIN_DP)
        return WindowManager.LayoutParams(
            size.width,
            size.totalHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (bounds.width() - size.width - margin).coerceAtLeast(margin)
            y = (bounds.height() - size.totalHeight - margin * 4).coerceAtLeast(margin)
            title = context.getString(coreUiR.string.pip_mode_custom)
            alpha = 1f
        }
    }

    private fun updateWindowLayout(
        desiredWidth: Int,
        x: Int,
        y: Int,
    ) {
        val params = windowLayoutParams ?: return
        val view = rootView ?: return
        val bounds = screenBounds()
        val size = fitSize(desiredWidth = desiredWidth, bounds = bounds)

        applyLayoutMetrics(size.width)
        val maxX = (bounds.width() - size.width).coerceAtLeast(0)
        val maxY = (bounds.height() - size.totalHeight).coerceAtLeast(0)
        params.width = size.width
        params.height = size.totalHeight
        params.x = x.coerceIn(0, maxX)
        params.y = y.coerceIn(0, maxY)
        windowManager.updateViewLayout(view, params)
        view.invalidateOutline()
    }

    private fun applyLayoutMetrics(widthPx: Int) {
        val videoHeight = (widthPx / WINDOW_ASPECT).roundToInt()
        videoContainerView?.let { container ->
            val lp = container.layoutParams
            if (lp != null && lp.height != videoHeight) {
                lp.height = videoHeight
                container.layoutParams = lp
            }
        }
        val widthDp = widthPx / context.resources.displayMetrics.density
        timeTextView?.visibility = if (widthDp >= TIME_LABEL_MIN_WIDTH_DP) View.VISIBLE else View.GONE
        playerView?.let { view -> configureSubtitleView(view, widthPx) }
    }

    private fun defaultWindowSize(bounds: Rect): OverlaySize = fitSize(
        desiredWidth = dp(WINDOW_WIDTH_DP),
        bounds = bounds,
    )

    private fun fitSize(
        desiredWidth: Int,
        bounds: Rect,
    ): OverlaySize {
        val dockHeight = if (areControlsVisible) dp(DOCK_TOTAL_HEIGHT_DP) else 0
        val minWidth = dp(WINDOW_MIN_WIDTH_DP)
        val maxWidth = bounds.width().coerceAtLeast(minWidth)
        val maxVideoHeight = (bounds.height() - dockHeight).coerceAtLeast(1)

        var resolvedWidth = desiredWidth.coerceIn(minWidth, maxWidth)
        var resolvedVideoHeight = (resolvedWidth / WINDOW_ASPECT).roundToInt()
        if (resolvedVideoHeight > maxVideoHeight) {
            resolvedVideoHeight = maxVideoHeight
            resolvedWidth = (resolvedVideoHeight * WINDOW_ASPECT).roundToInt().coerceIn(minWidth, maxWidth)
            resolvedVideoHeight = (resolvedWidth / WINDOW_ASPECT).roundToInt().coerceAtMost(maxVideoHeight)
        }
        return OverlaySize(
            width = resolvedWidth,
            videoHeight = resolvedVideoHeight,
            totalHeight = resolvedVideoHeight + dockHeight,
        )
    }

    private fun createOverlayContext(baseContext: Context): Context {
        val displayManager = baseContext.getSystemService(DisplayManager::class.java)
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return baseContext
        return baseContext
            .createDisplayContext(defaultDisplay)
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }

    private fun screenBounds(): Rect = Rect(windowManager.maximumWindowMetrics.bounds)

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).roundToInt()

    private fun formatTime(positionMs: Long): String {
        val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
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
        private var startWidth = 0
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
                    }
                    if (isDragging) {
                        val params = windowLayoutParams ?: return true
                        updateWindowLayout(
                            desiredWidth = params.width,
                            x = startX + (event.rawX - downRawX).roundToInt(),
                            y = startY + (event.rawY - downRawY).roundToInt(),
                        )
                        return true
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (!didMove) {
                        val handledByChild = super.dispatchTouchEvent(event)
                        if (!handledByChild || !isEventOnDockControl(event)) {
                            toggleControls()
                        }
                        return true
                    }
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
            startWidth = params?.width ?: 0
        }

        private fun isEventOnDockControl(event: MotionEvent): Boolean {
            if (!areControlsVisible) return false
            return isEventOnView(controlsView, event)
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
                val params = windowLayoutParams ?: return false
                isScaling = true
                didMove = true
                startWidth = params.width
                startX = params.x
                startY = params.y
                startFocusX = detector.focusX
                startFocusY = detector.focusY
                startSpan = detector.currentSpan.coerceAtLeast(1f)
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val scale = detector.currentSpan / startSpan
                val newWidth = (startWidth * scale).roundToInt()
                val widthScale = if (startWidth == 0) 1f else newWidth.toFloat() / startWidth
                updateWindowLayout(
                    desiredWidth = newWidth,
                    x = (startX + startFocusX - startFocusX * widthScale).roundToInt(),
                    y = (startY + startFocusY - startFocusY * widthScale).roundToInt(),
                )
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    }
}
