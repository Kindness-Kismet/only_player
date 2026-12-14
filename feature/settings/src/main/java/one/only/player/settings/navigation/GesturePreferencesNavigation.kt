package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.gesture.GesturePreferencesScreen

@Serializable
data object GesturePreferencesRoute : NavKey

fun AppNavigator.navigateToGesturePreferences() {
    navigate(GesturePreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.gesturePreferencesScreen(onNavigateUp: () -> Unit) {
    screen(GesturePreferencesRoute::class) {
        GesturePreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
