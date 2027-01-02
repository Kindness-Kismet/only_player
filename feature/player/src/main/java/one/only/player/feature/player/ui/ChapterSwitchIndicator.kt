package one.only.player.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.model.VideoChapter
import one.only.player.feature.player.ui.panel.playerTranslucentIndicatorSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

// 章节提示跟随面板主题，并限制宽度以减少画面遮挡。
@Composable
fun ChapterSwitchIndicator(
    chapter: VideoChapter,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    val chapterNumber = stringResource(R.string.chapter_number, chapter.index + 1)
    val maxWidth = min(CHAPTER_INDICATOR_MAX_WIDTH, (LocalConfiguration.current.screenWidthDp * CHAPTER_INDICATOR_MAX_WIDTH_FRACTION).dp)
    Row(
        modifier = modifier
            .widthIn(max = maxWidth)
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .padding(GestureIndicatorMetrics.TextPillPadding)
            .testTag("chapter_switch_feedback"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = AppIcons.PlaylistPlay,
            contentDescription = null,
            modifier = Modifier.size(GestureIndicatorMetrics.StaticIconSize),
            tint = tokens.contentColor,
        )
        Text(
            text = chapter.title ?: chapterNumber,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = GestureIndicatorMetrics.primaryTextStyle,
            color = tokens.contentColor,
        )
        Text(
            text = chapter.startTimeMs.milliseconds.formatted(),
            style = GestureIndicatorMetrics.secondaryTextStyle,
            color = tokens.secondaryContentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private val CHAPTER_INDICATOR_MAX_WIDTH = 240.dp
private const val CHAPTER_INDICATOR_MAX_WIDTH_FRACTION = 0.62f
