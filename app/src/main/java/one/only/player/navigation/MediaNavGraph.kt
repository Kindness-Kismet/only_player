package one.only.player.navigation

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.core.net.toUri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import kotlinx.serialization.Serializable
import one.only.player.MainActivity
import one.only.player.core.model.AppEntry
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.ui.navigation.miuixComposable
import one.only.player.feature.player.LandscapePlayerActivity
import one.only.player.feature.player.PlayerActivity
import one.only.player.feature.player.PortraitPlayerActivity
import one.only.player.feature.player.extensions.rememberedActivityOrientation
import one.only.player.feature.player.extensions.toActivityOrientation
import one.only.player.feature.player.service.PlayerService
import one.only.player.feature.videopicker.navigation.CloudHomeRoute
import one.only.player.feature.videopicker.navigation.FavoritesRoute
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
import one.only.player.feature.videopicker.screens.history.HistoryRoute
import one.only.player.feature.videopicker.screens.home.HomeRoute
import one.only.player.feature.videopicker.screens.mediapicker.MediaPickerRoute as MediaPickerScreenRoute
import one.only.player.feature.videopicker.screens.playlists.PlaylistsRoute
import one.only.player.settings.navigation.navigateToCustomizeNavigation
import one.only.player.settings.navigation.navigateToEqualizer
import one.only.player.settings.navigation.navigateToSettings

@Serializable
internal data object LocalLibraryRoute

// 仅从根容器发起的导航允许切换分页。二级页始终压栈，保留来路。
internal fun NavHostController.openLibraryPage(
    target: RootDestination,
    roots: RootNavigationState? = null,
    shouldAnimate: Boolean = true,
) {
    if (roots != null && target in roots.destinations) {
        if (shouldAnimate) roots.animateTo(target) else roots.jumpTo(target)
        return
    }
    when (target) {
        RootDestination.LOCAL -> navigate(LocalLibraryRoute)
        RootDestination.CLOUD -> navigate(CloudHomeRoute)
        RootDestination.FAVORITES -> navigate(FavoritesRoute)
        RootDestination.HISTORY -> navigateToHistory()
        RootDestination.PLAYLISTS -> navigateToPlaylists()
        RootDestination.HOME -> error("Home requires the root pager")
    }
}

@Composable
fun HomeRootPage(
    context: Context,
    navController: NavHostController,
    onRootSelected: (RootDestination) -> Unit,
) {
    HomeRoute(
        onNavigate = { entry ->
            when (entry) {
                AppEntry.SETTINGS -> navController.navigateToSettings()
                AppEntry.NAVIGATION -> navController.navigateToCustomizeNavigation()
                AppEntry.RECYCLE_BIN -> navController.navigateToRecycleBinScreen()
                AppEntry.EQUALIZER -> navController.navigateToEqualizer()
                AppEntry.SEARCH -> navController.navigateToSearch()
                else -> onRootSelected(RootDestination.forEntry(entry))
            }
        },
        onOpenFolder = { navController.navigateToMediaPickerScreen(folderId = it.value) },
        onOpenPlaylist = { navController.navigateToPlaylists(playlistId = it) },
        onPlayVideo = { video, preferences ->
            context.startPlayerActivity(video.uriString.toUri(), resolveLaunchOrientation(preferences))
        },
        onPlayRemoteVideo = context::startRemoteVideo,
        onPlayUri = context::startPlayerActivity,
    )
}

@Composable
fun MediaRootPage(
    context: Context,
    navController: NavHostController,
) {
    MediaPickerScreenRoute(
        onNavigateUp = navController::navigateUp,
        onNavigateHome = {},
        onSettingsClick = navController::navigateToSettings,
        onPlayVideo = { video, playerPreferences ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
            )
        },
        onPlayUri = context::startPlayerActivity,
        onFolderClick = { folderPath, screenMode ->
            navController.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = screenMode,
            )
        },
        onAncestorFolderClick = { _, _ -> },
        onRecycleBinClick = navController::navigateToRecycleBinScreen,
        onSearchClick = navController::navigateToSearch,
        onExitAppClick = { context.exitApp() },
        onMoveSelectionStarted = navController::openMoveTarget,
        onMoveSelectionClosed = navController::closeMoveTarget,
    )
}

