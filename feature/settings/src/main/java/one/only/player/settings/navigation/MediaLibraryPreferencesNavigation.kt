package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.medialibrary.FolderPreferencesScreen
import one.only.player.settings.screens.medialibrary.MediaLibraryPreferencesScreen
import one.only.player.settings.screens.medialibrary.ScanFolderPreferencesScreen

@Serializable
data object MediaLibraryPreferencesRoute : NavKey

@Serializable
data object FolderPreferencesRoute : NavKey

@Serializable
data object ScanFolderPreferencesRoute : NavKey

fun AppNavigator.navigateToMediaLibraryPreferencesScreen() {
    navigate(MediaLibraryPreferencesRoute, launchSingleTop = true)
}

fun AppNavigator.navigateToFolderPreferencesScreen() {
    navigate(FolderPreferencesRoute, launchSingleTop = true)
}

fun AppNavigator.navigateToScanFolderPreferencesScreen() {
    navigate(ScanFolderPreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.mediaLibraryPreferencesScreen(
    onNavigateUp: () -> Unit,
    onFolderSettingClick: () -> Unit,
    onScanFolderSettingClick: () -> Unit,
    onThumbnailSettingClick: () -> Unit,
) {
    screen(MediaLibraryPreferencesRoute::class) {
        MediaLibraryPreferencesScreen(
            onNavigateUp = onNavigateUp,
            onFolderSettingClick = onFolderSettingClick,
            onScanFolderSettingClick = onScanFolderSettingClick,
            onThumbnailSettingClick = onThumbnailSettingClick,
        )
    }
}

fun AppNavRegistry.folderPreferencesScreen(onNavigateUp: () -> Unit) {
    screen(FolderPreferencesRoute::class) {
        FolderPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}

fun AppNavRegistry.scanFolderPreferencesScreen(onNavigateUp: () -> Unit) {
    screen(ScanFolderPreferencesRoute::class) {
        ScanFolderPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
