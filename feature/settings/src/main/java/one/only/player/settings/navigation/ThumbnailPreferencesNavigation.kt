package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.thumbnail.ThumbnailPreferencesScreen

@Serializable
data object ThumbnailPreferencesRoute : NavKey

fun AppNavigator.navigateToThumbnailPreferencesScreen() {
    navigate(ThumbnailPreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.thumbnailPreferencesScreen(onNavigateUp: () -> Unit) {
    screen(ThumbnailPreferencesRoute::class) {
        ThumbnailPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
