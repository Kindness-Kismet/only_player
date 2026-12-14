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
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.fontSize
import one.only.player.core.ui.designsystem.components.rememberAppColors

private const val TITLE_TEST_TAG = "media_item_title"
private const val MARQUEE_HOLD_MILLIS = 1800
private val MarqueeVelocity = 24.dp

@Composable
internal fun FolderName(
    text: String,
    shouldScroll: Boolean,
    color: Color = rememberAppColors().onSurface,
    textAlign: TextAlign = TextAlign.Start,
) {
    val modifier = Modifier.testTag(TITLE_TEST_TAG)
    AppText(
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
        role = AppTextRole.TITLE4,
        fontSize = mediaNameFontSize(),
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
    color: Color = rememberAppColors().onSurface,
    textAlign: TextAlign = TextAlign.Start,
) {
    AppText(
        text = text,
        modifier = Modifier.testTag(TITLE_TEST_TAG),
        role = AppTextRole.TITLE4,
        fontSize = mediaNameFontSize(),
        color = color,
        textAlign = textAlign,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun mediaNameFontSize() = (one.only.player.core.ui.designsystem.LocalAppComponents.current.text.fontSize(AppTextRole.TITLE4).value - 2f).sp
