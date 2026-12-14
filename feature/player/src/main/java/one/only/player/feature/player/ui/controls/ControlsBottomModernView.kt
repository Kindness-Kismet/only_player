package one.only.player.feature.player.ui.controls

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.itos.coui.progressbar.CouiConicProgressRenderer
import com.itos.coui.progressbar.ProgressBar
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppButton
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.feature.player.LocalControlsVisibilityState
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.extensions.noRippleClickable
import one.only.player.feature.player.state.MediaPresentationState
import one.only.player.feature.player.state.durationFormatted
import one.only.player.feature.player.ui.MenuRoute
import one.only.player.feature.player.ui.PlayerControlBinding
import one.only.player.feature.player.ui.PlayerGlyph
import one.only.player.feature.player.ui.PlayerModeIcon
import one.only.player.feature.player.ui.panel.PlayerControlsColorScheme
import one.only.player.feature.player.ui.panel.playerControlsDock
import one.only.player.feature.player.ui.panel.rememberPlayerControlsColorScheme

@Composable
internal fun ControlsBottomModernView(
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    applyDock: Boolean = false,
    showButtonContainer: Boolean = true,
    mediaPresentationState: MediaPresentationState,
    pendingSeekPosition: Long?,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    bottomRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
    onSeek: (Long) -> Unit,
    onSeekEnd: () -> Unit,
) {
    // MIUIX 复刻上游原版底栏与滑条, 不走门面底衬与玻璃
    if (LocalDesignSystem.current == DesignSystem.MIUIX) {
        LegacyControlsBottomModernView(
            modifier = modifier,
            mediaPresentationState = mediaPresentationState,
            pendingSeekPosition = pendingSeekPosition,
            isPlaying = isPlaying,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPlayPauseClick = onPlayPauseClick,
            onPreviousClick = onPreviousClick,
            onNextClick = onNextClick,
            bottomRightControls = bottomRightControls,
            bindings = bindings,
            maxVisibleControls = maxVisibleControls,
            onOpenPanel = onOpenPanel,
            onSeek = onSeek,
            onSeekEnd = onSeekEnd,
        )
        return
    }
    val systemBarsPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val controlsVisibilityState = LocalControlsVisibilityState.current
    val displayedPosition = pendingSeekPosition ?: mediaPresentationState.position
    val displayedPendingPosition = (mediaPresentationState.duration - displayedPosition).coerceAtLeast(0L)
    val designSystem = LocalDesignSystem.current
    val colorScheme = rememberPlayerControlsColorScheme(applyDock = applyDock)
    Box(modifier.padding(systemBarsPadding)) {
        if (applyDock) {
            // dock 包住图标行与进度条并在进度条上方留出边距: 背景层贴底对齐高 104dp,
            // 顶边高出进度条上沿约 16dp, 锥光溢出仍由进度条自身绘制不被 dock 裁断。
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(104.dp)
                    .padding(horizontal = 4.dp)
                    .playerControlsDock(
                        dark = colorScheme.isDarkTheme,
                        fallbackColor = colorScheme.dockFallbackColor,
                    ),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModernSeekbar(
                modifier = Modifier.padding(
                    playerProgressHorizontalPadding(
                        containerHorizontalPadding = 8.dp,
                        trackEdgeInset = 7.dp,
                    ),
                ),
                position = displayedPosition.toFloat(),
                bufferedPosition = if (mediaPresentationState.isNetworkSource && pendingSeekPosition == null) {
                    mediaPresentationState.bufferedPosition.toFloat()
                } else {
                    null
                },
                duration = mediaPresentationState.duration.toFloat(),
                isPlaying = isPlaying,
                trackColor = colorScheme.seekbarTrackColor,
                onSeek = {
                    controlsVisibilityState?.showControls()
                    onSeek(it.toLong())
                },
                onSeekFinished = { onSeekEnd() },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalIndication provides NoOpIndication) {
                    PlayerPlayButton(
                        isPlaying = isPlaying,
                        colorScheme = colorScheme,
                        showContainer = showButtonContainer,
                        onClick = onPlayPauseClick,
                    )
                }
                var shouldShowPendingPosition by rememberSaveable { mutableStateOf(false) }
                val positionText = when (shouldShowPendingPosition) {
                    true -> "-${displayedPendingPosition.milliseconds.formatted()}"
                    false -> displayedPosition.milliseconds.formatted()
                }
                Column(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .noRippleClickable {
                            shouldShowPendingPosition = !shouldShowPendingPosition
                        },
                    verticalArrangement = Arrangement.Center,
                ) {
                    AppText(
                        text = positionText,
                        role = AppTextRole.FOOTNOTE1,
                        color = contentColor,
                        maxLines = 1,
                    )
                    AppText(
                        text = mediaPresentationState.durationFormatted,
                        role = AppTextRole.FOOTNOTE1,
                        color = contentColor.copy(alpha = 0.6f),
                        maxLines = 1,
                    )
                }
                if (designSystem == DesignSystem.COUI && showButtonContainer) {
                    AppButton(
                        onClick = onPreviousClick,
                        modifier = Modifier.size(48.dp).testTag("btn_previous_modern"),
                        isEnabled = hasPrevious,
                    ) {
                        PlayerModeIcon(
                            glyph = PlayerGlyph.Previous,
                            contentDescription = stringResource(R.string.player_controls_previous),
                            modifier = Modifier.size(24.dp),
                            tint = contentColor,
                        )
                    }
                } else {
                    AppIconButton(
                        modifier = Modifier.testTag("btn_previous_modern"),
                        onClick = onPreviousClick,
                        isEnabled = hasPrevious,
                    ) {
                        PlayerModeIcon(
                            glyph = PlayerGlyph.Previous,
                            contentDescription = stringResource(R.string.player_controls_previous),
                            modifier = Modifier.size(24.dp),
                            tint = if (hasPrevious) contentColor else contentColor.copy(alpha = 0.4f),
                        )
                    }
                }
                if (designSystem == DesignSystem.COUI && showButtonContainer) {
                    AppButton(
                        onClick = onNextClick,
                        modifier = Modifier.size(48.dp).testTag("btn_next_modern"),
                        isEnabled = hasNext,
                    ) {
                        PlayerModeIcon(
                            glyph = PlayerGlyph.Next,
                            contentDescription = stringResource(R.string.player_controls_next),
                            modifier = Modifier.size(24.dp),
                            tint = contentColor,
                        )
                    }
                } else {
                    AppIconButton(
                        modifier = Modifier.testTag("btn_next_modern"),
                        onClick = onNextClick,
                        isEnabled = hasNext,
                    ) {
                        PlayerModeIcon(
                            glyph = PlayerGlyph.Next,
                            contentDescription = stringResource(R.string.player_controls_next),
                            modifier = Modifier.size(24.dp),
                            tint = if (hasNext) contentColor else contentColor.copy(alpha = 0.4f),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                PlayerCornerControls(
                    controls = bottomRightControls,
                    bindings = bindings,
                    maxVisibleControls = maxVisibleControls,
                    contentColor = colorScheme.contentColor,
                    chipContainerColor = colorScheme.chipContainerColor,
                    showContainer = showButtonContainer,
                    onOpenPanel = onOpenPanel,
                )
            }
        }
    }
}

// 播放键底衬随设计系统与派发取色: M3/COUI 强调色底, MIUIX 半透底衬配派发图标色
@Composable
private fun PlayerPlayButton(
    isPlaying: Boolean,
    colorScheme: PlayerControlsColorScheme,
    showContainer: Boolean,
    onClick: () -> Unit,
) {
    val designSystem = LocalDesignSystem.current
    val appColors = rememberAppColors()
    // 关闭包裹时主键只留强调色图标, 保持主操作在裸图标里仍可辨识
    if (!showContainer) {
        Box(
            modifier = Modifier.size(52.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIconButton(
                modifier = Modifier.testTag("btn_play_pause_modern"),
                onClick = onClick,
            ) {
                Crossfade(
                    targetState = isPlaying,
                    animationSpec = tween(durationMillis = 120),
                    label = "play_pause_icon",
                ) { playing ->
                    PlayerModeIcon(
                        glyph = if (playing) PlayerGlyph.Pause else PlayerGlyph.Play,
                        contentDescription = stringResource(R.string.player_controls_play_pause),
                        modifier = Modifier.size(28.dp),
                        tint = appColors.primary,
                    )
                }
            }
        }
        return
    }
    val shape = if (designSystem == DesignSystem.COUI) RoundedCornerShape(percent = 50) else CircleShape
    val containerColor = when (designSystem) {
        DesignSystem.MATERIAL3 -> appColors.primary
        DesignSystem.MIUIX -> colorScheme.chipContainerColor
        DesignSystem.COUI -> appColors.primary
    }
    val iconTint = when (designSystem) {
        DesignSystem.MATERIAL3 -> appColors.onPrimary
        DesignSystem.MIUIX -> colorScheme.contentColor
        DesignSystem.COUI -> appColors.onPrimary
    }
    val buttonWidth = if (designSystem == DesignSystem.COUI) 56.dp else 52.dp
    val buttonHeight = if (designSystem == DesignSystem.COUI) 40.dp else 52.dp
    // COUI 模式主按钮走可形变胶囊按钮（按压形变与跟手位移），其余模式保持原底衬路径
    if (designSystem == DesignSystem.COUI) {
        AppButton(
            onClick = onClick,
            modifier = Modifier
                .size(width = buttonWidth, height = buttonHeight)
                .testTag("btn_play_pause_modern"),
            isPrimary = true,
        ) {
            Crossfade(
                targetState = isPlaying,
                animationSpec = tween(durationMillis = 120),
                label = "play_pause_icon",
            ) { playing ->
                PlayerModeIcon(
                    glyph = if (playing) PlayerGlyph.Pause else PlayerGlyph.Play,
                    contentDescription = stringResource(R.string.player_controls_play_pause),
                    modifier = Modifier.size(28.dp),
                    tint = Color.Unspecified,
                )
            }
        }
        return
    }
    Box(
        modifier = Modifier
            .size(width = buttonWidth, height = buttonHeight)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        AppIconButton(
            modifier = Modifier.testTag("btn_play_pause_modern"),
            onClick = onClick,
        ) {
            Crossfade(
                targetState = isPlaying,
                animationSpec = tween(durationMillis = 120),
                label = "play_pause_icon",
            ) { playing ->
                PlayerModeIcon(
                    glyph = if (playing) PlayerGlyph.Pause else PlayerGlyph.Play,
                    contentDescription = stringResource(R.string.player_controls_play_pause),
                    modifier = Modifier.size(28.dp),
                    tint = iconTint,
                )
            }
        }
    }
}

private object NoOpIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = NoOpIndicationNode()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class NoOpIndicationNode : Modifier.Node()

@Composable
private fun ModernSeekbar(
    modifier: Modifier = Modifier,
    position: Float,
    bufferedPosition: Float?,
    duration: Float,
    isPlaying: Boolean,
    trackColor: Color,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
) {
    val designSystem = LocalDesignSystem.current
    val appColors = rememberAppColors()
    val accentColor = appColors.primary
    val isDarkTheme = appColors.background.luminance() < 0.5f
    // COUI 模式使用通用锥光进度条: 锥光开启、按下时背景展开、部分缓冲时才显示缓冲段(本地全缓冲不画);
    // 组件仅在跳转完成时回调一次, 宿主按原有时序先登记待跳转位置再结束手势完成跳转。
    if (designSystem == DesignSystem.COUI && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val rendering = remember { runCatching { CouiConicProgressRenderer() } }
        val renderer = rendering.getOrNull()
        if (renderer != null) {
            val fraction = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
            val bufferedFraction = if (bufferedPosition != null && duration > 0f && bufferedPosition > 0f && bufferedPosition < duration) {
                (bufferedPosition / duration).coerceIn(0f, 1f)
            } else {
                null
            }
            ProgressBar(
                modifier = modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("seekbar_modern"),
                progress = fraction,
                bufferedProgress = bufferedFraction,
                playing = isPlaying,
                onSeek = { target ->
                    onSeek(target * duration)
                    onSeekFinished()
                },
                showConicLight = true,
                expandBackgroundOnPress = true,
                renderer = renderer,
                dark = isDarkTheme,
                thickness = 8.dp,
                color = accentColor,
                trackColor = trackColor,
            )
            return
        }
    }
    // 自绘滑条: 轨道、缓冲段与滑块共用同一套 fraction 坐标, 滑块半径即端点内缩,
    // 避免 Slider 组件三方测量不一致导致的竖直与横向错位; 容器高度与 COUI 进度条一致。
    val thumbRadius = when (designSystem) {
        DesignSystem.MATERIAL3 -> 7.dp
        DesignSystem.MIUIX -> 6.dp
        DesignSystem.COUI -> 8.dp
    }
    val trackHeight = when (designSystem) {
        DesignSystem.MATERIAL3 -> 4.dp
        DesignSystem.MIUIX -> 3.dp
        DesignSystem.COUI -> 6.dp
    }
    val fraction = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
    val bufferedFraction = bufferedPosition?.let { buffered ->
        if (duration > 0f) (buffered / duration).coerceIn(0f, 1f) else null
    }
    val latestDuration by rememberUpdatedState(duration)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnSeekFinished by rememberUpdatedState(onSeekFinished)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("seekbar_modern")
            .focusable(enabled = duration > 0f)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val total = duration
                if (total <= 0f) return@onPreviewKeyEvent false
                val step = (total * 0.01f).coerceAtLeast(1000f)
                val handled = when (event.key) {
                    Key.DirectionRight -> {
                        onSeek((position + step).coerceAtMost(total))
                        true
                    }

                    Key.DirectionLeft -> {
                        onSeek((position - step).coerceAtLeast(0f))
                        true
                    }

                    else -> false
                }
                if (handled) onSeekFinished()
                handled
            }
            .semantics {
                stateDescription = "${(fraction * 100).toInt()}%"
            }
            .pointerInput(designSystem) {
                val insetPx = thumbRadius.toPx()
                val seekToX: (Float) -> Unit = { x ->
                    val total = latestDuration
                    if (total > 0f && size.width > 2 * insetPx) {
                        val targetFraction = ((x - insetPx) / (size.width - 2 * insetPx)).coerceIn(0f, 1f)
                        latestOnSeek(targetFraction * total)
                    }
                }
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent(PointerEventPass.Initial)
                            .changes
                            .firstOrNull { it.pressed && !it.previousPressed } ?: continue
                        down.consume()
                        seekToX(down.position.x)
                        var finished = false
                        while (!finished) {
                            val change = awaitPointerEvent(PointerEventPass.Initial)
                                .changes
                                .firstOrNull { it.id == down.id } ?: continue
                            if (!change.pressed && change.previousPressed) {
                                finished = true
                            } else {
                                seekToX(change.position.x)
                            }
                            change.consume()
                        }
                        latestOnSeekFinished()
                    }
                }
            },
    ) {
        val density = LocalDensity.current
        val thumbRadiusPx = with(density) { thumbRadius.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        val trackStartPx = thumbRadiusPx
        val trackLengthPx = (widthPx - 2 * thumbRadiusPx).coerceAtLeast(0f)
        val thumbCenterPx = trackStartPx + fraction * trackLengthPx
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeightPx / 2f
            val cornerRadius = CornerRadius(trackHeightPx / 2f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(trackStartPx, trackTop),
                size = Size(trackLengthPx, trackHeightPx),
                cornerRadius = cornerRadius,
            )
            if (bufferedFraction != null && bufferedFraction > fraction) {
                drawRoundRect(
                    color = trackColor.copy(alpha = (trackColor.alpha + 0.15f).coerceAtMost(1f)),
                    topLeft = Offset(trackStartPx, trackTop),
                    size = Size(trackLengthPx * bufferedFraction, trackHeightPx),
                    cornerRadius = cornerRadius,
                )
            }
            if (fraction > 0f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(trackStartPx, trackTop),
                    size = Size(trackLengthPx * fraction, trackHeightPx),
                    cornerRadius = cornerRadius,
                )
            }
            val thumbCenter = Offset(thumbCenterPx, centerY)
            drawCircle(
                color = Color.Black.copy(alpha = 0.18f),
                radius = thumbRadiusPx,
                center = Offset(thumbCenterPx, centerY + 1.dp.toPx()),
            )
            val thumbFill = if (designSystem == DesignSystem.MIUIX) Color.White else accentColor
            drawCircle(color = thumbFill, radius = thumbRadiusPx, center = thumbCenter)
            val strokeWidth = when (designSystem) {
                DesignSystem.MATERIAL3 -> 2.dp
                DesignSystem.MIUIX -> 0.dp
                DesignSystem.COUI -> 3.dp
            }
            if (strokeWidth > 0.dp) {
                val strokeWidthPx = strokeWidth.toPx()
                drawCircle(
                    color = Color.White,
                    radius = thumbRadiusPx - strokeWidthPx / 2f,
                    center = thumbCenter,
                    style = Stroke(width = strokeWidthPx),
                )
            }
        }
    }
}
