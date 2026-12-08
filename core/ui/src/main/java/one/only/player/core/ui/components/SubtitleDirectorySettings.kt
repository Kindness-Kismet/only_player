package one.only.player.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleDirectoryStatus
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons

@Composable
fun SubtitleDirectorySettings(
    preferences: PlayerPreferences,
    status: SubtitleDirectoryStatus?,
    onPreferencesChange: (PlayerPreferences) -> Unit,
    onChooseDirectory: () -> Unit,
) {
    val directory = preferences.subtitleDirectory
    val hasDirectory = directory.uri != null
    PreferenceGroup {
        ClickablePreferenceItem(
            modifier = Modifier.testTag("btn_choose_subtitle_directory"),
            title = stringResource(R.string.subtitle_directory),
            description = when {
                !hasDirectory -> stringResource(R.string.subtitle_directory_not_set)
                status?.canRead == false -> stringResource(R.string.subtitle_directory_unavailable, directory.name)
                else -> directory.name
            },
            icon = AppIcons.Folder,
            onClick = onChooseDirectory,
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_subtitle_directory_open"),
            title = stringResource(R.string.subtitle_directory_open),
            icon = AppIcons.FileOpen,
            isEnabled = hasDirectory && status?.canRead != false,
            isChecked = directory.shouldOpenFromDirectory,
            onClick = { onPreferencesChange(preferences.copy(subtitleDirectory = directory.copy(shouldOpenFromDirectory = !directory.shouldOpenFromDirectory))) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_subtitle_directory_match"),
            title = stringResource(R.string.subtitle_directory_match),
            description = stringResource(R.string.subtitle_directory_match_description),
            icon = AppIcons.Search,
            isEnabled = hasDirectory && status?.canRead != false,
            isChecked = directory.shouldMatchFileNames,
            onClick = { onPreferencesChange(preferences.copy(subtitleDirectory = directory.copy(shouldMatchFileNames = !directory.shouldMatchFileNames))) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_subtitle_directory_save_online"),
            title = stringResource(R.string.subtitle_directory_save_online),
            icon = AppIcons.Save,
            isEnabled = hasDirectory && status?.canWrite != false,
            isChecked = directory.shouldSaveOnlineSubtitles,
            onClick = { onPreferencesChange(preferences.copy(subtitleDirectory = directory.copy(shouldSaveOnlineSubtitles = !directory.shouldSaveOnlineSubtitles))) },
        )
    }
}
