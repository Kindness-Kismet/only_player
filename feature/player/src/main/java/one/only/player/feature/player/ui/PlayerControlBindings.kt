package one.only.player.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.extensions.icon
import one.only.player.core.ui.extensions.id
import one.only.player.core.ui.extensions.label

// 控件点击后的行为：要么打开面板，要么直接执行
internal sealed interface PlayerControlAction {
    data class OpenPanel(val route: MenuRoute) : PlayerControlAction

    data class Execute(val onExecute: () -> Unit) : PlayerControlAction
}

// 菜单和角落共用同一份绑定，控件换位置不改变行为
internal data class PlayerControlBinding(
    val control: PlayerControl,
    val icon: ImageVector,
    val label: String,
    val menuTestTag: String,
    val cornerTestTag: String,
    val action: PlayerControlAction,
    // isAvailable 为 true 才渲染整个控件；isEnabled 为 true 才可点击
    val isAvailable: Boolean = true,
    val isEnabled: Boolean = true,
    val isHighlighted: Boolean = false,
    val hasStatusDot: Boolean = false,
)

@Composable
internal fun playerControlBindings(
    isPipSupported: Boolean,
    isTakingScreenshot: Boolean,
    hasChapters: Boolean,
    isCastingActive: Boolean = false,
    isCastConnecting: Boolean = false,
    isAbLoopActive: Boolean = false,
    isSmartSkipEnabled: Boolean = false,
    onRotate: () -> Unit,
    onPictureInPicture: () -> Unit,
    onScreenshot: () -> Unit,
    onPlayInBackground: () -> Unit,
    onToggleControlsLock: () -> Unit,
    onToggleAbLoop: () -> Unit,
): Map<PlayerControl, PlayerControlBinding> {
    val isLocalRenderControlEnabled = !isCastingActive
    val bindings = listOf(
        binding(
            control = PlayerControl.ROTATE,
            action = PlayerControlAction.Execute(onRotate),
        ),
        binding(
            control = PlayerControl.PLAYLIST,
            action = PlayerControlAction.OpenPanel(MenuRoute.Playlist),
        ),
        binding(
            control = PlayerControl.PLAYBACK_SPEED,
            action = PlayerControlAction.OpenPanel(MenuRoute.PlaybackSpeed),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.SUBTITLE,
            action = PlayerControlAction.OpenPanel(MenuRoute.Subtitle),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.SUBTITLE_STYLE,
            action = PlayerControlAction.OpenPanel(MenuRoute.SubtitlePreferences(SubtitleSettingsPage.STYLE)),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.AUDIO,
            action = PlayerControlAction.OpenPanel(MenuRoute.Audio),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.AUDIO_EQUALIZER,
            action = PlayerControlAction.OpenPanel(MenuRoute.AudioEqualizer),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.CHAPTERS,
            action = PlayerControlAction.OpenPanel(MenuRoute.Chapters),
            isAvailable = hasChapters,
        ),
        binding(
            control = PlayerControl.SMART_SKIP,
            action = PlayerControlAction.OpenPanel(MenuRoute.SmartSkip),
            isHighlighted = isSmartSkipEnabled,
            hasStatusDot = isSmartSkipEnabled,
        ),
        binding(
            control = PlayerControl.SCALE,
            action = PlayerControlAction.OpenPanel(MenuRoute.VideoContentScale),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.DECODER,
            action = PlayerControlAction.OpenPanel(MenuRoute.Decoder),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.VIDEO_INFO,
            action = PlayerControlAction.OpenPanel(MenuRoute.VideoInfo),
        ),
        binding(
            control = PlayerControl.VIDEO_FILTERS,
            action = PlayerControlAction.OpenPanel(MenuRoute.VideoFilters),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.SLEEP_TIMER,
            action = PlayerControlAction.OpenPanel(MenuRoute.SleepTimer),
        ),
        binding(
            control = PlayerControl.MARK,
            action = PlayerControlAction.OpenPanel(MenuRoute.PlaybackMarks),
        ),
        binding(
            control = PlayerControl.LOCK,
            action = PlayerControlAction.Execute(onToggleControlsLock),
        ),
        binding(
            control = PlayerControl.MUTE,
            action = PlayerControlAction.OpenPanel(MenuRoute.Mute),
        ),
        binding(
            control = PlayerControl.AMBIENCE_MODE,
            action = PlayerControlAction.OpenPanel(MenuRoute.AmbienceMode),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.MIRROR_VIDEO,
            action = PlayerControlAction.OpenPanel(MenuRoute.MirrorVideo),
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.PIP,
            action = PlayerControlAction.Execute(onPictureInPicture),
            isAvailable = isPipSupported,
            isEnabled = isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.SCREENSHOT,
            action = PlayerControlAction.Execute(onScreenshot),
            isEnabled = !isTakingScreenshot && isLocalRenderControlEnabled,
        ),
        binding(
            control = PlayerControl.BACKGROUND_PLAY,
            action = PlayerControlAction.Execute(onPlayInBackground),
        ),
        binding(
            control = PlayerControl.LOOP,
            action = PlayerControlAction.OpenPanel(MenuRoute.LoopMode),
        ),
        binding(
            control = PlayerControl.AB_LOOP,
            action = PlayerControlAction.Execute(onToggleAbLoop),
            isEnabled = isLocalRenderControlEnabled,
            isHighlighted = isAbLoopActive,
            hasStatusDot = isAbLoopActive,
        ),
        binding(
            control = PlayerControl.SHUFFLE,
            action = PlayerControlAction.OpenPanel(MenuRoute.ShuffleMode),
        ),
        binding(
            control = PlayerControl.CAST,
            action = PlayerControlAction.OpenPanel(MenuRoute.Cast),
            isHighlighted = isCastingActive || isCastConnecting,
            hasStatusDot = isCastingActive,
        ),
    )
    return bindings.associateBy(PlayerControlBinding::control)
}

// 按编排顺序取出可渲染的绑定
internal fun Map<PlayerControl, PlayerControlBinding>.resolve(controls: List<PlayerControl>): List<PlayerControlBinding> = controls
    .mapNotNull { control -> get(control) }
    .filter { it.isAvailable }

private fun PlayerControl.menuTestTag(): String = "menu_item_$id"

private fun PlayerControl.cornerTestTag(): String = "btn_corner_$id"

@Composable
private fun binding(
    control: PlayerControl,
    action: PlayerControlAction,
    isAvailable: Boolean = true,
    isEnabled: Boolean = true,
    isHighlighted: Boolean = false,
    hasStatusDot: Boolean = false,
): PlayerControlBinding = PlayerControlBinding(
    control = control,
    icon = control.icon(),
    label = control.label(),
    menuTestTag = control.menuTestTag(),
    cornerTestTag = control.cornerTestTag(),
    action = action,
    isAvailable = isAvailable,
    isEnabled = isEnabled,
    isHighlighted = isHighlighted,
    hasStatusDot = hasStatusDot,
)
