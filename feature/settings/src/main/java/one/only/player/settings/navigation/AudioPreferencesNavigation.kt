package one.only.player.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.navOptions
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.miuixComposable
import one.only.player.settings.screens.audio.AudioPreferencesScreen

const val audioPreferencesNavigationRoute = "audio_preferences_route"

fun NavController.navigateToAudioPreferences(navOptions: NavOptions? = navOptions { launchSingleTop = true }) {
    this.navigate(audioPreferencesNavigationRoute, navOptions)
}

@Serializable
private data object EqualizerRoute

fun NavController.navigateToEqualizer() {
    navigate(EqualizerRoute) { launchSingleTop = true }
}

fun NavGraphBuilder.audioPreferencesScreen(onNavigateUp: () -> Unit) {
    miuixComposable<EqualizerRoute> {
        AudioPreferencesScreen(onNavigateUp = onNavigateUp, isEqualizerOnly = true)
    }
    miuixComposable(route = audioPreferencesNavigationRoute) {
        AudioPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
