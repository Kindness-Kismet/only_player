package one.only.player.feature.player.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import one.only.player.feature.player.ui.panel.PlayerPanelTokens
import one.only.player.feature.player.ui.panel.playerFrostedPanelSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

/** 顶部同位置指示条共用的字号、间距与图标尺寸，保证切换时视觉高度与字重一致。 */
internal object GestureIndicatorMetrics {
    val AnimatedIconSize = 24.dp
    val StaticIconSize = 16.dp
    val IconPillPadding = PaddingValues(start = 8.dp, top = 5.dp, end = 14.dp, bottom = 5.dp)
    val TextPillPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)

    val primaryTextStyle = TextStyle(
        fontSize = 15.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val secondaryTextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
}

/** 播放器各类悬浮控件共用的进退场动效：纯粹淡入淡出，抢占切换时旧项快速退场避免重影。 */
internal object GestureIndicatorMotion {
    const val TOP_ENTER_DURATION_MS = 180
    const val TOP_EXIT_DURATION_MS = 220
    private const val PREEMPTED_EXIT_DURATION_MS = 70
    private const val PREEMPTED_ENTER_DURATION_MS = 150
    private const val PREEMPTED_ENTER_DELAY_MS = 45
    val enterEasing = LinearOutSlowInEasing
    val exitEasing = FastOutLinearInEasing

    val topEnter: EnterTransition = fadeIn(
        animationSpec = tween(durationMillis = TOP_ENTER_DURATION_MS, easing = enterEasing),
    )

    val topExit: ExitTransition = fadeOut(
        animationSpec = tween(durationMillis = TOP_EXIT_DURATION_MS, easing = exitEasing),
    )

    val topPreemptedEnter: EnterTransition = fadeIn(
        animationSpec = tween(
            durationMillis = PREEMPTED_ENTER_DURATION_MS,
            delayMillis = PREEMPTED_ENTER_DELAY_MS,
            easing = enterEasing,
        ),
    )

    val topPreemptedExit: ExitTransition = fadeOut(
        animationSpec = tween(durationMillis = PREEMPTED_EXIT_DURATION_MS, easing = exitEasing),
    )
}

/** 指示条内的时钟秒针颜色，按深浅色主题保证足够对比度。 */
internal fun PlayerPanelTokens.seekSecondHandColor(): Color = if (isDarkTheme) {
    Color(0xFFFF7A59)
} else {
    Color(0xFFE5532E)
}

@Composable
internal fun LongPressSpeedOverlay(
    speed: Float,
    speedText: String,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    Row(
        modifier = modifier
            .playerFrostedPanelSurface(tokens = tokens, shape = CircleShape)
            .padding(GestureIndicatorMetrics.IconPillPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LongPressSpeedIndicator(
            speed = speed,
            tint = tokens.contentColor,
        )
        Text(
            text = speedText,
            modifier = Modifier.testTag("long_press_speed_text"),
            style = GestureIndicatorMetrics.primaryTextStyle,
            color = tokens.contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 三枚人字箭头依次从左滑入、向右淡出，流动速度与播放倍率成正比。 */
@Composable
private fun LongPressSpeedIndicator(
    speed: Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val currentSpeed by rememberUpdatedState(speed)
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val frameNanos = withFrameNanos { it }
            val elapsedSeconds = (frameNanos - lastFrameNanos) / NANOS_PER_SECOND
            lastFrameNanos = frameNanos
            phase = (phase + elapsedSeconds * currentSpeed * CHEVRON_SLOTS_PER_SECOND) % CHEVRON_COUNT
        }
    }

    Canvas(
        modifier = modifier
            .size(GestureIndicatorMetrics.AnimatedIconSize)
            .testTag("long_press_speed_indicator"),
    ) {
        val unit = size.minDimension / 100f
        val strokeStyle = Stroke(width = 11f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        repeat(CHEVRON_COUNT) { index ->
            val progress = ((index + phase) % CHEVRON_COUNT) / CHEVRON_COUNT
            val centerX = size.width / 2f + (-50f + progress * 100f) * unit
            val centerY = size.height / 2f
            val chevron = Path().apply {
                moveTo(centerX - 9f * unit, centerY - 22f * unit)
                lineTo(centerX + 11f * unit, centerY)
                lineTo(centerX - 9f * unit, centerY + 22f * unit)
            }
            drawPath(
                path = chevron,
                color = tint.copy(alpha = sin(PI * progress).toFloat()),
                style = strokeStyle,
            )
        }
    }
}

private const val CHEVRON_COUNT = 3
private const val CHEVRON_SLOTS_PER_SECOND = 0.75f
private const val NANOS_PER_SECOND = 1_000_000_000f

@Composable
fun PlayerControlsView(
    modifier: Modifier = Modifier,
    topView: @Composable () -> Unit,
    middleView: @Composable BoxScope.() -> Unit,
    bottomView: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column {
            topView()
            Spacer(modifier = Modifier.weight(1f))
            bottomView()
        }

        middleView()
    }
}
