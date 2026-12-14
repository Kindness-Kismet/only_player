package one.only.player.navigation

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.core.net.toUri
import one.only.player.MainActivity
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.feature.player.LandscapePlayerActivity
import one.only.player.feature.player.PlayerActivity
import one.only.player.feature.player.PortraitPlayerActivity
import one.only.player.feature.player.extensions.rememberedActivityOrientation
import one.only.player.feature.player.extensions.toActivityOrientation
import one.only.player.feature.player.service.PlayerService
import one.only.player.feature.videopicker.navigation.MediaPickerRoute
import one.only.player.feature.videopicker.navigation.MediaPickerScreenMode
import one.only.player.feature.videopicker.navigation.historyScreen
import one.only.player.feature.videopicker.navigation.mediaPickerScreen
import one.only.player.feature.videopicker.navigation.navigateToHistory
import one.only.player.feature.videopicker.navigation.navigateToMediaPickerScreen
import one.only.player.feature.videopicker.navigation.navigateToMoveTargetScreen
import one.only.player.feature.videopicker.navigation.navigateToPlaylists
import one.only.player.feature.videopicker.navigation.navigateToRecycleBinScreen
import one.only.player.feature.videopicker.navigation.navigateToSearch
import one.only.player.feature.videopicker.navigation.playlistsScreen
import one.only.player.feature.videopicker.navigation.searchScreen
import one.only.player.feature.videopicker.screens.mediapicker.MediaPickerRoute as MediaPickerScreenRoute

@Composable
fun MediaRootPage(
    context: Context,
    navigator: AppNavigator,
    onRootSelected: (RootDestination) -> Unit,
) {
    MediaPickerScreenRoute(
        onNavigateUp = navigator::navigateUp,
        onNavigateHome = {},
        onSettingsClick = { onRootSelected(RootDestination.SETTINGS) },
        onPlayVideo = { video, playerPreferences ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
            )
        },
        onPlayUri = context::startPlayerActivity,
        onFolderClick = { folderPath, screenMode ->
            navigator.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = screenMode,
            )
        },
        onAncestorFolderClick = { _, _ -> },
        onRecycleBinClick = navigator::navigateToRecycleBinScreen,
        onSearchClick = navigator::navigateToSearch,
        onHistoryClick = navigator::navigateToHistory,
        onPlaylistsClick = navigator::navigateToPlaylists,
        onCloudClick = { onRootSelected(RootDestination.CLOUD) },
        onFavoritesClick = { onRootSelected(RootDestination.FAVORITES) },
        onExitAppClick = { context.exitApp() },
        onMoveSelectionStarted = navigator::openMoveTarget,
        onMoveSelectionClosed = navigator::closeMoveTarget,
    )
}

fun AppNavRegistry.mediaDetailNavGraph(
    context: Context,
    navigator: AppNavigator,
    onRootSelected: (RootDestination) -> Unit,
) {
    mediaPickerScreen(
        onNavigateUp = navigator::navigateUp,
        onNavigateHome = { onRootSelected(RootDestination.HOME) },
        onSettingsClick = { onRootSelected(RootDestination.SETTINGS) },
        onPlayVideo = { video, playerPreferences ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
            )
        },
        onPlayUri = context::startPlayerActivity,
        onFolderClick = { folderPath, screenMode ->
            navigator.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = screenMode,
            )
        },
        onAncestorFolderClick = { folderPath, screenMode ->
            navigator.popBackStack(RootPagerRoute, inclusive = false)
            navigator.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = screenMode,
            )
        },
        onRecycleBinClick = navigator::navigateToRecycleBinScreen,
        onSearchClick = navigator::navigateToSearch,
        onHistoryClick = navigator::navigateToHistory,
        onPlaylistsClick = navigator::navigateToPlaylists,
        onCloudClick = { onRootSelected(RootDestination.CLOUD) },
        onFavoritesClick = { onRootSelected(RootDestination.FAVORITES) },
        onExitAppClick = { context.exitApp() },
        onMoveSelectionStarted = navigator::openMoveTarget,
        onMoveSelectionClosed = navigator::closeMoveTarget,
    )

    searchScreen(
        onNavigateUp = navigator::navigateUp,
        onPlayVideo = { video, playerPreferences, playlist ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
                playlist = playlist.map { it.uriString.toUri() },
            )
        },
        onFolderClick = { folderPath ->
            navigator.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = MediaPickerScreenMode.LIBRARY,
            )
        },
        onMoveSelectionStarted = navigator::openMoveTarget,
    )

    historyScreen(
        onNavigateUp = navigator::navigateUp,
        onPlayVideo = { video, playerPreferences ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
            )
        },
    )

    playlistsScreen(
        onNavigateUp = navigator::navigateUp,
        onPlayVideos = { video, playerPreferences, playlist ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
                playlist = playlist,
            )
        },
    )
}

private fun AppNavigator.openMoveTarget() {
    navigateToMoveTargetScreen()
}

private fun AppNavigator.closeMoveTarget() {
    popBackStack(MediaPickerRoute(), inclusive = true)
}

private fun Context.exitApp() {
    stopService(Intent(this, PlayerService::class.java))
    (this as? MainActivity)?.finishAffinity()
}

private fun Context.startPlayerActivity(
    uri: Uri,
    launchOrientation: Int? = null,
    playlist: List<Uri> = emptyList(),
) {
    val activityClass = launchOrientation.playerActivityClass()
    val intent = Intent(this, activityClass).apply {
        action = Intent.ACTION_VIEW
        data = uri
        launchOrientation?.takeIf { activityClass == PlayerActivity::class.java }?.let {
            putExtra(PlayerActivity.EXTRA_LAUNCH_ORIENTATION, it)
        }
        if (playlist.isNotEmpty()) {
            putParcelableArrayListExtra("video_list", ArrayList(playlist))
        }
    }
    startActivity(intent)
}

private fun Int?.playerActivityClass(): Class<out PlayerActivity> = when (this) {
    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE -> LandscapePlayerActivity::class.java
    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT -> PortraitPlayerActivity::class.java
    else -> PlayerActivity::class.java
}

private fun resolveLaunchOrientation(playerPreferences: PlayerPreferences): Int? = playerPreferences.rememberedActivityOrientation()
    ?: playerPreferences.playerScreenOrientation.toActivityOrientation().takeUnless { it == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
