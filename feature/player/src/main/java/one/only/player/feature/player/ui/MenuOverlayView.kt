package one.only.player.feature.player.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.R
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.components.isTvDevice
import one.only.player.core.ui.components.title
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.PlayerViewModel
import one.only.player.feature.player.ui.panel.FloatingPlayerPanel
import one.only.player.feature.player.ui.panel.FloatingPlayerPanelState
import one.only.player.feature.player.ui.panel.PanelSizeTier
import one.only.player.feature.player.ui.panel.rememberFloatingPlayerPanelState
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton

// 按路由内容复杂度映射面板尺寸档位，触发重功能时自动平滑扩大。
internal fun MenuRoute?.panelSizeTier(
    isAudioEqualizerAdvancedExpanded: Boolean,
    hasOnlineSubtitleResults: Boolean,
): PanelSizeTier = when (this) {
    null, MenuRoute.Root -> PanelSizeTier.MINI
    MenuRoute.Mute,
    MenuRoute.AmbienceMode,
    MenuRoute.MirrorVideo,
    MenuRoute.LoopMode,
    MenuRoute.ShuffleMode,
    MenuRoute.Decoder,
    MenuRoute.SubtitleAdd,
    -> PanelSizeTier.COMPACT

    MenuRoute.PlaybackSpeed,
    MenuRoute.Audio,
    MenuRoute.VideoContentScale,
    MenuRoute.SleepTimer,
    MenuRoute.SubtitleSync,
    is MenuRoute.SubtitleDetails,
    MenuRoute.SubtitleSearchLanguage,
    MenuRoute.VideoFilterPresets,
    MenuRoute.AudioEqualizerPresets,
    -> PanelSizeTier.STANDARD

    MenuRoute.AudioEqualizer -> if (isAudioEqualizerAdvancedExpanded) {
        PanelSizeTier.LARGE
    } else {
        PanelSizeTier.STANDARD
    }

    MenuRoute.Subtitle,
    MenuRoute.PlaybackMarks,
    MenuRoute.SubtitleSearchSettings,
    MenuRoute.Cast,
    -> PanelSizeTier.MEDIUM

    is MenuRoute.SubtitlePreferences -> if (page.isStylePage) {
        PanelSizeTier.EXPANDED
    } else {
        PanelSizeTier.MEDIUM
    }

    MenuRoute.AllMenu,
    MenuRoute.VideoFilters,
    MenuRoute.Playlist,
    MenuRoute.Chapters,
    MenuRoute.SmartSkip,
    -> PanelSizeTier.EXPANDED

    MenuRoute.SubtitleSearch -> if (hasOnlineSubtitleResults) {
        PanelSizeTier.LARGE
    } else {
        PanelSizeTier.MEDIUM
    }

    MenuRoute.VideoInfo -> PanelSizeTier.LARGE
}

@Composable
internal fun MenuRoute?.panelTitle(playlistItemCount: Int = 0): String = when (this) {
    null, MenuRoute.Root, MenuRoute.AllMenu -> stringResource(R.string.menu)
    MenuRoute.Mute -> stringResource(R.string.mute_switch)
    MenuRoute.AmbienceMode -> stringResource(R.string.ambience_mode)
    MenuRoute.MirrorVideo -> stringResource(R.string.mirror_video)
    MenuRoute.Audio -> stringResource(R.string.select_audio_track)
    MenuRoute.Subtitle -> stringResource(R.string.subtitle_management)
    MenuRoute.SubtitleAdd -> stringResource(R.string.subtitle_add)
    MenuRoute.SubtitleSync -> stringResource(R.string.subtitle_sync)
    is MenuRoute.SubtitlePreferences -> page.title()
    is MenuRoute.SubtitleDetails -> stringResource(R.string.subtitle_details)
    MenuRoute.SubtitleSearch -> stringResource(R.string.online_subtitle_search)
    MenuRoute.SubtitleSearchSettings -> stringResource(R.string.online_subtitle_search_settings)
    MenuRoute.SubtitleSearchLanguage -> stringResource(R.string.online_subtitle_search_language)
    MenuRoute.PlaybackSpeed -> stringResource(R.string.select_playback_speed)
    MenuRoute.VideoContentScale -> stringResource(R.string.video_zoom)
    MenuRoute.VideoInfo -> stringResource(R.string.video_info)
    MenuRoute.VideoFilters -> stringResource(R.string.video_filters)
    MenuRoute.VideoFilterPresets -> stringResource(R.string.video_filter_presets)
    MenuRoute.AudioEqualizer -> stringResource(R.string.audio_equalizer)
    MenuRoute.AudioEqualizerPresets -> stringResource(R.string.audio_equalizer_presets)
    MenuRoute.Playlist -> stringResource(R.string.now_playing_with_count, playlistItemCount)
    MenuRoute.SleepTimer -> stringResource(R.string.sleep_timer)
    MenuRoute.Decoder -> stringResource(R.string.decoder_priority)
    MenuRoute.PlaybackMarks -> stringResource(R.string.playback_marks)
    MenuRoute.Chapters -> stringResource(R.string.chapters)
    MenuRoute.SmartSkip -> stringResource(R.string.smart_skip)
    MenuRoute.LoopMode -> stringResource(R.string.loop_mode)
    MenuRoute.ShuffleMode -> stringResource(R.string.shuffle)
    MenuRoute.Cast -> stringResource(R.string.cast_to_device)
}

