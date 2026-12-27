package one.only.player.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.ui.panel.playerFrostedPanelSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

private const val ONE_HOUR_MS = 3_600_000L
private const val TEN_HOURS_MS = 36_000_000L

@Composable
internal fun SeekGestureIndicator(
    seekAmountMs: Long,
    targetPositionMs: Long,
    modifier: Modifier = Modifier,
    durationMs: Long = 0L,
) {
    val direction = when {
        seekAmountMs > 0L -> 1
        seekAmountMs < 0L -> -1
        else -> 0
    }
    val safeTargetMs = targetPositionMs.coerceAtLeast(0L)
    val absDeltaMs = abs(seekAmountMs)
    val targetText = safeTargetMs.milliseconds.formatted()
    val deltaAbsText = absDeltaMs.milliseconds.formatted()
    val signText = when {
        seekAmountMs > 0L -> "+"
        seekAmountMs < 0L -> "-"
        else -> ""
    }
    val fullDeltaText = "$signText$deltaAbsText"

    // 按视频总时长（及当前可能超出的目标/偏移）决定占位宽度，避免拖动时因位数或符号跳宽
    val slotTemplate = resolveSeekTimeSlotTemplate(
        referenceMs = maxOf(durationMs.coerceAtLeast(0L), safeTargetMs, absDeltaMs),
    )

    val targetStyle = GestureIndicatorMetrics.primaryTextStyle
    val deltaStyle = GestureIndicatorMetrics.secondaryTextStyle

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val targetSlotWidth = remember(slotTemplate, targetStyle, density) {
        with(density) {
            textMeasurer.measure(AnnotatedString(slotTemplate), style = targetStyle).size.width.toDp() + 2.dp
        }
    }
    val deltaSlotWidth = remember(slotTemplate, deltaStyle, density) {
        with(density) {
            val plusWidth = textMeasurer.measure(AnnotatedString("+$slotTemplate"), style = deltaStyle).size.width
            val minusWidth = textMeasurer.measure(AnnotatedString("-$slotTemplate"), style = deltaStyle).size.width
            maxOf(plusWidth, minusWidth).toDp() + 2.dp
        }
    }

    val tokens = rememberPlayerPanelTokens()
    Row(
        modifier = modifier
            .playerFrostedPanelSurface(tokens = tokens, shape = CircleShape)
            .padding(GestureIndicatorMetrics.IconPillPadding)
            .testTag("seek_gesture_indicator"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeekClock(
            positionMs = safeTargetMs.toDouble(),
            direction = direction,
            size = GestureIndicatorMetrics.AnimatedIconSize,
            isCompact = true,
            faceColor = tokens.contentColor,
            secondHandColor = tokens.seekSecondHandColor(),
            modifier = Modifier.testTag("seek_gesture_clock"),
        )
        Text(
            text = targetText,
            modifier = Modifier
                .widthIn(min = targetSlotWidth)
                .testTag("seek_gesture_target_time"),
            style = targetStyle,
            color = tokens.contentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = fullDeltaText,
            modifier = Modifier
                .padding(start = 2.dp)
                .widthIn(min = deltaSlotWidth)
                .testTag("seek_gesture_delta_time"),
            style = deltaStyle,
            color = tokens.secondaryContentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 视时长选取 00:00 / 0:00:00 / 00:00:00 占位模板；超 100 小时时依靠 widthIn 自动放宽不截断。 */
private fun resolveSeekTimeSlotTemplate(referenceMs: Long): String = when {
    referenceMs >= TEN_HOURS_MS -> "88:88:88"
    referenceMs >= ONE_HOUR_MS -> "8:88:88"
    else -> "88:88"
}
