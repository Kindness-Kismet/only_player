package one.only.player.feature.videopicker.navigation

import android.net.Uri
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.feature.videopicker.screens.favorites.FavoritesRoute as FavoritesScreenRoute

@Serializable
data object FavoritesRoute : NavKey

fun AppNavigator.navigateToFavorites() {
    navigate(FavoritesRoute)
}

fun AppNavRegistry.favoritesScreen(
    onNavigateUp: () -> Unit,
    onPlayLocalVideo: (Uri) -> Unit,
    onOpenLocalFolder: (String) -> Unit,
    onOpenRemoteDirectory: (Long, String) -> Unit,
    onPlayRemoteVideo: (Uri, Map<String, String>, Uri?, List<Uri>, List<String>) -> Unit,
) {
    screen(FavoritesRoute::class) {
        FavoritesScreenRoute(
            onNavigateUp = onNavigateUp,
            onPlayLocalVideo = onPlayLocalVideo,
            onOpenLocalFolder = onOpenLocalFolder,
            onOpenRemoteDirectory = onOpenRemoteDirectory,
            onPlayRemoteVideo = onPlayRemoteVideo,
        )
    }
}