@Composable
internal fun RowScope.MiniIslandTwinActions(
    onExpandAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    MiuixIconButton(
        modifier = Modifier.testTag("btn_menu_expand_all"),
        onClick = onExpandAll,
    ) {
        MiuixIcon(
            imageVector = AppIcons.DashBoard,
            contentDescription = stringResource(R.string.menu),
            tint = tokens.contentColor,
        )
    }
    MiuixIconButton(
        modifier = Modifier.testTag("btn_player_panel_close"),
        onClick = onDismiss,
    ) {
        MiuixIcon(
            imageVector = AppIcons.Close,
            contentDescription = stringResource(R.string.player_panel_close),
            tint = tokens.contentColor,
        )
    }
}

// 菜单大面板的编辑模式状态，标题栏编辑按钮与网格内容经 CompositionLocal 共享。
@Stable
internal class MenuReorderState(
    private val onCommitOrder: (List<PlayerControl>) -> Unit,
) {
    var isReorderModeEnabled by mutableStateOf(false)
        private set

    fun toggleReorderMode() {
        isReorderModeEnabled = !isReorderModeEnabled
    }

    fun exitReorderMode() {
        isReorderModeEnabled = false
    }

    fun commitOrder(orderedControls: List<PlayerControl>) {
        onCommitOrder(orderedControls)
    }
}

internal val LocalMenuReorderState = compositionLocalOf<MenuReorderState?> { null }

@Composable
private fun MenuEditActionButton(
    reorderState: MenuReorderState,
) {
    val tokens = rememberPlayerPanelTokens()
    val isReorderModeEnabled = reorderState.isReorderModeEnabled
    MiuixIconButton(
        modifier = Modifier.testTag("btn_menu_edit"),
        onClick = reorderState::toggleReorderMode,
    ) {
        MiuixIcon(
            imageVector = if (isReorderModeEnabled) AppIcons.Check else AppIcons.Edit,
            contentDescription = stringResource(
                if (isReorderModeEnabled) R.string.menu_reorder_done else R.string.menu_reorder_edit,
            ),
            tint = if (isReorderModeEnabled) tokens.accentColor else tokens.contentColor,
        )
    }
}

sealed interface MenuRoute {
    data object Root : MenuRoute
    data object AllMenu : MenuRoute
    data object Mute : MenuRoute
    data object AmbienceMode : MenuRoute
    data object MirrorVideo : MenuRoute
    data object SleepTimer : MenuRoute
    data object Decoder : MenuRoute
    data object LoopMode : MenuRoute
    data object ShuffleMode : MenuRoute
    data object PlaybackSpeed : MenuRoute
    data object Audio : MenuRoute
    data object Subtitle : MenuRoute
    data object SubtitleAdd : MenuRoute
    data object SubtitleSync : MenuRoute
    data class SubtitlePreferences(val page: SubtitleSettingsPage) : MenuRoute
    data class SubtitleDetails(val mediaId: String, val subtitleKey: String) : MenuRoute
    data object SubtitleSearch : MenuRoute
    data object SubtitleSearchSettings : MenuRoute
    data object SubtitleSearchLanguage : MenuRoute
    data object Playlist : MenuRoute
    data object VideoContentScale : MenuRoute
    data object VideoInfo : MenuRoute
    data object VideoFilters : MenuRoute
    data object VideoFilterPresets : MenuRoute
    data object AudioEqualizer : MenuRoute
    data object AudioEqualizerPresets : MenuRoute
    data object PlaybackMarks : MenuRoute
    data object Chapters : MenuRoute
    data object SmartSkip : MenuRoute
    data object Cast : MenuRoute
}

