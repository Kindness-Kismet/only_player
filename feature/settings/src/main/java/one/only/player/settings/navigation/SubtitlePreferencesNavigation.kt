package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.subtitle.SubtitlePreferencesScreen

@Serializable
data object SubtitlePreferencesRoute : NavKey

fun AppNavigator.navigateToSubtitlePreferences() {
    navigate(SubtitlePreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.subtitlePreferencesScreen(onNavigateUp: () -> Unit) {
    screen(SubtitlePreferencesRoute::class) {
        SubtitlePreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
