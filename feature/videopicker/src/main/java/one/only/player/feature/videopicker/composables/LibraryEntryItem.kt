package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.CardListItem
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.rememberAppColors

@Composable
fun LibraryEntryItem(
    title: @Composable () -> Unit,
    chips: List<String>,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: @Composable () -> Unit,
    overflowActions: List<MenuAction> = emptyList(),
) {
    var shouldShowOverflow by remember { mutableStateOf(false) }

    CardListItem(
        modifier = modifier.testTag(testTag),
        isSelected = false,
        containerColor = Color.Transparent,
        contentPadding = PaddingValues(MediaItemContentPadding),
        onClick = onClick,
        leadingContent = leadingContent,
        trailingContent = {
            if (overflowActions.isNotEmpty()) {
                Box {
                    AppIconButton(
                        onClick = { shouldShowOverflow = true },
                        isHeldDown = shouldShowOverflow,
                        modifier = Modifier.testTag("${testTag}_more"),
                    ) {
                        AppIcon(
                            imageVector = AppIcons.MoreVert,
                            contentDescription = stringResource(R.string.more_actions),
                        )
                    }
                    MenuActionsPopup(
                        expanded = shouldShowOverflow,
                        onDismissRequest = { shouldShowOverflow = false },
                        groups = listOf(overflowActions),
                    )
                }
            }
        },
        content = title,
        supportingContent = chips.takeIf { it.isNotEmpty() }?.let {
            {
                MediaMetaText(parts = chips)
            }
        },
    )
}

@Composable
fun LibraryIconThumb(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(VideoThumbnailWidth)
            .clip(RoundedCornerShape(8.dp))
            .background(rememberAppColors().surfaceContainerHigh)
            .aspectRatio(16f / 10f),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = rememberAppColors().onSurfaceContainerVariant,
            modifier = Modifier.size(28.dp),
        )
    }
}
