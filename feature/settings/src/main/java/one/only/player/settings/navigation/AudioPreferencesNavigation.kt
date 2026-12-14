package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.audio.AudioPreferencesScreen

@Serializable
data object AudioPreferencesRoute : NavKey

fun AppNavigator.navigateToAudioPreferences() {
    navigate(AudioPreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.audioPreferencesScreen(onNavigateUp: () -> Unit) {
    screen(AudioPreferencesRoute::class) {
        AudioPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
