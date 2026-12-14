package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.appearance.AppearancePreferencesScreen

@Serializable
data object AppearancePreferencesRoute : NavKey

fun AppNavigator.navigateToAppearancePreferences() {
    navigate(AppearancePreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.appearancePreferencesScreen(onNavigateUp: () -> Unit) {
    screen(AppearancePreferencesRoute::class) {
        AppearancePreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
