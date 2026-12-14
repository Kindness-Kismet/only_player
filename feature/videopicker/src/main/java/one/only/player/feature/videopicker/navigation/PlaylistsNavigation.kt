package one.only.player.feature.videopicker.navigation

import android.net.Uri
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Video
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.feature.videopicker.screens.playlists.PlaylistsRoute as PlaylistsScreenRoute

@Serializable
data object PlaylistsRoute : NavKey

fun AppNavigator.navigateToPlaylists() {
    navigate(PlaylistsRoute)
}

fun AppNavRegistry.playlistsScreen(
    onNavigateUp: () -> Unit,
    onPlayVideos: (video: Video, playerPreferences: PlayerPreferences, playlist: List<Uri>) -> Unit,
) {
    screen(PlaylistsRoute::class) {
        PlaylistsScreenRoute(
            onNavigateUp = onNavigateUp,
            onPlayVideos = onPlayVideos,
        )
    }
}
