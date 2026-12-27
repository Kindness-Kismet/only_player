package one.only.player.feature.player.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.feature.player.ui.panel.playerFrostedPanelSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

/** 跟随播放器面板深浅色主题的三点呼吸缓冲胶囊，不因其他手势冲突而被隐藏。 */
@Composable
internal fun BufferingDotsIndicator(
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    Box(
        modifier = modifier
            .playerFrostedPanelSurface(tokens = tokens, shape = CircleShape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("indicator_buffering_standalone"),
        contentAlignment = Alignment.Center,
    ) {
        BufferingDotsGlyph(color = tokens.contentColor)
    }
}

/** 复用的单色三点呼吸动画，供独立缓冲胶囊与中央播放键替换态共用。 */
@Composable
internal fun BufferingDotsGlyph(
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = DEFAULT_DOT_SIZE,
    dotSpacing: Dp = DEFAULT_DOT_SPACING,
) {
    val transition = rememberInfiniteTransition(label = "buffering_dots")
    val scales = List(DOT_COUNT) { index ->
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = CYCLE_DURATION_MS
                    val startMs = index * DOT_STAGGER_MS
                    val peakMs = startMs + HALF_PULSE_MS
                    val endMs = startMs + FULL_PULSE_MS
                    0f at 0
                    0f at startMs using FastOutSlowInEasing
                    1f at peakMs using FastOutSlowInEasing
                    0f at endMs using FastOutSlowInEasing
                    0f at CYCLE_DURATION_MS
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "buffering_dot_$index",
        )
        progress
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(dotSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        scales.forEach { progress ->
            val scale = MIN_DOT_SCALE + (1f - MIN_DOT_SCALE) * progress
            val alpha = MIN_DOT_ALPHA + (1f - MIN_DOT_ALPHA) * progress
            Canvas(modifier = Modifier.size(dotSize)) {
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = (size.minDimension / 2f) * scale,
                )
            }
        }
    }
}

private val DEFAULT_DOT_SIZE = 6.dp
private val DEFAULT_DOT_SPACING = 7.dp
private const val DOT_COUNT = 3
private const val DOT_STAGGER_MS = 160
private const val HALF_PULSE_MS = 280
private const val FULL_PULSE_MS = 560
private const val CYCLE_DURATION_MS = 1150
private const val MIN_DOT_SCALE = 0.62f
private const val MIN_DOT_ALPHA = 0.35f
