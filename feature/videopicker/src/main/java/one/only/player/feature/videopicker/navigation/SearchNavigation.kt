package one.only.player.feature.videopicker.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Video
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.feature.videopicker.screens.search.SearchRoute

@Serializable
object SearchRoute : NavKey

fun AppNavigator.navigateToSearch() {
    navigate(SearchRoute)
}

fun AppNavRegistry.searchScreen(
    onNavigateUp: () -> Unit,
    onPlayVideo: (video: Video, playerPreferences: PlayerPreferences, playlist: List<Video>) -> Unit,
    onFolderClick: (folderPath: String) -> Unit,
    onMoveSelectionStarted: () -> Unit,
) {
    screen(SearchRoute::class) {
        SearchRoute(
            onPlayVideo = onPlayVideo,
            onNavigateUp = onNavigateUp,
            onFolderClick = onFolderClick,
            onMoveSelectionStarted = onMoveSelectionStarted,
        )
    }
}
