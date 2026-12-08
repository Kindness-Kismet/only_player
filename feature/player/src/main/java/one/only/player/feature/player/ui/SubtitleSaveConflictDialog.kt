package one.only.player.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.data.repository.SubtitleFileConflict
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.feature.player.SubtitlePanelViewModel
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

@Composable
internal fun SubtitleSaveConflictDialog(
    viewModel: SubtitlePanelViewModel,
    onChooseDirectory: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val id = state.conflictingSubtitle ?: return
    AppDialog(
        modifier = Modifier.testTag("dialog_subtitle_file_exists"),
        title = stringResource(R.string.subtitle_file_exists),
        onDismissRequest = viewModel::dismissConflict,
        content = {},
        confirmButton = {
            MiuixTextButton(
                modifier = Modifier.testTag("btn_subtitle_keep_both"),
                text = stringResource(R.string.subtitle_keep_both),
                enabled = !state.isBusy,
                onClick = { viewModel.saveToDirectory(id, SubtitleFileConflict.KEEP_BOTH, onChooseDirectory) },
            )
        },
        additionalButton = {
            MiuixTextButton(
                modifier = Modifier.testTag("btn_subtitle_replace"),
                text = stringResource(R.string.subtitle_replace),
                enabled = !state.isBusy,
                onClick = { viewModel.saveToDirectory(id, SubtitleFileConflict.REPLACE, onChooseDirectory) },
            )
        },
        dismissButton = {
            MiuixTextButton(modifier = Modifier.testTag("btn_cancel_subtitle_save"), text = stringResource(R.string.cancel), onClick = viewModel::dismissConflict)
        },
    )
}
