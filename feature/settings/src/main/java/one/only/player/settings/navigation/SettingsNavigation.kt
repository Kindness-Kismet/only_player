package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.Setting
import one.only.player.settings.SettingsScreen

@Serializable
data object SettingsRoute : NavKey

fun AppNavigator.navigateToSettings() {
    navigate(SettingsRoute, launchSingleTop = true)
}

fun AppNavRegistry.settingsScreen(onNavigateUp: (() -> Unit)? = null, onItemClick: (Setting) -> Unit) {
    screen(SettingsRoute::class) {
        SettingsScreen(onNavigateUp = onNavigateUp, onItemClick = onItemClick)
    }
}
