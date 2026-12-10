package one.only.player.feature.videopicker.composables

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 调试面板经此切换标题行数，调用方保证取值 1～3
internal val LocalMediaTitleLineCount = staticCompositionLocalOf { 2 }

private const val TITLE_TEST_TAG = "media_item_title"
private const val MARQUEE_HOLD_MILLIS = 1800
private const val TITLE_HOLD_MILLIS = 1800L
private const val MIN_SCROLL_MILLIS = 1000
private val MarqueeVelocity = 24.dp
private val VerticalScrollVelocity = 18.dp

// 语义只由外层提供完整标题，内层运动文字清除语义，避免朗读重复与动画期间节点抖动
@Composable
internal fun MediaItemTitle(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    val lineCount = LocalMediaTitleLineCount.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TITLE_TEST_TAG)
            .clipToBounds()
            .semantics { this.text = AnnotatedString(text) },
        contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.TopStart,
    ) {
        if (lineCount == 1) {
            MarqueeTitle(text = text, color = color, textAlign = textAlign)
        } else {
            VerticalScrollTitle(text = text, color = color, textAlign = textAlign, lineCount = lineCount)
        }
    }
}

@Composable
private fun MarqueeTitle(
    text: String,
    color: Color,
    textAlign: TextAlign,
) {
    Text(
        text = text,
        modifier = Modifier
            .basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = MARQUEE_HOLD_MILLIS,
                initialDelayMillis = MARQUEE_HOLD_MILLIS,
                velocity = MarqueeVelocity,
            )
            .clearAndSetSemantics { },
        style = MiuixTheme.textStyles.title4,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
    )
}

// 完整文本按真实列宽换行，视窗取可见行底边，超出视窗时滚到末行再回到起点
@Composable
private fun VerticalScrollTitle(
    text: String,
    color: Color,
    textAlign: TextAlign,
    lineCount: Int,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val titleStyle = MiuixTheme.textStyles.title4.copy(textAlign = textAlign)
    val scrollVelocityPx = with(density) { VerticalScrollVelocity.toPx() }
    BoxWithConstraints {
        val widthPx = constraints.maxWidth
        val layoutResult = remember(text, titleStyle, widthPx, textMeasurer) {
            textMeasurer.measure(
                text = text,
                style = titleStyle,
                constraints = Constraints(maxWidth = widthPx),
            )
        }
        val viewportHeightPx = layoutResult.getLineBottom(minOf(lineCount, layoutResult.lineCount) - 1).roundToInt()
        val scrollDistancePx = layoutResult.getLineBottom(layoutResult.lineCount - 1).roundToInt() - viewportHeightPx
        val viewportHeight = with(density) { viewportHeightPx.toDp() }
        val scrollOffset = remember { Animatable(0f) }

        LaunchedEffect(layoutResult, lineCount, scrollVelocityPx) {
            scrollOffset.snapTo(0f)
            if (scrollDistancePx <= 0) return@LaunchedEffect
            val durationMillis = maxOf(
                MIN_SCROLL_MILLIS,
                (scrollDistancePx / scrollVelocityPx * 1000f).roundToInt(),
            )
            while (true) {
                delay(TITLE_HOLD_MILLIS)
                scrollOffset.animateTo(
                    targetValue = -scrollDistancePx.toFloat(),
                    animationSpec = tween(durationMillis = durationMillis, easing = LinearEasing),
                )
                delay(TITLE_HOLD_MILLIS)
                scrollOffset.snapTo(0f)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeight),
        ) {
            Text(
                text = text,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .graphicsLayer { translationY = scrollOffset.value.roundToInt().toFloat() }
                    .clearAndSetSemantics { },
                style = titleStyle,
                color = color,
                textAlign = textAlign,
            )
        }
    }
}
