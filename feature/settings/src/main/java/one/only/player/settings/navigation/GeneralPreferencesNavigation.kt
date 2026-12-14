package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.general.GeneralPreferencesScreen

@Serializable
data object GeneralPreferencesRoute : NavKey

fun AppNavigator.navigateToGeneralPreferences() {
    navigate(GeneralPreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.generalPreferencesScreen(onNavigateUp: () -> Unit) {
    screen(GeneralPreferencesRoute::class) {
        GeneralPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
