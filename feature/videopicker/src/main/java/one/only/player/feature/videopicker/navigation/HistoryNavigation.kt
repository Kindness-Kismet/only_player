package one.only.player.feature.videopicker.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Video
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.feature.videopicker.screens.history.HistoryRoute as HistoryScreenRoute

@Serializable
data object HistoryRoute : NavKey

fun AppNavigator.navigateToHistory() {
    navigate(HistoryRoute)
}

fun AppNavRegistry.historyScreen(
    onNavigateUp: () -> Unit,
    onPlayVideo: (video: Video, playerPreferences: PlayerPreferences) -> Unit,
) {
    screen(HistoryRoute::class) {
        HistoryScreenRoute(
            onNavigateUp = onNavigateUp,
            onPlayVideo = onPlayVideo,
        )
    }
}
