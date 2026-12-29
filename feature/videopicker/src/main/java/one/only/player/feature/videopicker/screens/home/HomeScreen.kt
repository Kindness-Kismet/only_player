package one.only.player.feature.videopicker.screens.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.model.AppEntry
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.StoragePath
import one.only.player.core.model.Video
import one.only.player.core.ui.R
import one.only.player.core.ui.base.DataState
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.feature.videopicker.composables.QuickSettingsDialog
import one.only.player.feature.videopicker.screens.history.HistoryPlaybackEffects
import one.only.player.feature.videopicker.screens.history.HistoryUiEvent
import one.only.player.feature.videopicker.screens.history.HistoryUiState
import one.only.player.feature.videopicker.screens.history.HistoryViewModel
import one.only.player.feature.videopicker.screens.mediapicker.NetworkUrlDialog
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeRoute(
    onNavigate: (AppEntry) -> Unit,
    onOpenFolder: (StoragePath) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlayVideo: (Video, PlayerPreferences) -> Unit,
    onPlayRemoteVideo: (Uri, Map<String, String>) -> Unit,
    onPlayUri: (Uri) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    historyViewModel: HistoryViewModel = hiltViewModel(key = "home_history"),
) {
    val history by historyViewModel.uiState.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf<AppEntry?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(onPlayUri) }
    HistoryPlaybackEffects(history, historyViewModel::onEvent, onPlayRemoteVideo)
    HomeScreen(
        history = history,
        library = library,
        onEvent = viewModel::onEvent,
        onOpen = { entry ->
            when (entry) {
                AppEntry.OPEN_FILE -> picker.launch("video/*")
                AppEntry.STREAM, AppEntry.VIEW_SETTINGS -> dialog = entry
                else -> onNavigate(entry)
            }
        },
        onPlay = { video ->
            if (video.remoteInfo == null) {
                onPlayVideo(video, history.playerPreferences)
            } else {
                historyViewModel.onEvent(HistoryUiEvent.OpenRemoteVideo(video))
            }
        },
        onOpenPlaylist = onOpenPlaylist,
        onOpenFolder = onOpenFolder,
    )
    if (dialog == AppEntry.STREAM) {
        NetworkUrlDialog(
            onDismiss = { dialog = null },
            onDone = {
                dialog = null
                onPlayUri(it.toUri())
            },
        )
    }
    if (dialog == AppEntry.VIEW_SETTINGS) {
        QuickSettingsDialog(
            applicationPreferences = history.preferences,
            isRoot = true,
            onDismiss = { dialog = null },
            updatePreferences = { viewModel.onEvent(HomeEvent.UpdateView(it)) },
        )
    }
}

@Composable
private fun HomeScreen(
    history: HistoryUiState,
    library: DataState<HomeLibrary>,
    onEvent: (HomeEvent) -> Unit,
    onOpen: (AppEntry) -> Unit,
    onPlay: (Video) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenFolder: (StoragePath) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()
    val videos = remember(history.videos, history.preferences.excludeFolders) {
        history.videos.asSequence().filter { video ->
            video.playedPercentage < 1f &&
                (video.remoteInfo != null || !history.preferences.isPathExcluded(StoragePath.of(video.parentPath)))
        }.take(3).toList()
    }
    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    AppIconButton(
                        onClick = { onOpen(AppEntry.SEARCH) },
                        modifier = Modifier.testTag("btn_home_search"),
                    ) {
                        Icon(AppIcons.Search, stringResource(R.string.search), tint = MiuixTheme.colorScheme.onSurface)
                    }
                    AppIconButton(
                        onClick = { onOpen(AppEntry.SETTINGS) },
                        modifier = Modifier.testTag("btn_home_settings"),
                    ) {
                        Icon(AppIcons.SettingsLine, stringResource(R.string.settings), tint = MiuixTheme.colorScheme.onSurface)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_content")
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(scrollState)
                .padding(padding.withBottomFallback())
                .padding(top = PageContentTopPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShortcutPanel(history.preferences, onEvent, onOpen)
            if (videos.isNotEmpty()) {
                ContinueWatching(videos, history.preferences, onPlay) { onOpen(AppEntry.HISTORY) }
            }
            if (library.isError) Text(stringResource(R.string.home_library_error))
            val content = library.result ?: return@Column
            if (content.playlists.isNotEmpty()) {
                HomePlaylists(content.playlists, history.preferences.shouldShowThumbnailField, onOpenPlaylist) { onOpen(AppEntry.PLAYLISTS) }
            } else if (history.hasLoaded && history.videos.isEmpty()) {
                EmptyHome { onOpen(AppEntry.OPEN_FILE) }
            }
            if (content.folders.isNotEmpty()) RecentFolders(content.folders, onOpenFolder) { onOpen(AppEntry.LOCAL) }
        }
    }
}
