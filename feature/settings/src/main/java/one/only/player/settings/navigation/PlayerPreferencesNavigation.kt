package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.player.PlayerControlsCustomizeScreen
import one.only.player.settings.screens.player.PlayerPreferencesScreen

@Serializable
data object PlayerPreferencesRoute : NavKey

@Serializable
data object PlayerControlsCustomizeRoute : NavKey

fun AppNavigator.navigateToPlayerPreferences() {
    navigate(PlayerPreferencesRoute, launchSingleTop = true)
}

fun AppNavigator.navigateToPlayerControlsCustomize() {
    navigate(PlayerControlsCustomizeRoute, launchSingleTop = true)
}

fun AppNavRegistry.playerPreferencesScreen(
    onNavigateUp: () -> Unit,
    onCustomizeControlsClick: () -> Unit,
) {
    screen(PlayerPreferencesRoute::class) {
        PlayerPreferencesScreen(
            onNavigateUp = onNavigateUp,
            onCustomizeControlsClick = onCustomizeControlsClick,
        )
    }
}

fun AppNavRegistry.playerControlsCustomizeScreen(onNavigateUp: () -> Unit) {
    screen(PlayerControlsCustomizeRoute::class) {
        PlayerControlsCustomizeScreen(onNavigateUp = onNavigateUp)
    }
}
