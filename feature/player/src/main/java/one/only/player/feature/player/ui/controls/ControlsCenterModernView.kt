package one.only.player.feature.player.ui.controls

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.core.model.CenteredBufferingStyle
import one.only.player.core.model.PlayerControlsLayout
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.ui.panel.controlBlurRadiusGlass
import one.only.player.feature.player.ui.panel.controlBlurRadiusPill
import one.only.player.feature.player.ui.panel.controlBlurRadiusPrimary
import one.only.player.feature.player.ui.panel.controlBlurRadiusSecondary
import one.only.player.feature.player.ui.panel.playerFrostedControlSurface
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon

private enum class CenterPlayGlyphState {
    PLAY,
    PAUSE,
    BUFFERING,
}

private data class CenteredStyleMetrics(
    val playButtonSize: Dp,
    val playIconSize: Dp,
    val skipButtonSize: Dp,
    val skipIconSize: Dp,
    val buttonGap: Dp,
    val outerRingSize: Dp,
    val outerRingStrokeWidth: Dp,
    val playContainerColor: Color,
    val playFallbackContainerColor: Color,
    val playBorderColor: Color,
    val playBorderWidth: Dp,
    val playBlurRadius: Float,
    val skipContainerColor: Color,
    val skipFallbackContainerColor: Color,
    val skipDisabledContainerColor: Color,
    val skipBorderColor: Color,
    val shouldDrawPlayShadowHalo: Boolean,
    val shouldDrawSkipShadowHalo: Boolean,
)

