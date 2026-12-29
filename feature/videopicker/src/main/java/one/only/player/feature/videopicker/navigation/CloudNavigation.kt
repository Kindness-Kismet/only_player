package one.only.player.feature.videopicker.navigation

import android.net.Uri
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavOptions
import androidx.navigation.navOptions
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.miuixBackStack
import one.only.player.core.ui.navigation.miuixComposable
import one.only.player.core.ui.navigation.popBackStackWithTransition
import one.only.player.feature.videopicker.screens.cloud.CloudBrowseRoute as CloudBrowseScreenRoute
import one.only.player.feature.videopicker.screens.cloud.CloudHomeRoute as CloudHomeScreenRoute

@Serializable
data object CloudHomeRoute

@Serializable
data class CloudBrowseRoute(
    val serverId: Long,
    val initialPath: String = "/",
)

fun NavController.navigateToCloudHome(
    navOptions: NavOptions? = navOptions { launchSingleTop = true },
) {
    this.navigate(CloudHomeRoute, navOptions)
}

fun NavController.navigateToCloudBrowse(
    serverId: Long,
    initialPath: String = "/",
    navOptions: NavOptions? = null,
) {
    val encodedInitialPath = Uri.encode(initialPath)
    this.navigate(CloudBrowseRoute(serverId = serverId, initialPath = encodedInitialPath), navOptions)
}

fun NavHostController.returnToCloudDirectory(
    serverId: Long,
    path: String?,
) {
    val branch = miuixBackStack()
        .asReversed()
        .takeWhile { it.destination.hasRoute<CloudBrowseRoute>() }
        .map { it.toRoute<CloudBrowseRoute>() }
        .takeWhile { it.serverId == serverId }
    val first = branch.lastOrNull() ?: return
    val target = CloudBrowseRoute(serverId, Uri.encode(path ?: "/"))
    if (target in branch) {
        popBackStackWithTransition(target)
        return
    }
    // 从收藏直达时祖先可能不在栈内，替换当前目录分支并保留原入口。
    navigate(target) { popUpTo(first) { inclusive = true } }
}

fun NavGraphBuilder.cloudHomeScreen(
    onServerClick: (Long) -> Unit,
) {
    miuixComposable<CloudHomeRoute> {
        CloudHomeScreenRoute(onServerClick = onServerClick)
    }
}

fun NavGraphBuilder.cloudBrowseScreen(
    onNavigateUp: () -> Unit,
    onDirectoryClick: (serverId: Long, path: String) -> Unit,
    onAncestorClick: (serverId: Long, path: String?) -> Unit,
    onPlayVideo: (uri: Uri, headers: Map<String, String>, initialSubtitleDirectoryUri: Uri?, playlist: List<Uri>, playlistRemotePaths: List<String>) -> Unit,
) {
    miuixComposable<CloudBrowseRoute> {
        CloudBrowseScreenRoute(
            onNavigateUp = onNavigateUp,
            onDirectoryClick = onDirectoryClick,
            onAncestorClick = onAncestorClick,
            onPlayVideo = onPlayVideo,
        )
    }
}
