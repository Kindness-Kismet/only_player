package one.only.player.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import one.only.player.LocalMcpService
import one.only.player.settings.Setting
import one.only.player.settings.navigation.aboutPreferencesScreen
import one.only.player.settings.navigation.appearancePreferencesScreen
import one.only.player.settings.navigation.audioPreferencesScreen
import one.only.player.settings.navigation.decoderPreferencesScreen
import one.only.player.settings.navigation.folderPreferencesScreen
import one.only.player.settings.navigation.generalPreferencesScreen
import one.only.player.settings.navigation.gesturePreferencesScreen
import one.only.player.settings.navigation.librariesScreen
import one.only.player.settings.navigation.logsScreen
import one.only.player.settings.navigation.mcpPreferencesScreen
import one.only.player.settings.navigation.mediaLibraryPreferencesScreen
import one.only.player.settings.navigation.navigateToAboutPreferences
import one.only.player.settings.navigation.navigateToAppearancePreferences
import one.only.player.settings.navigation.navigateToAudioPreferences
import one.only.player.settings.navigation.navigateToCustomizeNavigation
import one.only.player.settings.navigation.navigateToDecoderPreferences
import one.only.player.settings.navigation.navigateToFolderPreferencesScreen
import one.only.player.settings.navigation.navigateToGeneralPreferences
import one.only.player.settings.navigation.navigateToGesturePreferences
import one.only.player.settings.navigation.navigateToLibraries
import one.only.player.settings.navigation.navigateToLogs
import one.only.player.settings.navigation.navigateToMcpPreferences
import one.only.player.settings.navigation.navigateToMediaLibraryPreferencesScreen
import one.only.player.settings.navigation.navigateToPlayerControlsCustomize
import one.only.player.settings.navigation.navigateToPlayerPreferences
import one.only.player.settings.navigation.navigateToScanFolderPreferencesScreen
import one.only.player.settings.navigation.navigateToSubtitlePreferences
import one.only.player.settings.navigation.navigateToThumbnailPreferencesScreen
import one.only.player.settings.navigation.playerControlsCustomizeScreen
import one.only.player.settings.navigation.playerPreferencesScreen
import one.only.player.settings.navigation.scanFolderPreferencesScreen
import one.only.player.settings.navigation.settingsScreen
import one.only.player.settings.navigation.subtitlePreferencesScreen
import one.only.player.settings.navigation.thumbnailPreferencesScreen
import one.only.player.settings.screens.about.AppUpdateViewModel

fun NavGraphBuilder.settingsDetailNavGraph(
    navController: NavHostController,
    appUpdateViewModel: AppUpdateViewModel,
) {
    settingsScreen(
        onNavigateUp = navController::navigateUp,
        onItemClick = navController::navigateToSetting,
    )
    appearancePreferencesScreen(
        onNavigateUp = navController::navigateUp,
        onCustomizeNavigation = navController::navigateToCustomizeNavigation,
    )
    mediaLibraryPreferencesScreen(
        onNavigateUp = navController::navigateUp,
        onFolderSettingClick = navController::navigateToFolderPreferencesScreen,
        onScanFolderSettingClick = navController::navigateToScanFolderPreferencesScreen,
        onThumbnailSettingClick = navController::navigateToThumbnailPreferencesScreen,
    )
    thumbnailPreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    folderPreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    scanFolderPreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    playerPreferencesScreen(
        onNavigateUp = navController::navigateUp,
        onCustomizeControlsClick = navController::navigateToPlayerControlsCustomize,
    )
    playerControlsCustomizeScreen(
        onNavigateUp = navController::navigateUp,
    )
    gesturePreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    decoderPreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    audioPreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    subtitlePreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    mcpPreferencesScreen(
        onNavigateUp = navController::navigateUp,
        onToggleLocalServer = LocalMcpService.Companion::setEnabled,
    )
    generalPreferencesScreen(
        onNavigateUp = navController::navigateUp,
    )
    aboutPreferencesScreen(
        viewModel = appUpdateViewModel,
        onLibrariesClick = navController::navigateToLibraries,
        onLogsClick = navController::navigateToLogs,
        onNavigateUp = navController::navigateUp,
    )
    librariesScreen(
        onNavigateUp = navController::navigateUp,
    )
    logsScreen(
        onNavigateUp = navController::navigateUp,
    )
}

private fun NavHostController.navigateToSetting(setting: Setting) {
    when (setting) {
        Setting.APPEARANCE -> navigateToAppearancePreferences()
        Setting.MEDIA_LIBRARY -> navigateToMediaLibraryPreferencesScreen()
        Setting.PLAYER -> navigateToPlayerPreferences()
        Setting.GESTURES -> navigateToGesturePreferences()
        Setting.DECODER -> navigateToDecoderPreferences()
        Setting.AUDIO -> navigateToAudioPreferences()
        Setting.SUBTITLE -> navigateToSubtitlePreferences()
        Setting.MCP -> navigateToMcpPreferences()
        Setting.GENERAL -> navigateToGeneralPreferences()
        Setting.ABOUT -> navigateToAboutPreferences()
    }
}