@Composable
fun HistoryRootPage(context: Context) {
    HistoryRoute(
        onPlayVideo = { video, preferences ->
            context.startPlayerActivity(video.uriString.toUri(), resolveLaunchOrientation(preferences))
        },
        onPlayRemoteVideo = context::startRemoteVideo,
    )
}

@Composable
fun PlaylistsRootPage(
    context: Context,
    navController: NavHostController,
) {
    PlaylistsRoute(
        onOpenPlaylist = { navController.navigateToPlaylists(playlistId = it) },
        onPlayVideos = { video, preferences, playlist ->
            context.startPlayerActivity(video.uriString.toUri(), resolveLaunchOrientation(preferences), playlist)
        },
    )
}

fun NavGraphBuilder.mediaDetailNavGraph(
    context: Context,
    navController: NavHostController,
    onLocalRoot: () -> Unit,
) {
    miuixComposable<LocalLibraryRoute> { MediaRootPage(context, navController) }
    miuixComposable<CloudHomeRoute> { CloudRootPage(navController) }
    miuixComposable<FavoritesRoute> { FavoritesRootPage(context, navController) }
    mediaPickerScreen(
        onNavigateUp = navController::navigateUp,
        onNavigateHome = onLocalRoot,
        onSettingsClick = navController::navigateToSettings,
        onPlayVideo = { video, playerPreferences ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
            )
        },
        onPlayUri = context::startPlayerActivity,
        onFolderClick = { folderPath, screenMode ->
            navController.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = screenMode,
            )
        },
        onAncestorFolderClick = { folderPath, screenMode ->
            if (!navController.popBackStack(LocalLibraryRoute, inclusive = false)) {
                navController.popBackStack(RootPagerRoute, inclusive = false)
            }
            navController.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = screenMode,
            )
        },
        onNavigateMoveRoot = {
            navController.popBackStack(MediaPickerRoute(), inclusive = false)
        },
        onMoveAncestorFolderClick = { folderPath ->
            navController.popBackStack(MediaPickerRoute(), inclusive = false)
            navController.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = MediaPickerScreenMode.LIBRARY,
            )
        },
        onRecycleBinClick = navController::navigateToRecycleBinScreen,
        onSearchClick = navController::navigateToSearch,
        onExitAppClick = { context.exitApp() },
        onMoveSelectionStarted = navController::openMoveTarget,
        onMoveSelectionClosed = navController::closeMoveTarget,
    )

    searchScreen(
        onNavigateUp = navController::navigateUp,
        onPlayVideo = { video, playerPreferences, playlist ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
                playlist = playlist.map { it.uriString.toUri() },
            )
        },
        onFolderClick = { folderPath ->
            navController.navigateToMediaPickerScreen(
                folderId = folderPath,
                screenMode = MediaPickerScreenMode.LIBRARY,
            )
        },
        onMoveSelectionStarted = navController::openMoveTarget,
    )

    historyScreen(
        onPlayVideo = { video, playerPreferences ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
            )
        },
        onPlayRemoteVideo = context::startRemoteVideo,
    )

    playlistsScreen(
        onOpenPlaylist = { navController.navigateToPlaylists(playlistId = it) },
        onPlayVideos = { video, playerPreferences, playlist ->
            context.startPlayerActivity(
                uri = video.uriString.toUri(),
                launchOrientation = resolveLaunchOrientation(playerPreferences),
                playlist = playlist,
            )
        },
    )
}

private fun Context.startRemoteVideo(
    uri: Uri,
    headers: Map<String, String>,
) {
    val intent = Intent(this, PlayerActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = uri
        if (headers.isNotEmpty()) {
            val headerBundle = Bundle().apply {
                headers.forEach { (key, value) -> putString(key, value) }
            }
            putExtra("headers", headerBundle)
        }
    }
    startActivity(intent)
}

private fun NavHostController.openMoveTarget() {
    navigateToMoveTargetScreen()
}

private fun NavHostController.closeMoveTarget() {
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