// 居中播放控件组：严格按内容包裹，手势命中范围与可见区域一致。
@Composable
internal fun ControlsCenterModernView(
    modifier: Modifier = Modifier,
    layout: PlayerControlsLayout,
    bufferingStyle: CenteredBufferingStyle,
    isPortrait: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    shouldHideSingleVideoSkipControls: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
) {
    val metrics = remember(layout, isPortrait) { centeredStyleMetrics(layout, isPortrait) }
    val shouldShowSkipControls = !shouldHideSingleVideoSkipControls || hasPrevious || hasNext
    val containerModifier = if (layout == PlayerControlsLayout.CENTERED_FLOATING_PILL) {
        val horizontalPadding = if (shouldShowSkipControls) 10.dp else 6.dp
        modifier
            .playerFrostedControlSurface(
                shape = CircleShape,
                containerColor = Color(0xFF1B1C20).copy(alpha = 0.90f),
                fallbackContainerColor = Color(0xFF1B1C20).copy(alpha = 0.92f),
                borderColor = Color.White.copy(alpha = 0.12f),
                borderWidth = 1.dp,
                blurRadius = controlBlurRadiusPill(),
            )
            .padding(horizontal = horizontalPadding, vertical = 6.dp)
    } else {
        modifier
    }

    Row(
        modifier = containerModifier.testTag("controls_center_modern"),
        horizontalArrangement = Arrangement.spacedBy(metrics.buttonGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (shouldShowSkipControls) {
            CenterSkipButton(
                testTag = "btn_previous_center",
                icon = AppIcons.SkipPrevious,
                contentDescription = stringResource(R.string.player_controls_previous),
                shortcutKey = "P",
                enabled = hasPrevious,
                metrics = metrics,
                onClick = onPreviousClick,
            )
        }

        CenterPlayPauseButton(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            bufferingStyle = bufferingStyle,
            metrics = metrics,
            shouldUseFrostedBlur = layout != PlayerControlsLayout.CENTERED_FLOATING_PILL,
            onClick = onPlayPauseClick,
        )

        if (shouldShowSkipControls) {
            CenterSkipButton(
                testTag = "btn_next_center",
                icon = AppIcons.SkipNext,
                contentDescription = stringResource(R.string.player_controls_next),
                shortcutKey = "N",
                enabled = hasNext,
                metrics = metrics,
                onClick = onNextClick,
            )
        }
    }
}

@Composable
private fun CenterPlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    bufferingStyle: CenteredBufferingStyle,
    metrics: CenteredStyleMetrics,
    shouldUseFrostedBlur: Boolean,
    onClick: () -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val glyphState = when {
        isBuffering && bufferingStyle == CenteredBufferingStyle.REPLACE_ICON -> CenterPlayGlyphState.BUFFERING
        isPlaying -> CenterPlayGlyphState.PAUSE
        else -> CenterPlayGlyphState.PLAY
    }
    val interactionSource = remember { MutableInteractionSource() }
    val hintsState = LocalPlayerInputHintsState.current
    val playPauseLabel = stringResource(R.string.player_controls_play_pause)

    // 固定外框尺寸，缓冲外环显隐时切换按钮位置稳定。
    Box(
        modifier = Modifier.size(metrics.playButtonSize),
        contentAlignment = Alignment.Center,
    ) {
        if (isBuffering && bufferingStyle == CenteredBufferingStyle.OUTER_RING) {
            CircularProgressIndicator(
                modifier = Modifier
                    .requiredSize(metrics.outerRingSize)
                    .testTag("indicator_buffering_center_ring"),
                color = accentColor,
                trackColor = Color.White.copy(alpha = 0.2f),
                strokeWidth = metrics.outerRingStrokeWidth,
            )
        }

        val buttonSurfaceModifier = if (shouldUseFrostedBlur) {
            Modifier.playerFrostedControlSurface(
                shape = CircleShape,
                containerColor = metrics.playContainerColor,
                fallbackContainerColor = metrics.playFallbackContainerColor,
                borderColor = metrics.playBorderColor,
                borderWidth = metrics.playBorderWidth,
                blurRadius = metrics.playBlurRadius,
            )
        } else {
            Modifier
                .clip(CircleShape)
                .then(
                    if (metrics.playContainerColor != Color.Transparent) {
                        Modifier.background(metrics.playContainerColor)
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (metrics.playBorderWidth > 0.dp) {
                        Modifier.border(metrics.playBorderWidth, metrics.playBorderColor, CircleShape)
                    } else {
                        Modifier
                    },
                )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (metrics.shouldDrawPlayShadowHalo) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.36f),
                                        Color.Transparent,
                                    ),
                                ),
                                radius = size.minDimension * 0.62f,
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .then(buttonSurfaceModifier)
                .then(
                    if (hintsState != null) {
                        Modifier.focusRequester(hintsState.primaryPlayFocusRequester)
                    } else {
                        Modifier
                    },
                )
                .playerFocusableControl(
                    label = playPauseLabel,
                    shortcutKey = "Space",
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = Color.White),
                    role = Role.Button,
                    onClick = onClick,
                )
                .testTag("btn_play_pause_center"),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(
                targetState = glyphState,
                animationSpec = tween(durationMillis = 120),
                label = "center_play_pause_glyph",
            ) { state ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    when (state) {
                        CenterPlayGlyphState.BUFFERING -> CircularProgressIndicator(
                            modifier = Modifier
                                .size(metrics.playIconSize)
                                .testTag("indicator_buffering_center_replace"),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.24f),
                            strokeWidth = 3.dp,
                        )

                        CenterPlayGlyphState.PLAY -> MiuixIcon(
                            modifier = Modifier
                                .size(metrics.playIconSize)
                                .offset(x = PLAY_ICON_OPTICAL_OFFSET_X),
                            imageVector = AppIcons.Play,
                            contentDescription = stringResource(R.string.player_controls_play_pause),
                            tint = Color.White,
                        )

                        CenterPlayGlyphState.PAUSE -> MiuixIcon(
                            modifier = Modifier.size(metrics.playIconSize),
                            imageVector = AppIcons.Pause,
                            contentDescription = stringResource(R.string.player_controls_play_pause),
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterSkipButton(
    testTag: String,
    icon: ImageVector,
    contentDescription: String,
    shortcutKey: String,
    enabled: Boolean,
    metrics: CenteredStyleMetrics,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hintsState = LocalPlayerInputHintsState.current
    val playPauseLabel = stringResource(R.string.player_controls_play_pause)
    val backgroundColor = if (enabled) metrics.skipContainerColor else metrics.skipDisabledContainerColor
    val fallbackBackgroundColor = if (enabled) metrics.skipFallbackContainerColor else metrics.skipDisabledContainerColor
    val borderColor = if (enabled) {
        metrics.skipBorderColor
    } else {
        metrics.skipBorderColor.copy(alpha = metrics.skipBorderColor.alpha * 0.45f)
    }
    val iconTint = if (enabled) Color.White else Color.White.copy(alpha = 0.38f)

    Box(
        modifier = Modifier
            .size(metrics.skipButtonSize)
            .then(
                if (metrics.shouldDrawSkipShadowHalo && enabled) {
                    Modifier.drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.32f),
                                    Color.Transparent,
                                ),
                            ),
                            radius = size.minDimension * 0.6f,
                        )
                    }
                } else {
                    Modifier
                },
            )
            .playerFrostedControlSurface(
                shape = CircleShape,
                containerColor = backgroundColor,
                fallbackContainerColor = fallbackBackgroundColor,
                borderColor = borderColor,
                borderWidth = if (metrics.skipBorderColor != Color.Transparent) 1.dp else 0.dp,
                blurRadius = controlBlurRadiusSecondary(),
            )
            .playerFocusableControl(
                label = contentDescription,
                shortcutKey = shortcutKey,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                role = Role.Button,
                onClick = onClick,
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            modifier = Modifier.size(metrics.skipIconSize),
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
        )
    }
}

