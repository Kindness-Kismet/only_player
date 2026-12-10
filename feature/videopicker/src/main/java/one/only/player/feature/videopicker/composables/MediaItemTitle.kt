package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.basicMarquee
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val TITLE_TEST_TAG = "media_item_title"
private const val MARQUEE_HOLD_MILLIS = 1800
private val MarqueeVelocity = 24.dp

@Composable
internal fun FolderName(
    text: String,
    shouldScroll: Boolean,
    color: Color = MiuixTheme.colorScheme.onSurface,
    textAlign: TextAlign = TextAlign.Start,
) {
    val modifier = Modifier.testTag(TITLE_TEST_TAG)
    Text(
        text = text,
        modifier = if (shouldScroll) {
            modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = MARQUEE_HOLD_MILLIS,
                initialDelayMillis = MARQUEE_HOLD_MILLIS,
                velocity = MarqueeVelocity,
            )
        } else {
            modifier
        },
        style = mediaNameStyle(),
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun VideoName(
    text: String,
    color: Color = MiuixTheme.colorScheme.onSurface,
    textAlign: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = Modifier.testTag(TITLE_TEST_TAG),
        style = mediaNameStyle(),
        color = color,
        textAlign = textAlign,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun mediaNameStyle() = MiuixTheme.textStyles.title4.let { style ->
    style.copy(fontSize = (style.fontSize.value - 2f).sp)
}
