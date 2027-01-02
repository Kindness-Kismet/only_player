package one.only.player.feature.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.feature.player.state.TapGestureState
import one.only.player.feature.player.ui.panel.playerTranslucentIndicatorSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

private data class DoubleTapDisplaySnapshot(
    val seekMillis: Long,
    val anchorPositionMs: Long,
    val targetPositionMs: Long,
)

@Composable
fun DoubleTapIndicator(modifier: Modifier = Modifier, tapGestureState: TapGestureState) {
    val seekMillis = tapGestureState.seekMillis
    val isForwardVisible = seekMillis > 0L
    val isRewindVisible = seekMillis < 0L

    // 各侧缓存最后一次有效快照，退场淡出时保持原数值与指针位置，避免归零闪跳
    var lastForwardSnapshot by remember { mutableStateOf<DoubleTapDisplaySnapshot?>(null) }
    var lastRewindSnapshot by remember { mutableStateOf<DoubleTapDisplaySnapshot?>(null) }

    if (isForwardVisible) {
        lastForwardSnapshot = DoubleTapDisplaySnapshot(
            seekMillis = seekMillis,
            anchorPositionMs = tapGestureState.seekStartPositionMs,
            targetPositionMs = tapGestureState.seekTargetPositionMs,
        )
    }
    if (isRewindVisible) {
        lastRewindSnapshot = DoubleTapDisplaySnapshot(
            seekMillis = seekMillis,
            anchorPositionMs = tapGestureState.seekStartPositionMs,
            targetPositionMs = tapGestureState.seekTargetPositionMs,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val horizontalMargin = (maxWidth * DOUBLE_TAP_MARGIN_FRACTION)
            .coerceIn(DOUBLE_TAP_MIN_MARGIN, DOUBLE_TAP_MAX_MARGIN)

        AnimatedVisibility(
            visible = isRewindVisible,
            enter = doubleTapEnterTransition(),
            exit = doubleTapExitTransition(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = horizontalMargin),
        ) {
            lastRewindSnapshot?.let { snapshot ->
                DoubleTapSeekPill(snapshot = snapshot, isForward = false)
            }
        }

        AnimatedVisibility(
            visible = isForwardVisible,
            enter = doubleTapEnterTransition(),
            exit = doubleTapExitTransition(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = horizontalMargin),
        ) {
            lastForwardSnapshot?.let { snapshot ->
                DoubleTapSeekPill(snapshot = snapshot, isForward = true)
            }
        }
    }
}

private fun doubleTapEnterTransition() = fadeIn(
    animationSpec = tween(durationMillis = DOUBLE_TAP_ENTER_DURATION_MS, easing = LinearOutSlowInEasing),
) + scaleIn(
    initialScale = DOUBLE_TAP_ENTER_SCALE,
    animationSpec = tween(durationMillis = DOUBLE_TAP_ENTER_DURATION_MS, easing = LinearOutSlowInEasing),
)

private fun doubleTapExitTransition() = fadeOut(
    animationSpec = tween(durationMillis = DOUBLE_TAP_EXIT_DURATION_MS, easing = FastOutLinearInEasing),
) + scaleOut(
    targetScale = DOUBLE_TAP_EXIT_SCALE,
    animationSpec = tween(durationMillis = DOUBLE_TAP_EXIT_DURATION_MS, easing = FastOutLinearInEasing),
)

@Composable
private fun DoubleTapSeekPill(
    snapshot: DoubleTapDisplaySnapshot,
    isForward: Boolean,
    modifier: Modifier = Modifier,
) {
    val contentPadding = if (isForward) ForwardPillPadding else RewindPillPadding
    val seconds = snapshot.seekMillis.milliseconds.inWholeSeconds
    val absSeconds = abs(seconds)
    val labelText = "%+ds".format(seconds)
    val textStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = 17.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val template = if (absSeconds >= 100L) "+888s" else "+88s"
    val minLabelWidth = remember(textStyle, template, density) {
        with(density) {
            textMeasurer.measure(AnnotatedString(template), style = textStyle).size.width.toDp() + 2.dp
        }
    }

    val tokens = rememberPlayerPanelTokens()
    Row(
        modifier = modifier
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .padding(contentPadding)
            .testTag("double_tap_indicator"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isForward) {
            DoubleTapSeekClock(
                snapshot = snapshot,
                isForward = true,
                faceColor = tokens.contentColor,
                secondHandColor = tokens.seekSecondHandColor(),
            )
            Text(
                text = labelText,
                modifier = Modifier
                    .widthIn(min = minLabelWidth)
                    .testTag("double_tap_seek_text"),
                style = textStyle,
                color = tokens.contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            Text(
                text = labelText,
                modifier = Modifier
                    .widthIn(min = minLabelWidth)
                    .testTag("double_tap_seek_text"),
                style = textStyle,
                color = tokens.contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
            DoubleTapSeekClock(
                snapshot = snapshot,
                isForward = false,
                faceColor = tokens.contentColor,
                secondHandColor = tokens.seekSecondHandColor(),
            )
        }
    }
}

@Composable
private fun DoubleTapSeekClock(
    snapshot: DoubleTapDisplaySnapshot,
    isForward: Boolean,
    faceColor: Color,
    secondHandColor: Color,
) {
    // 以本轮连点起点作为锚点，重新进入时从 0 偏移弹性扫向目标秒数
    val anchorPositionMs = snapshot.anchorPositionMs
    val animatedOffsetMs = remember(anchorPositionMs, isForward) { Animatable(0f) }
    val targetOffsetMs = (snapshot.targetPositionMs - anchorPositionMs).toFloat()

    LaunchedEffect(anchorPositionMs, isForward, targetOffsetMs) {
        animatedOffsetMs.animateTo(
            targetValue = targetOffsetMs,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    SeekClock(
        positionMs = anchorPositionMs.toDouble() + animatedOffsetMs.value,
        direction = if (isForward) 1 else -1,
        size = DOUBLE_TAP_CLOCK_SIZE,
        style = SeekClockStyle.Trail,
        trailStrength = resolveTrailStrength(animatedOffsetMs.value.toDouble()),
        faceColor = faceColor,
        secondHandColor = secondHandColor,
        modifier = Modifier.testTag("double_tap_seek_clock"),
    )
}

private val DOUBLE_TAP_CLOCK_SIZE = 46.dp
private val DOUBLE_TAP_MIN_MARGIN = 20.dp
private val DOUBLE_TAP_MAX_MARGIN = 56.dp
private val ForwardPillPadding = PaddingValues(start = 10.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
private val RewindPillPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 10.dp, bottom = 8.dp)
private const val DOUBLE_TAP_MARGIN_FRACTION = 0.07f
private const val DOUBLE_TAP_ENTER_DURATION_MS = 200
private const val DOUBLE_TAP_EXIT_DURATION_MS = 320
private const val DOUBLE_TAP_ENTER_SCALE = 0.90f
private const val DOUBLE_TAP_EXIT_SCALE = 0.95f

@Preview
@Composable
private fun DoubleTapSeekPillPreview() {
    OnlyPlayerTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            DoubleTapSeekPill(
                snapshot = DoubleTapDisplaySnapshot(
                    seekMillis = 10_000L,
                    anchorPositionMs = 5_430_000L,
                    targetPositionMs = 5_440_000L,
                ),
                isForward = true,
            )
        }
    }
}