private fun centeredStyleMetrics(
    layout: PlayerControlsLayout,
    isPortrait: Boolean,
): CenteredStyleMetrics = when (layout) {
    PlayerControlsLayout.CENTERED_MINIMAL -> CenteredStyleMetrics(
        playButtonSize = 68.dp,
        playIconSize = 44.dp,
        skipButtonSize = 48.dp,
        skipIconSize = if (isPortrait) 28.dp else 30.dp,
        buttonGap = if (isPortrait) 24.dp else 48.dp,
        outerRingSize = 72.dp,
        outerRingStrokeWidth = 3.dp,
        playContainerColor = Color.Transparent,
        playFallbackContainerColor = Color.Transparent,
        playBorderColor = Color.Transparent,
        playBorderWidth = 0.dp,
        playBlurRadius = controlBlurRadiusPrimary(),
        skipContainerColor = Color.Transparent,
        skipFallbackContainerColor = Color.Transparent,
        skipDisabledContainerColor = Color.Transparent,
        skipBorderColor = Color.Transparent,
        shouldDrawPlayShadowHalo = true,
        shouldDrawSkipShadowHalo = true,
    )

    PlayerControlsLayout.CLASSIC,
    -> CenteredStyleMetrics(
        playButtonSize = 64.dp,
        playIconSize = 34.dp,
        skipButtonSize = 46.dp,
        skipIconSize = if (isPortrait) 22.dp else 24.dp,
        buttonGap = if (isPortrait) 24.dp else 46.dp,
        outerRingSize = 72.dp,
        outerRingStrokeWidth = 3.dp,
        playContainerColor = Color(0xFF141822).copy(alpha = 0.42f),
        playFallbackContainerColor = Color(0xFF10141C).copy(alpha = 0.76f),
        playBorderColor = Color.White.copy(alpha = 0.24f),
        playBorderWidth = 1.dp,
        playBlurRadius = controlBlurRadiusPrimary(),
        skipContainerColor = Color(0xFF141822).copy(alpha = 0.34f),
        skipFallbackContainerColor = Color(0xFF10141C).copy(alpha = 0.64f),
        skipDisabledContainerColor = Color(0xFF141822).copy(alpha = 0.20f),
        skipBorderColor = Color.White.copy(alpha = 0.20f),
        shouldDrawPlayShadowHalo = false,
        shouldDrawSkipShadowHalo = false,
    )

    PlayerControlsLayout.CENTERED_FOCAL_RING -> CenteredStyleMetrics(
        playButtonSize = 66.dp,
        playIconSize = 34.dp,
        skipButtonSize = 48.dp,
        skipIconSize = if (isPortrait) 26.dp else 28.dp,
        buttonGap = if (isPortrait) 24.dp else 46.dp,
        outerRingSize = 74.dp,
        outerRingStrokeWidth = 3.dp,
        playContainerColor = Color(0xFF181A20).copy(alpha = 0.80f),
        playFallbackContainerColor = Color(0xFF181A20).copy(alpha = 0.88f),
        playBorderColor = Color.White.copy(alpha = 0.15f),
        playBorderWidth = 1.dp,
        playBlurRadius = controlBlurRadiusGlass(),
        skipContainerColor = Color.Transparent,
        skipFallbackContainerColor = Color.Transparent,
        skipDisabledContainerColor = Color.Transparent,
        skipBorderColor = Color.Transparent,
        shouldDrawPlayShadowHalo = false,
        shouldDrawSkipShadowHalo = true,
    )

    PlayerControlsLayout.CENTERED_FLOATING_PILL -> CenteredStyleMetrics(
        playButtonSize = 52.dp,
        playIconSize = 30.dp,
        skipButtonSize = 44.dp,
        skipIconSize = 22.dp,
        buttonGap = if (isPortrait) 10.dp else 14.dp,
        outerRingSize = 58.dp,
        outerRingStrokeWidth = 2.5.dp,
        playContainerColor = Color(0xFFB0BDE3).copy(alpha = 0.18f),
        playFallbackContainerColor = Color(0xFFB0BDE3).copy(alpha = 0.18f),
        playBorderColor = Color(0xFFB0BDE3).copy(alpha = 0.22f),
        playBorderWidth = 1.dp,
        playBlurRadius = controlBlurRadiusPill(),
        skipContainerColor = Color.Transparent,
        skipFallbackContainerColor = Color.Transparent,
        skipDisabledContainerColor = Color.Transparent,
        skipBorderColor = Color.Transparent,
        shouldDrawPlayShadowHalo = false,
        shouldDrawSkipShadowHalo = false,
    )
}

// 播放三角视觉质心偏左，在圆形按钮内右移做光学居中。
private val PLAY_ICON_OPTICAL_OFFSET_X = 1.5.dp
