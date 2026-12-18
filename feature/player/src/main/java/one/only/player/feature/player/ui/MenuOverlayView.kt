package one.only.player.feature.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.ui.R
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.components.title
import one.only.player.core.ui.designsystem.AppIcons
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

// 路由内容交叉渐变时长：淡入略长于淡出，尺寸形变由面板 spring 承担过渡主体
private const val MENU_ROUTE_ENTER_FADE_MS = 180
private const val MENU_ROUTE_EXIT_FADE_MS = 120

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
    data object Cast : MenuRoute
}

@Composable
fun BoxScope.MenuOverlayView(
    externalRoute: MenuRoute?,
    title: String,
    canGoBack: Boolean,
    sizeTier: PanelSizeTier,
    onBack: () -> Unit,
    onDismiss: () -> Unit = {},
    panelState: FloatingPlayerPanelState = rememberFloatingPlayerPanelState(),
    trailingActions: (@Composable () -> Unit)? = null,
    miniIslandActions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable (MenuRoute) -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    // 面板退出动画期间沿用最后一次可见的路由、标题与尺寸档位，避免退场瞬间尺寸闪跳
    var lastVisibleRoute by remember { mutableStateOf(externalRoute) }
    var lastVisibleTitle by remember { mutableStateOf(title) }
    var lastVisibleCanGoBack by remember { mutableStateOf(canGoBack) }
    var lastVisibleSizeTier by remember { mutableStateOf(sizeTier) }
    SideEffect {
        if (externalRoute != null) {
            lastVisibleRoute = externalRoute
            lastVisibleTitle = title
            lastVisibleCanGoBack = canGoBack
            lastVisibleSizeTier = sizeTier
        }
    }
    val displayedRoute = externalRoute ?: lastVisibleRoute
    val displayedTitle = if (externalRoute != null) title else lastVisibleTitle
    val displayedCanGoBack = if (externalRoute != null) canGoBack else lastVisibleCanGoBack
    val displayedSizeTier = if (externalRoute != null) sizeTier else lastVisibleSizeTier
    val displayedTrailingActions = if (externalRoute != null) trailingActions else null
    val displayedMiniIslandActions = if (externalRoute != null) miniIslandActions else null
    FloatingPlayerPanel(
        shouldShow = externalRoute != null,
        title = displayedTitle,
        panelState = panelState,
        sizeTier = displayedSizeTier,
        testTag = "panel_player_menu",
        onDismiss = onDismiss,
        trailingActions = displayedTrailingActions,
        miniIslandActions = displayedMiniIslandActions,
        navigationIcon = if (displayedCanGoBack) {
            {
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
            }
        } else {
            null
        },
    ) {
        // 内容纯渐变切换，去掉缩放弹入，避免叠影与尺寸形变脱节造成闪烁
        AnimatedContent(
            targetState = displayedRoute,
            transitionSpec = {
                fadeIn(tween(MENU_ROUTE_ENTER_FADE_MS)) togetherWith fadeOut(tween(MENU_ROUTE_EXIT_FADE_MS))
            },
            label = "menu_route",
            modifier = Modifier.fillMaxSize(),
        ) { route ->
            if (route != null) {
                content(route)
            }
        }
    }
}
