package one.only.player.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import one.only.player.core.ui.R
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceItem
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.feature.player.extensions.externalSubtitleId
import one.only.player.feature.player.extensions.getName
import one.only.player.feature.player.extensions.subtitleKey
import one.only.player.feature.player.state.TracksState
import one.only.player.feature.player.ui.panel.optionShape
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

@OptIn(UnstableApi::class)
@Composable
internal fun SubtitleDetailsContent(
    target: MenuRoute.SubtitleDetails,
    tracksState: TracksState,
    externalSubtitleIds: Set<String>,
    onSaveSubtitleClick: (String) -> Unit,
    onSaveToLibrary: (String) -> Unit,
    isSaving: Boolean,
    onRemoveSubtitleClick: (String) -> Unit,
    onUnavailable: () -> Unit,
) {
    val entry = tracksState.tracks.withIndex().firstOrNull { (index, track) ->
        track.subtitleKey(externalSubtitleIds, index) == target.subtitleKey
    }
    val isAvailable = tracksState.mediaId == target.mediaId && entry != null
    LaunchedEffect(isAvailable) {
        if (!isAvailable) onUnavailable()
    }
    if (!isAvailable || entry == null) return

    val track = entry.value
    val subtitleId = track.externalSubtitleId(tracksState.addedSubtitleIds)
        ?.takeIf { it in tracksState.addedSubtitleIds }
    val tokens = rememberPlayerPanelTokens()
    Column(
        modifier = Modifier
            .testTag("panel_subtitle_details")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SelectionContainer {
            AppText(
                text = track.mediaTrackGroup.getName(C.TRACK_TYPE_TEXT, entry.index),
                modifier = Modifier
                    .testTag("text_subtitle_details_name")
                    .fillMaxWidth()
                    .clip(tokens.optionShape)
                    .background(tokens.itemColor)
                    .padding(16.dp),
                color = tokens.itemContentColor,
                role = AppTextRole.BODY1,
            )
        }
        if (subtitleId != null) {
            PreferenceGroup {
                PreferenceItem(
                    modifier = Modifier.testTag("btn_save_subtitle_library"),
                    title = stringResource(R.string.subtitle_save_to_library),
                    icon = AppIcons.Save,
                    isEnabled = !isSaving,
                    onClick = { onSaveToLibrary(subtitleId) },
                )
                PreferenceItem(
                    modifier = Modifier.testTag("btn_save_subtitle"),
                    title = stringResource(R.string.subtitle_save_as),
                    icon = AppIcons.Save,
                    isEnabled = true,
                    onClick = { onSaveSubtitleClick(subtitleId) },
                )
                PreferenceItem(
                    modifier = Modifier.testTag("btn_remove_subtitle"),
                    title = stringResource(R.string.remove_subtitle),
                    description = stringResource(R.string.subtitle_remove_description),
                    icon = AppIcons.Delete,
                    isEnabled = true,
                    onClick = { onRemoveSubtitleClick(subtitleId) },
                )
            }
        }
    }
}
