package one.only.player.feature.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal enum class SeekClockStyle {
    /** 仅分针与秒针。 */
    Plain,

    /** 秒针身后带渐隐扫描扇形，用于较大尺寸时表达方向。 */
    Trail,
}

/**
 * 以真实播放进度驱动的时钟：分针一圈为 1 小时，秒针一圈为 1 分钟，与片长无关。
 * [direction] 大于 0 表示快进，小于 0 表示快退，仅用于拖尾朝向。
 */
@Composable
internal fun SeekClock(
    positionMs: Double,
    direction: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    style: SeekClockStyle = SeekClockStyle.Plain,
    isCompact: Boolean = false,
    trailStrength: Float = 1f,
    faceColor: Color = Color.White,
    secondHandColor: Color = DefaultSecondHandColor,
) {
    Canvas(modifier = modifier.size(size)) {
        drawSeekClock(
            positionMs = positionMs,
            direction = direction,
            style = style,
            isCompact = isCompact,
            trailStrength = trailStrength,
            faceColor = faceColor,
            secondHandColor = secondHandColor,
        )
    }
}

private fun DrawScope.drawSeekClock(
    positionMs: Double,
    direction: Int,
    style: SeekClockStyle,
    isCompact: Boolean,
    trailStrength: Float,
    faceColor: Color,
    secondHandColor: Color,
) {
    // 所有尺寸基于 100 单位的设计坐标系缩放，紧凑模式使用更粗的线条
    val unit = size.minDimension / CLOCK_DESIGN_SIZE
    val strokeScale = if (isCompact) 1f else 0.55f
    val center = Offset(size.width / 2f, size.height / 2f)
    val minuteDegrees = ((positionMs % MS_PER_HOUR) / MS_PER_HOUR * 360.0).toFloat()
    val secondDegrees = ((positionMs % MS_PER_MINUTE) / MS_PER_MINUTE * 360.0).toFloat()

    drawClockFace(center, unit, strokeScale, isCompact, faceColor)
    if (style == SeekClockStyle.Trail && direction != 0 && trailStrength > 0f) {
        drawSecondTrail(center, unit, strokeScale, secondDegrees, direction, trailStrength, secondHandColor)
    }

    drawLine(
        color = faceColor,
        start = center,
        end = center.pointAt(CLOCK_RADIUS - MINUTE_HAND_INSET, minuteDegrees, unit),
        strokeWidth = 8f * strokeScale * unit,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = secondHandColor,
        start = center.pointAt(SECOND_HAND_TAIL, secondDegrees + 180f, unit),
        end = center.pointAt(CLOCK_RADIUS - SECOND_HAND_INSET, secondDegrees, unit),
        strokeWidth = 4.2f * strokeScale * unit,
        cap = StrokeCap.Round,
    )
    drawCircle(faceColor, radius = (5f * strokeScale + 1.5f) * unit, center = center)
    drawCircle(secondHandColor, radius = (2f * strokeScale + 0.6f) * unit, center = center)
}

private fun DrawScope.drawClockFace(
    center: Offset,
    unit: Float,
    strokeScale: Float,
    isCompact: Boolean,
    faceColor: Color,
) {
    drawCircle(
        color = faceColor.copy(alpha = if (isCompact) 1f else 0.85f),
        radius = CLOCK_RADIUS * unit,
        center = center,
        style = Stroke(width = 6f * strokeScale * unit),
    )
    if (isCompact) {
        // 紧凑尺寸只保留 12 点刻度，避免细节糊成一片
        drawLine(
            color = faceColor.copy(alpha = 0.9f),
            start = center.pointAt(CLOCK_RADIUS - 4f, 0f, unit),
            end = center.pointAt(CLOCK_RADIUS - 13f, 0f, unit),
            strokeWidth = 5f * unit,
            cap = StrokeCap.Round,
        )
        return
    }
    repeat(TICK_COUNT) { index ->
        val isMajor = index % 3 == 0
        drawLine(
            color = faceColor.copy(alpha = 0.85f),
            start = center.pointAt(CLOCK_RADIUS - 5f, index * TICK_STEP_DEGREES, unit),
            end = center.pointAt(CLOCK_RADIUS - if (isMajor) 12f else 9f, index * TICK_STEP_DEGREES, unit),
            strokeWidth = (if (isMajor) 2.4f else 1.4f) * unit,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSecondTrail(
    center: Offset,
    unit: Float,
    strokeScale: Float,
    secondDegrees: Float,
    direction: Int,
    trailStrength: Float,
    secondHandColor: Color,
) {
    val radius = (CLOCK_RADIUS - 5f * strokeScale - 2f) * unit
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    val directionSign = if (direction > 0) 1f else -1f
    repeat(TRAIL_SEGMENT_COUNT) { index ->
        val fade = (1f - index.toFloat() / TRAIL_SEGMENT_COUNT).pow(1.5f)
        // 拖尾位于秒针运动方向的反侧；Canvas 起点为 3 点方向，需要减去 90 度
        val segmentStart = secondDegrees - directionSign * index * TRAIL_SEGMENT_DEGREES
        val sweepStart = if (directionSign > 0) segmentStart - TRAIL_SEGMENT_DEGREES else segmentStart
        drawArc(
            color = secondHandColor.copy(alpha = TRAIL_MAX_ALPHA * fade * trailStrength),
            startAngle = sweepStart - 90f,
            sweepAngle = TRAIL_SEGMENT_DEGREES + TRAIL_SEGMENT_OVERLAP_DEGREES,
            useCenter = true,
            topLeft = topLeft,
            size = arcSize,
        )
    }
}

private fun Offset.pointAt(radius: Float, degrees: Float, unit: Float): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    return Offset(
        x = x + (radius * unit * sin(radians)).toFloat(),
        y = y - (radius * unit * cos(radians)).toFloat(),
    )
}

/** 按动画偏移量推导拖尾强度：刚起步时渐显，避免一开始就出现完整扇形。 */
internal fun resolveTrailStrength(offsetMs: Double): Float = (abs(offsetMs) / TRAIL_FULL_OFFSET_MS).toFloat().coerceIn(0f, 1f)

private val DefaultSecondHandColor = Color(0xFFFF7A59)
private const val CLOCK_DESIGN_SIZE = 100f
private const val CLOCK_RADIUS = 42f
private const val MINUTE_HAND_INSET = 13f
private const val SECOND_HAND_INSET = 4f
private const val SECOND_HAND_TAIL = 9f
private const val TICK_COUNT = 12
private const val TICK_STEP_DEGREES = 30f
private const val TRAIL_SEGMENT_COUNT = 14
private const val TRAIL_SEGMENT_DEGREES = 6f
private const val TRAIL_SEGMENT_OVERLAP_DEGREES = 0.6f
private const val TRAIL_MAX_ALPHA = 0.6f
private const val TRAIL_FULL_OFFSET_MS = 2_000.0
private const val MS_PER_MINUTE = 60_000.0
private const val MS_PER_HOUR = 3_600_000.0
