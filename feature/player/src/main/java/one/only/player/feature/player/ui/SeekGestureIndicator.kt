package one.only.player.feature.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.feature.player.extensions.formatted

@Composable
internal fun SeekGestureIndicator(
    seekAmountMs: Long,
    targetPositionMs: Long,
    modifier: Modifier = Modifier,
) {
    val direction = when {
        seekAmountMs > 0L -> 1
        seekAmountMs < 0L -> -1
        else -> 0
    }
    val deltaText = formatSignedSeekDelta(seekAmountMs)
    val targetText = targetPositionMs.coerceAtLeast(0L).milliseconds.formatted()

    Row(
        modifier = modifier
            .background(
                color = GestureIndicatorBackground,
                shape = GestureIndicatorShape,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("seek_gesture_indicator"),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeekDirectionGlyph(
            direction = direction,
            color = Color.White.copy(alpha = 0.88f),
        )
        Text(
            text = targetText,
            modifier = Modifier.testTag("seek_gesture_target_time"),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 17.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = deltaText,
            modifier = Modifier
                .testTag("seek_gesture_delta_time")
                .padding(start = 2.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SeekDirectionGlyph(
    direction: Int,
    color: Color,
) {
    if (direction == 0) {
        Canvas(modifier = Modifier.size(13.dp)) {
            drawCircle(
                color = color,
                radius = 2.dp.toPx(),
                center = Offset(size.width / 2f, size.height / 2f),
            )
        }
        return
    }

    Canvas(
        modifier = Modifier
            .size(13.dp)
            .graphicsLayer { scaleX = if (direction < 0) -1f else 1f },
    ) {
        val stroke = Stroke(
            width = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val topY = size.height * 0.25f
        val midY = size.height * 0.5f
        val bottomY = size.height * 0.75f
        val chevrons = Path().apply {
            moveTo(size.width * 0.20f, topY)
            lineTo(size.width * 0.48f, midY)
            lineTo(size.width * 0.20f, bottomY)
            moveTo(size.width * 0.54f, topY)
            lineTo(size.width * 0.82f, midY)
            lineTo(size.width * 0.54f, bottomY)
        }
        drawPath(path = chevrons, color = color, style = stroke)
    }
}

private fun formatSignedSeekDelta(seekAmountMs: Long): String {
    val formatted = abs(seekAmountMs).milliseconds.formatted()
    return when {
        seekAmountMs > 0L -> "+$formatted"
        seekAmountMs < 0L -> "-$formatted"
        else -> formatted
    }
}
