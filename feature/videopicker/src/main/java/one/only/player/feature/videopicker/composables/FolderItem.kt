package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import one.only.player.core.common.Utils
import one.only.player.core.media.extensions.storageRootLabelOf
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Folder
import one.only.player.core.model.MediaLayoutMode
import one.only.player.core.ui.R
import one.only.player.core.ui.components.CardListItem
import one.only.player.core.ui.theme.OnlyPlayerTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun FolderItem(
    folder: Folder,
    isRecentlyPlayedFolder: Boolean,
    preferences: ApplicationPreferences,
    layoutMode: MediaLayoutMode = preferences.folderLayoutMode,
    isSingleColumn: Boolean = false,
    shouldScrollName: Boolean = false,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    when {
        layoutMode == MediaLayoutMode.LIST -> FolderListItem(
            folder = folder,
            isRecentlyPlayedFolder = isRecentlyPlayedFolder,
            preferences = preferences,
            shouldScrollName = shouldScrollName,
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            onClick = onClick,
            onLongClick = onLongClick,
            focusRequester = focusRequester,
        )
        isSingleColumn -> FolderSingleColumnCardItem(
            folder = folder,
            isRecentlyPlayedFolder = isRecentlyPlayedFolder,
            preferences = preferences,
            shouldScrollName = shouldScrollName,
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            onClick = onClick,
            onLongClick = onLongClick,
            focusRequester = focusRequester,
        )
        else -> FolderGridItem(
            folder = folder,
            isRecentlyPlayedFolder = isRecentlyPlayedFolder,
            preferences = preferences,
            shouldScrollName = shouldScrollName,
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            onClick = onClick,
            onLongClick = onLongClick,
            focusRequester = focusRequester,
        )
    }
}

@Composable
private fun FolderListItem(
    folder: Folder,
    isRecentlyPlayedFolder: Boolean,
    preferences: ApplicationPreferences,
    shouldScrollName: Boolean,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    CardListItem(
        modifier = modifier.testTag("item_folder_${folder.name}"),
        isSelected = false,
        isEnabled = isEnabled,
        containerColor = Color.Transparent,
        contentPadding = PaddingValues(MediaItemContentPadding),
        onClick = onClick,
        onLongClick = onLongClick,
        focusRequester = focusRequester,
        leadingContent = {
            FolderThumbnail()
        },
        trailingContent = {
            SelectionCheckIndicator(isSelected = isSelected)
        },
        content = {
            FolderName(
                text = folder.localizedName(),
                shouldScroll = shouldScrollName,
                color = folderTitleColor(isRecentlyPlayedFolder, preferences),
            )
        },
        supportingContent = {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (preferences.shouldShowPathField) {
                    Text(
                        text = folder.path.substringBeforeLast("/"),
                        maxLines = 1,
                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Normal),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                MediaMetaText(parts = folder.metaParts(preferences))
            }
        },
    )
}

@Composable
private fun FolderSingleColumnCardItem(
    folder: Folder,
    isRecentlyPlayedFolder: Boolean,
    preferences: ApplicationPreferences,
    shouldScrollName: Boolean,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    val borderStroke = if (isSelected) {
        BorderStroke(1.5.dp, MiuixTheme.colorScheme.primary)
    } else {
        BorderStroke(0.5.dp, MiuixTheme.colorScheme.outline.copy(alpha = 0.14f))
    }
    CardListItem(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = SingleColumnCardHorizontalPadding,
                vertical = SingleColumnCardVerticalPadding,
            )
            .testTag("item_folder_${folder.name}")
            .border(borderStroke, SingleColumnCardShape),
        isSelected = false,
        isEnabled = isEnabled,
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        onLongClick = onLongClick,
        focusRequester = focusRequester,
        leadingContent = {
            FolderThumbnail()
        },
        trailingContent = {
            SelectionCheckIndicator(isSelected = isSelected)
        },
        content = {
            FolderName(
                text = folder.localizedName(),
                shouldScroll = shouldScrollName,
                color = folderTitleColor(isRecentlyPlayedFolder, preferences),
            )
        },
        supportingContent = {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (preferences.shouldShowPathField) {
                    Text(
                        text = folder.path.substringBeforeLast("/"),
                        maxLines = 1,
                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Normal),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                MediaMetaText(parts = folder.metaParts(preferences))
            }
        },
    )
}

@Composable
private fun FolderGridItem(
    folder: Folder,
    isRecentlyPlayedFolder: Boolean,
    preferences: ApplicationPreferences,
    shouldScrollName: Boolean,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    CardListItem(
        modifier = modifier
            .fillMaxWidth()
            .testTag("item_folder_${folder.name}"),
        isSelected = false,
        isEnabled = isEnabled,
        containerColor = Color.Transparent,
        contentPadding = PaddingValues(MediaItemContentPadding),
        onClick = onClick,
        onLongClick = onLongClick,
        focusRequester = focusRequester,
        trailingContent = {
            SelectionCheckIndicator(isSelected = isSelected)
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FolderGridThumbnail()

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FolderName(
                        text = folder.localizedName(),
                        shouldScroll = shouldScrollName,
                        color = folderTitleColor(isRecentlyPlayedFolder, preferences),
                        textAlign = TextAlign.Center,
                    )
                    MediaMetaText(
                        parts = folder.metaParts(preferences),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    )
}

@Composable
private fun Folder.localizedName(): String {
    val storageRootLabels = rememberStorageRootLabels()
    return remember(path, name, storageRootLabels) { storageRootLabels.storageRootLabelOf(path) ?: name }
}

@Composable
private fun folderTitleColor(
    isRecentlyPlayedFolder: Boolean,
    preferences: ApplicationPreferences,
): Color = if (isRecentlyPlayedFolder && preferences.shouldMarkLastPlayedMedia) {
    MiuixTheme.colorScheme.primary
} else {
    MiuixTheme.colorScheme.onSurface
}

@Composable
private fun Folder.metaParts(preferences: ApplicationPreferences): List<String> = buildList {
    if (mediaList.isNotEmpty()) {
        add("${mediaList.size} " + stringResource(id = R.string.video.takeIf { mediaList.size == 1 } ?: R.string.videos))
    }
    if (folderList.isNotEmpty()) {
        add("${folderList.size} " + stringResource(id = R.string.folder.takeIf { folderList.size == 1 } ?: R.string.folders))
    }
    if (preferences.shouldShowSizeField) {
        add(Utils.formatFileSize(mediaSize))
    }
}

@PreviewLightDark
@Composable
fun FolderItemRecentlyPlayedPreview() {
    OnlyPlayerTheme {
        FolderItem(
            folder = Folder.sample,
            preferences = ApplicationPreferences(),
            layoutMode = MediaLayoutMode.LIST,
            isRecentlyPlayedFolder = true,
        )
    }
}

@PreviewLightDark
@Composable
fun FolderItemPreview() {
    OnlyPlayerTheme {
        FolderItem(
            folder = Folder.sample.copy(folderList = listOf(Folder.sample)),
            preferences = ApplicationPreferences(),
            layoutMode = MediaLayoutMode.LIST,
            isRecentlyPlayedFolder = false,
        )
    }
}

@PreviewLightDark
@Composable
fun FolderGridViewPreview() {
    OnlyPlayerTheme {
        FolderItem(
            folder = Folder.sample.copy(folderList = listOf(Folder.sample)),
            preferences = ApplicationPreferences(),
            layoutMode = MediaLayoutMode.GRID,
            isRecentlyPlayedFolder = true,
        )
    }
}
