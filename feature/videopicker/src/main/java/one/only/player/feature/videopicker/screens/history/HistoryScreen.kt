package one.only.player.feature.videopicker.screens.history

import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.only.player.core.common.Utils
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Video
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppIconButton as MiuixIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.CancelButton
import one.only.player.core.ui.components.CardItemGap
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.SearchTopAppBar
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.copy
import one.only.player.core.ui.extensions.subtractBottomPadding
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.feature.videopicker.composables.LibraryEntryItem
import one.only.player.feature.videopicker.composables.LibraryIconThumb
import one.only.player.feature.videopicker.composables.MediaItemContentPadding
import one.only.player.feature.videopicker.composables.MediaMessageState
import one.only.player.feature.videopicker.composables.MenuAction
import one.only.player.feature.videopicker.composables.RemoteServerConnectingDialog
import one.only.player.feature.videopicker.composables.ThumbnailBadge
import one.only.player.feature.videopicker.composables.VideoName
import one.only.player.feature.videopicker.composables.VideoThumbnail
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HistoryRoute(
    viewModel: HistoryViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
    onPlayVideo: (Video, PlayerPreferences) -> Unit,
    onPlayRemoteVideo: (uri: Uri, headers: Map<String, String>) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onPlayVideo = onPlayVideo,
        onPlayRemoteVideo = onPlayRemoteVideo,
        onEvent = viewModel::onEvent,
    )
}

