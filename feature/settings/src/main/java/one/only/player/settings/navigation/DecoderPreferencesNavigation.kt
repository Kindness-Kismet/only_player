package one.only.player.settings.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.settings.screens.decoder.DecoderPreferencesScreen

@Serializable
data object DecoderPreferencesRoute : NavKey

fun AppNavigator.navigateToDecoderPreferences() {
    navigate(DecoderPreferencesRoute, launchSingleTop = true)
}

fun AppNavRegistry.decoderPreferencesScreen(onNavigateUp: () -> Unit) {
    screen(DecoderPreferencesRoute::class) {
        DecoderPreferencesScreen(onNavigateUp = onNavigateUp)
    }
}