private data class MenuPanelKey(
    val route: MenuRoute?,
    val canGoBack: Boolean,
)

@Composable
fun BoxScope.MenuOverlayView(
    externalRoute: MenuRoute?,
    title: @Composable (MenuRoute?) -> String,
    canGoBack: Boolean,
    sizeTier: PanelSizeTier,
    onBack: () -> Unit,
    onDismiss: () -> Unit = {},
    panelState: FloatingPlayerPanelState = rememberFloatingPlayerPanelState(),
    trailingActions: (@Composable (MenuRoute) -> Unit)? = null,
    miniIslandActions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable (MenuRoute) -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    // 面板退出动画期间沿用最后一次可见的路由、返回态与尺寸档位，退场瞬间保持尺寸连续
    var lastVisibleRoute by remember { mutableStateOf(externalRoute) }
    var lastVisibleCanGoBack by remember { mutableStateOf(canGoBack) }
    var lastVisibleSizeTier by remember { mutableStateOf(sizeTier) }
    SideEffect {
        if (externalRoute != null) {
            lastVisibleRoute = externalRoute
            lastVisibleCanGoBack = canGoBack
            lastVisibleSizeTier = sizeTier
        }
    }
    val displayedRoute = externalRoute ?: lastVisibleRoute
    val displayedCanGoBack = if (externalRoute != null) canGoBack else lastVisibleCanGoBack
    val displayedSizeTier = if (externalRoute != null) sizeTier else lastVisibleSizeTier
    val displayedMiniIslandActions = if (externalRoute != null) miniIslandActions else null
    val focusRequester = remember { FocusRequester() }
    // 面板可见且焦点节点挂载后再请求焦点，避免初始空路由时请求落空。
    val isTv = isTvDevice()
    LaunchedEffect(externalRoute, displayedRoute) {
        if (!isTv || externalRoute == null || displayedRoute == null) return@LaunchedEffect
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }
    // 调用方不传 ViewModel，菜单重排的持久化从 Activity 作用域取同一个 PlayerViewModel。
    val activity = LocalActivity.current
    val playerViewModel = remember(activity) {
        (activity as? ViewModelStoreOwner)?.let { owner ->
            ViewModelProvider(owner)[PlayerViewModel::class.java]
        }
    }
    val reorderState = remember(playerViewModel) {
        playerViewModel?.let { viewModel ->
            MenuReorderState(onCommitOrder = viewModel::reorderMenuControls)
        }
    }
    LaunchedEffect(externalRoute) {
        if (externalRoute != MenuRoute.AllMenu) {
            reorderState?.exitReorderMode()
        }
    }
    CompositionLocalProvider(LocalMenuReorderState provides reorderState) {
        FloatingPlayerPanel(
            shouldShow = externalRoute != null,
            contentKey = MenuPanelKey(
                route = displayedRoute,
                canGoBack = displayedCanGoBack,
            ),
            title = { key -> title(key.route) },
            panelState = panelState,
            sizeTier = displayedSizeTier,
            testTag = "panel_player_menu",
            focusRequester = focusRequester,
            onDismiss = onDismiss,
            trailingActions = { key ->
                val route = key.route
                if (route != null) {
                    if (route == MenuRoute.AllMenu) {
                        reorderState?.let { MenuEditActionButton(it) }
                    }
                    trailingActions?.invoke(route)
                }
            },
            miniIslandActions = displayedMiniIslandActions,
            navigationIcon = { key ->
                if (key.canGoBack) {
                    MiuixIconButton(
                        modifier = Modifier.testTag("btn_menu_back"),
                        onClick = onBack,
                    ) {
                        MiuixIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                            tint = tokens.contentColor,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(8.dp))
                }
            },
        ) { key ->
            // 按已提交路由渲染，等外壳布局稳定后再统一渐变显示，切换与渐显落在布局稳定之后。
            val route = key.route
            if (route != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content(route)
                }
            }
        }
    }
}