@Composable
internal fun HistoryScreen(
    uiState: HistoryUiState,
    onNavigateUp: () -> Unit = {},
    onPlayVideo: (Video, PlayerPreferences) -> Unit = { _, _ -> },
    onPlayRemoteVideo: (uri: Uri, headers: Map<String, String>) -> Unit = { _, _ -> },
    onEvent: (HistoryUiEvent) -> Unit = {},
) {
    val context = LocalContext.current
    var isSearchActive by rememberSaveable { mutableStateOf(uiState.searchQuery.isNotEmpty()) }
    var shouldShowClearDialog by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()

    LaunchedEffect(uiState.searchQuery) {
        if (uiState.searchQuery.isNotEmpty()) {
            isSearchActive = true
        }
    }

    LaunchedEffect(uiState.openTarget) {
        val target = uiState.openTarget ?: return@LaunchedEffect
        onPlayRemoteVideo(target.uri, target.headers)
        onEvent(HistoryUiEvent.ConsumeOpenTarget)
    }

    LaunchedEffect(uiState.openMessage) {
        val message = uiState.openMessage ?: return@LaunchedEffect
        val messageText = when (message) {
            HistoryOpenMessage.ServerRemoved -> context.getString(R.string.remote_server_removed)
            is HistoryOpenMessage.ServerUnreachable -> context.getString(R.string.remote_server_unreachable, message.serverName)
        }
        Toast.makeText(context, messageText, Toast.LENGTH_SHORT).show()
        onEvent(HistoryUiEvent.ConsumeOpenMessage)
    }

    AppScaffold(
        topBar = {
            AnimatedContent(
                targetState = isSearchActive,
                label = "history_top_bar",
            ) { isSearching ->
                if (isSearching) {
                    SearchTopAppBar(
                        query = uiState.searchQuery,
                        placeholder = stringResource(R.string.search_watch_history),
                        searchFieldTestTag = "input_history_search",
                        clearButtonTestTag = "btn_history_search_clear",
                        isActive = isSearchActive,
                        onQueryChange = { onEvent(HistoryUiEvent.UpdateSearchQuery(it)) },
                        onClose = {
                            isSearchActive = false
                            onEvent(HistoryUiEvent.UpdateSearchQuery(""))
                        },
                    )
                } else {
                    AppTopAppBar(
                        title = stringResource(R.string.watch_history),
                        scrollBehavior = scrollBehavior,
                        onTitleDoubleClick = { scrollScope.launch { listState.scrollToItem(0) } },
                        navigationIcon = {
                            MiuixIconButton(
                                onClick = onNavigateUp,
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .testTag("btn_history_back"),
                            ) {
                                MiuixIcon(
                                    imageVector = AppIcons.ArrowBack,
                                    contentDescription = stringResource(id = R.string.navigate_up),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        actions = {
                            MiuixIconButton(
                                onClick = { isSearchActive = true },
                                modifier = Modifier.testTag("btn_history_search"),
                            ) {
                                MiuixIcon(
                                    imageVector = AppIcons.Search,
                                    contentDescription = stringResource(R.string.search),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            if (uiState.totalCount > 0) {
                                MiuixIconButton(
                                    onClick = { shouldShowClearDialog = true },
                                    modifier = Modifier.testTag("btn_history_clear"),
                                ) {
                                    MiuixIcon(
                                        imageVector = AppIcons.DeleteSweep,
                                        contentDescription = stringResource(R.string.clear_watch_history),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets.displayCutout,
    ) { innerPadding ->
        val shouldShowFilterBar = uiState.totalCount > 0 && (uiState.hasMixedSources || uiState.selectedFilter != HistorySourceFilter.ALL)
        val duplicatedServerNames = remember(uiState.videos) {
            uiState.videos
                .mapNotNull { it.remoteInfo }
                .distinctBy { it.serverId }
                .mapNotNull { it.displayServerName?.lowercase() }
                .groupingBy { it }
                .eachCount()
                .filterValues { it > 1 }
                .keys
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(top = innerPadding.calculateTopPadding())
                .padding(start = innerPadding.calculateStartPadding(LocalLayoutDirection.current)),
        ) {
            if (shouldShowFilterBar) {
                HistorySourceFilterRow(
                    selectedFilter = uiState.selectedFilter,
                    onSelectFilter = { filter -> onEvent(HistoryUiEvent.SelectFilter(filter)) },
                )
            }

            if (uiState.videos.isEmpty()) {
                HistoryEmptyState(
                    totalCount = uiState.totalCount,
                    isSearching = uiState.searchQuery.isNotBlank(),
                    selectedFilter = uiState.selectedFilter,
                    contentPadding = innerPadding.copy(
                        top = if (shouldShowFilterBar) 8.dp else PageContentTopPadding,
                        start = 0.dp,
                    ).withBottomFallback(),
                )
            } else {
                val listContentPadding = innerPadding.copy(
                    top = if (shouldShowFilterBar) 8.dp else PageContentTopPadding,
                    start = 0.dp,
                ).withBottomFallback()
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = listContentPadding.subtractBottomPadding(MediaItemContentPadding),
                        verticalArrangement = Arrangement.spacedBy(CardItemGap),
                    ) {
                        items(
                            uiState.videos,
                            key = Video::uriString,
                        ) { video ->
                            val shouldShowServerAddress = video.remoteInfo?.displayServerName?.lowercase() in duplicatedServerNames
                            HistoryVideoItem(
                                video = video,
                                preferences = uiState.preferences,
                                isConnecting = video.uriString == uiState.connectingState?.videoUri,
                                shouldShowServerAddress = shouldShowServerAddress,
                                onClick = {
                                    if (video.remoteInfo != null) {
                                        onEvent(HistoryUiEvent.OpenRemoteVideo(video))
                                    } else {
                                        onPlayVideo(video, uiState.playerPreferences)
                                    }
                                },
                                onRemove = { onEvent(HistoryUiEvent.Remove(video)) },
                            )
                        }
                    }
                    AppVerticalScrollbar(
                        state = listState,
                        contentPadding = listContentPadding,
                    )
                }
            }
        }
    }

    uiState.connectingState?.let { connecting ->
        RemoteServerConnectingDialog(
            serverLabel = connecting.serverLabel,
            onCancel = { onEvent(HistoryUiEvent.CancelConnecting) },
        )
    }

    if (shouldShowClearDialog) {
        AppDialog(
            onDismissRequest = { shouldShowClearDialog = false },
            title = stringResource(R.string.clear_watch_history),
            content = {
                Text(text = stringResource(R.string.clear_watch_history_description))
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag("btn_history_clear_confirm"),
                    text = stringResource(R.string.clear_watch_history),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        onEvent(HistoryUiEvent.Clear)
                        shouldShowClearDialog = false
                    },
                )
            },
            dismissButton = { CancelButton(onClick = { shouldShowClearDialog = false }) },
        )
    }
}

@Composable
private fun HistorySourceFilterRow(
    selectedFilter: HistorySourceFilter,
    onSelectFilter: (HistorySourceFilter) -> Unit,
) {
    val filters = HistorySourceFilter.entries
    val tabs = listOf(
        stringResource(R.string.history_filter_all),
        stringResource(R.string.history_filter_local),
        stringResource(R.string.history_filter_cloud),
    )
    TabRowWithContour(
        tabs = tabs,
        selectedTabIndex = filters.indexOf(selectedFilter).coerceAtLeast(0),
        onTabSelected = { index -> onSelectFilter(filters[index]) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("tabs_history_source_filter"),
    )
}

@Composable
private fun HistoryEmptyState(
    totalCount: Int,
    isSearching: Boolean,
    selectedFilter: HistorySourceFilter,
    contentPadding: PaddingValues,
) {
    if (isSearching) {
        MediaMessageState(
            icon = AppIcons.Search,
            title = stringResource(R.string.no_results_found),
            contentPadding = contentPadding,
        )
        return
    }
    if (totalCount > 0 && selectedFilter == HistorySourceFilter.LOCAL) {
        MediaMessageState(
            icon = AppIcons.History,
            title = stringResource(R.string.history_empty_filter_local),
            contentPadding = contentPadding,
        )
        return
    }
    if (totalCount > 0 && selectedFilter == HistorySourceFilter.CLOUD) {
        MediaMessageState(
            icon = AppIcons.Cloud,
            title = stringResource(R.string.history_empty_filter_cloud),
            contentPadding = contentPadding,
        )
        return
    }
    MediaMessageState(
        icon = AppIcons.History,
        title = stringResource(R.string.no_watch_history),
        message = stringResource(R.string.empty_watch_history_hint),
        contentPadding = contentPadding,
    )
}

@Composable
private fun HistoryVideoItem(
    video: Video,
    preferences: ApplicationPreferences,
    isConnecting: Boolean,
    shouldShowServerAddress: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val playedAtMs = video.lastPlayedAt?.time
    val relativeTime = remember(playedAtMs) {
        playedAtMs?.let { playedAt ->
            DateUtils.getRelativeTimeSpanString(
                playedAt,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
        }
    }
    val remoteInfo = video.remoteInfo
    val chips = if (isConnecting) {
        listOf(stringResource(R.string.history_connecting_server))
    } else {
        buildList {
            if (remoteInfo != null) {
                add(
                    remoteInfo.formatServerSourceLabel(includeAddress = shouldShowServerAddress)
                        ?: stringResource(R.string.remote_server_removed),
                )
                val playedPosition = video.playbackPosition
                if (playedPosition > 0) {
                    add(stringResource(R.string.history_played_position, Utils.formatDurationMillis(playedPosition)))
                }
                relativeTime?.let(::add)
            } else {
                add(stringResource(R.string.history_source_local))
                relativeTime?.let(::add)
                if (preferences.shouldShowSizeField) {
                    add(video.formattedFileSize)
                }
                if (preferences.shouldShowResolutionField && video.height > 0) {
                    add("${video.height}p")
                }
            }
        }
    }

    LibraryEntryItem(
        title = {
            VideoName(text = if (preferences.shouldShowExtensionField) video.nameWithExtension else video.displayName)
        },
        chips = chips,
        testTag = "history_item_${video.displayName}",
        onClick = onClick,
        leadingContent = {
            if (remoteInfo != null) {
                Box {
                    LibraryIconThumb(icon = AppIcons.Cloud)
                    ThumbnailBadge(
                        text = remoteInfo.protocol.displayLabel(),
                        modifier = Modifier
                            .padding(6.dp)
                            .align(Alignment.BottomEnd),
                    )
                }
            } else {
                VideoThumbnail(
                    video = video,
                    preferences = preferences,
                )
            }
        },
        overflowActions = listOf(
            MenuAction(
                text = stringResource(R.string.remove_from_history),
                icon = AppIcons.Delete,
                testTag = "item_history_remove_${video.displayName}",
                onClick = onRemove,
            ),
        ),
    )
}
