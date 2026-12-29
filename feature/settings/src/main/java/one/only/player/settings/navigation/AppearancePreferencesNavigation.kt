package one.only.player.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.navOptions
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.miuixComposable
import one.only.player.settings.screens.appearance.AppearancePreferencesScreen
import one.only.player.settings.screens.appearance.CustomizeNavigationScreen

const val appearancePreferencesNavigationRoute = "appearance_preferences_route"

fun NavController.navigateToAppearancePreferences(navOptions: NavOptions? = navOptions { launchSingleTop = true }) {
    this.navigate(appearancePreferencesNavigationRoute, navOptions)
}

@Serializable
private data object CustomizeNavigationRoute

fun NavController.navigateToCustomizeNavigation() {
    navigate(CustomizeNavigationRoute) { launchSingleTop = true }
}

fun NavGraphBuilder.appearancePreferencesScreen(
    onNavigateUp: () -> Unit,
    onCustomizeNavigation: () -> Unit,
) {
    miuixComposable(route = appearancePreferencesNavigationRoute) {
        AppearancePreferencesScreen(onNavigateUp = onNavigateUp, onCustomizeNavigation = onCustomizeNavigation)
    }
    miuixComposable<CustomizeNavigationRoute> {
        CustomizeNavigationScreen(onNavigateUp = onNavigateUp)
    }
}
