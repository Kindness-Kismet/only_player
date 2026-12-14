package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.about.AboutPreferencesScreen
import one.only.player.settings.screens.about.AppUpdateViewModel
import one.only.player.settings.screens.about.LibrariesScreen
import one.only.player.settings.screens.about.LogsScreen

@Serializable
data object AboutPreferencesRoute : NavKey

@Serializable
data object LibrariesRoute : NavKey

@Serializable
data object LogsRoute : NavKey

fun AppNavigator.navigateToAboutPreferences() {
    navigate(AboutPreferencesRoute, launchSingleTop = true)
}

fun AppNavigator.navigateToLibraries() {
    navigate(LibrariesRoute, launchSingleTop = true)
}

fun AppNavigator.navigateToLogs() {
    navigate(LogsRoute, launchSingleTop = true)
}

fun AppNavRegistry.aboutPreferencesScreen(
    viewModel: AppUpdateViewModel,
    onLibrariesClick: () -> Unit,
    onLogsClick: () -> Unit,
    onNavigateUp: () -> Unit,
) {
    screen(AboutPreferencesRoute::class) {
        AboutPreferencesScreen(
            viewModel = viewModel,
            onLibrariesClick = onLibrariesClick,
            onLogsClick = onLogsClick,
            onNavigateUp = onNavigateUp,
        )
    }
}

fun AppNavRegistry.librariesScreen(onNavigateUp: () -> Unit) {
    screen(LibrariesRoute::class) {
        LibrariesScreen(onNavigateUp = onNavigateUp)
    }
}

fun AppNavRegistry.logsScreen(onNavigateUp: () -> Unit) {
    screen(LogsRoute::class) {
        LogsScreen(onNavigateUp = onNavigateUp)
    }
}
