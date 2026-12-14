package one.only.player.navigation

import androidx.compose.runtime.Composable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.Setting
import one.only.player.settings.SettingsScreen
import one.only.player.settings.navigation.aboutPreferencesScreen
import one.only.player.settings.navigation.appearancePreferencesScreen
import one.only.player.settings.navigation.audioPreferencesScreen
import one.only.player.settings.navigation.decoderPreferencesScreen
import one.only.player.settings.navigation.folderPreferencesScreen
import one.only.player.settings.navigation.generalPreferencesScreen
import one.only.player.settings.navigation.gesturePreferencesScreen
import one.only.player.settings.navigation.librariesScreen
import one.only.player.settings.navigation.logsScreen
import one.only.player.settings.navigation.mediaLibraryPreferencesScreen
import one.only.player.settings.navigation.navigateToAboutPreferences
import one.only.player.settings.navigation.navigateToAppearancePreferences
import one.only.player.settings.navigation.navigateToAudioPreferences
import one.only.player.settings.navigation.navigateToDecoderPreferences
import one.only.player.settings.navigation.navigateToFolderPreferencesScreen
import one.only.player.settings.navigation.navigateToGeneralPreferences
import one.only.player.settings.navigation.navigateToGesturePreferences
import one.only.player.settings.navigation.navigateToLibraries
import one.only.player.settings.navigation.navigateToLogs
import one.only.player.settings.navigation.navigateToMediaLibraryPreferencesScreen
import one.only.player.settings.navigation.navigateToPlayerControlsCustomize
import one.only.player.settings.navigation.navigateToPlayerPreferences
import one.only.player.settings.navigation.navigateToScanFolderPreferencesScreen
import one.only.player.settings.navigation.navigateToSubtitlePreferences
import one.only.player.settings.navigation.navigateToThumbnailPreferencesScreen
import one.only.player.settings.navigation.playerControlsCustomizeScreen
import one.only.player.settings.navigation.playerPreferencesScreen
import one.only.player.settings.navigation.scanFolderPreferencesScreen
import one.only.player.settings.navigation.subtitlePreferencesScreen
import one.only.player.settings.navigation.thumbnailPreferencesScreen
import one.only.player.settings.screens.about.AppUpdateViewModel

@Composable
fun SettingsRootPage(
    navigator: AppNavigator,
) {
    SettingsScreen(
        onNavigateUp = null,
        onItemClick = { setting -> navigator.navigateToSetting(setting) },
    )
}

fun AppNavRegistry.settingsDetailNavGraph(
    navigator: AppNavigator,
    appUpdateViewModel: AppUpdateViewModel,
) {
    appearancePreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    mediaLibraryPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
        onFolderSettingClick = navigator::navigateToFolderPreferencesScreen,
        onScanFolderSettingClick = navigator::navigateToScanFolderPreferencesScreen,
        onThumbnailSettingClick = navigator::navigateToThumbnailPreferencesScreen,
    )
    thumbnailPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    folderPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    scanFolderPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    playerPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
        onCustomizeControlsClick = navigator::navigateToPlayerControlsCustomize,
    )
    playerControlsCustomizeScreen(
        onNavigateUp = navigator::navigateUp,
    )
    gesturePreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    decoderPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    audioPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    subtitlePreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    generalPreferencesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    aboutPreferencesScreen(
        viewModel = appUpdateViewModel,
        onLibrariesClick = navigator::navigateToLibraries,
        onLogsClick = navigator::navigateToLogs,
        onNavigateUp = navigator::navigateUp,
    )
    librariesScreen(
        onNavigateUp = navigator::navigateUp,
    )
    logsScreen(
        onNavigateUp = navigator::navigateUp,
    )
}

private fun AppNavigator.navigateToSetting(setting: Setting) {
    when (setting) {
        Setting.APPEARANCE -> navigateToAppearancePreferences()
        Setting.MEDIA_LIBRARY -> navigateToMediaLibraryPreferencesScreen()
        Setting.PLAYER -> navigateToPlayerPreferences()
        Setting.GESTURES -> navigateToGesturePreferences()
        Setting.DECODER -> navigateToDecoderPreferences()
        Setting.AUDIO -> navigateToAudioPreferences()
        Setting.SUBTITLE -> navigateToSubtitlePreferences()
        Setting.GENERAL -> navigateToGeneralPreferences()
        Setting.ABOUT -> navigateToAboutPreferences()
    }
}
