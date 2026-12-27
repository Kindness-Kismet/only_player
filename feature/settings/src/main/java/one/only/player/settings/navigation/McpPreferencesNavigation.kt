package one.only.player.settings.navigation

import android.content.Context
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.navOptions
import one.only.player.core.ui.navigation.miuixComposable
import one.only.player.settings.screens.mcp.McpPreferencesScreen

const val mcpPreferencesNavigationRoute = "mcp_preferences_route"

fun NavController.navigateToMcpPreferences(navOptions: NavOptions? = navOptions { launchSingleTop = true }) {
    this.navigate(mcpPreferencesNavigationRoute, navOptions)
}

fun NavGraphBuilder.mcpPreferencesScreen(
    onNavigateUp: () -> Unit,
    onToggleLocalServer: (Context, Boolean) -> Unit,
) {
    miuixComposable(route = mcpPreferencesNavigationRoute) {
        McpPreferencesScreen(onNavigateUp = onNavigateUp, onToggleLocalServer = onToggleLocalServer)
    }
}
