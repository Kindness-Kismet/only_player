package one.only.player.feature.videopicker.screens.history

import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
import one.only.player.core.ui.components.MediaMessageState
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.SearchClearButton
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.copy
import one.only.player.core.ui.extensions.subtractBottomPadding
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.feature.videopicker.composables.LibraryEntryItem
import one.only.player.feature.videopicker.composables.LibraryIconThumb
import one.only.player.feature.videopicker.composables.MediaItemContentPadding
import one.only.player.feature.videopicker.composables.MenuAction
import one.only.player.feature.videopicker.composables.RemoteServerConnectingDialog
import one.only.player.feature.videopicker.composables.ThumbnailBadge
import one.only.player.feature.videopicker.composables.VideoName
import one.only.player.feature.videopicker.composables.VideoThumbnail
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val HistoryTimeColumnWidth = 48.dp
private val HistoryTimelineWidth = 16.dp
private val HistoryThumbnailWidth = 64.dp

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
    var shouldShowClearDialog by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val locale = LocalConfiguration.current.locales[0]
    val zoneId = ZoneId.systemDefault()
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)
    }
    // 按设备时区归并日期，保留当天记录已有的倒序。
    val dateGroups = remember(uiState.videos, zoneId) {
        uiState.videos.groupBy { video ->
            video.lastPlayedAt?.toInstant()?.atZone(zoneId)?.toLocalDate()
        }.entries.sortedByDescending { it.key }
    }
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

    LaunchedEffect(uiState.searchQuery) {
        listState.scrollToItem(0)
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
            AppTopAppBar(
                title = stringResource(R.string.watch_history),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    MiuixIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier.padding(start = 12.dp).testTag("btn_history_back"),
                    ) {
                        MiuixIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
                actions = {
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
        },
        contentWindowInsets = WindowInsets.displayCutout,
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val contentPadding = innerPadding.copy(
            top = PageContentTopPadding,
            start = 0.dp,
            end = 0.dp,
        ).withBottomFallback()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
                .imePadding(),
        ) {
            HistorySearchField(
                query = uiState.searchQuery,
                onQueryChange = { onEvent(HistoryUiEvent.UpdateSearchQuery(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (uiState.videos.isEmpty()) {
                    HistoryEmptyState(
                        isSearching = uiState.searchQuery.isNotBlank(),
                        contentPadding = contentPadding,
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                            .testTag("list_history"),
                        contentPadding = contentPadding.subtractBottomPadding(MediaItemContentPadding),
                        verticalArrangement = Arrangement.spacedBy(CardItemGap),
                    ) {
                        dateGroups.forEachIndexed { groupIndex, (date, videos) ->
                            if (date != null) {
                                item(key = "date:$date", contentType = "date") {
                                    HistoryDateHeader(
                                        dateLabel = date.format(dateFormatter),
                                        isFirstGroup = groupIndex == 0,
                                        modifier = Modifier.testTag("history_date_$date"),
                                    )
                                }
                            }
                            itemsIndexed(
                                items = videos,
                                key = { _, video -> video.uriString },
                                contentType = { _, _ -> "video" },
                            ) { index, video ->
                                val shouldShowServerAddress = video.remoteInfo?.displayServerName?.lowercase() in duplicatedServerNames
                                HistoryTimelineRow(video = video, isLastItem = index == videos.lastIndex) {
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
                        }
                    }
                    AppVerticalScrollbar(state = listState, contentPadding = contentPadding)
                }
            }
        }
    }

    uiState.connectingState?.let { connecting ->
        RemoteServerConnectingDialog(serverLabel = connecting.serverLabel, onCancel = { onEvent(HistoryUiEvent.CancelConnecting) })
    }
    if (shouldShowClearDialog) {
        AppDialog(
            onDismissRequest = { shouldShowClearDialog = false },
            title = stringResource(R.string.clear_watch_history),
            content = { Text(text = stringResource(R.string.clear_watch_history_description)) },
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
private fun HistorySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchLabel = stringResource(R.string.search_watch_history)
    var isFocused by remember { mutableStateOf(false) }
    InputField(
        query = query,
        onQueryChange = onQueryChange,
        onSearch = {
            keyboardController?.hide()
            focusManager.clearFocus()
        },
        expanded = isFocused || query.isNotEmpty(),
        onExpandedChange = { isFocused = it },
        label = searchLabel,
        modifier = modifier
            .fillMaxWidth()
            .testTag("input_history_search")
            .semantics { contentDescription = searchLabel }
            .onFocusChanged { isFocused = it.isFocused },
        leadingIcon = {
            MiuixIcon(
                imageVector = AppIcons.Search,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = SearchBarDefaults.LeadingIconStartPadding, end = SearchBarDefaults.LeadingIconEndPadding)
                    .size(24.dp),
            )
        },
        trailingIcon = {
            SearchClearButton(
                query = query,
                testTag = "btn_history_search_clear",
                onClear = { onQueryChange("") },
            )
        },
    )
}

@Composable
private fun HistoryDateHeader(
    dateLabel: String,
    isFirstGroup: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.16f)
    Text(
        text = dateLabel,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (isFirstGroup) 0.dp else 8.dp)
            .drawBehind {
                val y = size.height - 0.5.dp.toPx()
                drawLine(color = lineColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            .padding(vertical = 8.dp)
            .semantics { heading() },
        style = MiuixTheme.textStyles.body2,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.onSurface,
    )
}

@Composable
private fun HistoryTimelineRow(
    video: Video,
    isLastItem: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val lineColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.24f)
    val dotColor = MiuixTheme.colorScheme.primary
    val playedTime = video.lastPlayedAt?.time?.let { DateUtils.formatDateTime(context, it, DateUtils.FORMAT_SHOW_TIME) }.orEmpty()
    Row(
        modifier = Modifier.fillMaxWidth().drawBehind {
            val startX = (HistoryTimeColumnWidth + HistoryTimelineWidth / 2).toPx()
            val x = if (layoutDirection == LayoutDirection.Ltr) startX else size.width - startX
            val dotY = 18.dp.toPx()
            // 每个日期组独立收尾，行间细线延伸到下一条记录。
            drawLine(
                color = lineColor,
                start = Offset(x, 0f),
                end = Offset(x, if (isLastItem) size.height - 8.dp.toPx() else size.height + CardItemGap.toPx()),
                strokeWidth = 1.dp.toPx(),
            )
            drawCircle(color = dotColor, radius = 3.dp.toPx(), center = Offset(x, dotY))
        },
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = playedTime,
            modifier = Modifier
                .width(HistoryTimeColumnWidth)
                .padding(top = 10.dp)
                .testTag("history_time_${video.displayName}"),
            style = MiuixTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = dotColor,
        )
        Spacer(modifier = Modifier.width(HistoryTimelineWidth))
        Box(modifier = Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun HistoryEmptyState(
    isSearching: Boolean,
    contentPadding: PaddingValues,
) {
    if (isSearching) {
        MediaMessageState(icon = AppIcons.Search, title = stringResource(R.string.no_results_found), contentPadding = contentPadding)
    } else {
        MediaMessageState(
            icon = AppIcons.History,
            title = stringResource(R.string.no_watch_history),
            message = stringResource(R.string.empty_watch_history_hint),
            contentPadding = contentPadding,
        )
    }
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
    val remoteInfo = video.remoteInfo
    val chips = if (isConnecting) {
        listOf(stringResource(R.string.history_connecting_server))
    } else {
        buildList {
            if (remoteInfo != null) {
                add(remoteInfo.formatServerSourceLabel(includeAddress = shouldShowServerAddress) ?: stringResource(R.string.remote_server_removed))
                val playedPosition = video.playbackPosition
                if (playedPosition > 0) {
                    add(stringResource(R.string.history_played_position, Utils.formatDurationMillis(playedPosition)))
                }
            } else {
                add(stringResource(R.string.history_source_local))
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
        title = { VideoName(text = if (preferences.shouldShowExtensionField) video.nameWithExtension else video.displayName) },
        chips = chips,
        testTag = "history_item_${video.displayName}",
        onClick = onClick,
        leadingContent = {
            if (remoteInfo != null) {
                Box {
                    LibraryIconThumb(icon = AppIcons.Cloud, modifier = Modifier.width(HistoryThumbnailWidth))
                    ThumbnailBadge(text = remoteInfo.protocol.displayLabel(), modifier = Modifier.padding(6.dp).align(Alignment.BottomEnd))
                }
            } else {
                VideoThumbnail(video = video, preferences = preferences, modifier = Modifier.width(HistoryThumbnailWidth))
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
