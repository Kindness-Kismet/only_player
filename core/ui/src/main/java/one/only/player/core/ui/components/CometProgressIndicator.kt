package one.only.player.core.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val COMET_ROTATION_DURATION_MS = 1100
private const val COMET_PULSE_DURATION_MS = 1500
private const val COMET_MIN_SWEEP_DEGREES = 48f
private const val COMET_EXTRA_SWEEP_DEGREES = 210f
private const val COMET_HEAD_END_PHASE = 0.55f
private const val COMET_TAIL_START_PHASE = 0.18f
private val CometArcEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** 流体彗星环：首尾渐隐的顺时针变速弧线，供页面加载态与播放器缓冲态共用。 */
@Composable
fun CometProgressIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    color: Color = MiuixTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.14f),
    strokeWidth: Dp = 3.5.dp,
) {
    val transition = rememberInfiniteTransition(label = "comet_progress")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = COMET_ROTATION_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "comet_rotation",
    )
    val cyclePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = COMET_PULSE_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "comet_cycle_phase",
    )

    val headProgress = CometArcEasing.transform((cyclePhase / COMET_HEAD_END_PHASE).coerceIn(0f, 1f))
    val tailProgress = CometArcEasing.transform(
        ((cyclePhase - COMET_TAIL_START_PHASE) / (1f - COMET_TAIL_START_PHASE)).coerceIn(0f, 1f),
    )
    val startAngle = (rotation + tailProgress * 360f) % 360f
    val sweepAngle = COMET_MIN_SWEEP_DEGREES + (headProgress - tailProgress).coerceAtLeast(0f) * COMET_EXTRA_SWEEP_DEGREES

    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(
            width = (this.size.width - strokePx).coerceAtLeast(0f),
            height = (this.size.height - strokePx).coerceAtLeast(0f),
        )
        if (trackColor.alpha > 0f) {
            drawCircle(
                color = trackColor,
                radius = ((this.size.minDimension - strokePx) / 2f).coerceAtLeast(0f),
                style = Stroke(width = strokePx),
            )
        }

        // 在 0° 处归零并在弧尾渐隐，避免 Round 线帽在色带环绕边界处产生亮点伪影。
        val sweepFraction = (sweepAngle / 360f).coerceIn(0.05f, 0.90f)
        val cometBrush = Brush.sweepGradient(
            0f to color.copy(alpha = 0f),
            (sweepFraction * 0.28f) to color.copy(alpha = 0.24f),
            (sweepFraction * 0.75f) to color.copy(alpha = 0.82f),
            sweepFraction to color,
            (sweepFraction + 0.04f).coerceAtMost(0.97f) to color,
            (sweepFraction + 0.05f).coerceAtMost(0.99f) to color.copy(alpha = 0f),
            1f to color.copy(alpha = 0f),
        )
        rotate(degrees = startAngle) {
            drawArc(
                brush = cometBrush,
                startAngle = 0f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}
