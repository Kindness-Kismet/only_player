package one.only.player.feature.videopicker.navigation

import android.net.Uri
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.core.ui.navigation.ProvideNavEntryArguments
import one.only.player.feature.videopicker.screens.cloud.CloudBrowseRoute as CloudBrowseScreenRoute
import one.only.player.feature.videopicker.screens.cloud.CloudHomeRoute as CloudHomeScreenRoute

@Serializable
data object CloudHomeRoute : NavKey

@Serializable
data class CloudBrowseRoute(
    val serverId: Long,
    val initialPath: String = "/",
) : NavKey

fun AppNavigator.navigateToCloudHome() {
    navigate(CloudHomeRoute, launchSingleTop = true)
}

fun AppNavigator.navigateToCloudBrowse(
    serverId: Long,
    initialPath: String = "/",
) {
    val encodedInitialPath = Uri.encode(initialPath)
    navigate(CloudBrowseRoute(serverId = serverId, initialPath = encodedInitialPath))
}

fun AppNavRegistry.cloudHomeScreen(
    onNavigateUp: () -> Unit,
    onServerClick: (Long) -> Unit,
) {
    screen(CloudHomeRoute::class) {
        CloudHomeScreenRoute(
            onNavigateUp = onNavigateUp,
            onServerClick = onServerClick,
        )
    }
}

fun AppNavRegistry.cloudBrowseScreen(
    onNavigateUp: () -> Unit,
    onDirectoryClick: (serverId: Long, path: String) -> Unit,
    onPlayVideo: (uri: Uri, headers: Map<String, String>, initialSubtitleDirectoryUri: Uri?, playlist: List<Uri>, playlistRemotePaths: List<String>) -> Unit,
) {
    screen(CloudBrowseRoute::class) { key ->
        ProvideNavEntryArguments(
            "serverId" to key.serverId,
            "initialPath" to key.initialPath,
        ) {
            CloudBrowseScreenRoute(
                onNavigateUp = onNavigateUp,
                onDirectoryClick = onDirectoryClick,
                onPlayVideo = onPlayVideo,
            )
        }
    }
}
