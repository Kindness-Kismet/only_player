package one.only.player.feature.player.ui

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.itos.coui.icons.CouiIcons
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppIcon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AnnotationSettings
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.Cycle
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.JumpNext
import top.yukonga.miuix.kmp.icon.symbol.JumpPrevious
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Menu
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.PlaybackSpeed
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.icon.symbol.ScreenCapture
import top.yukonga.miuix.kmp.icon.symbol.ScreenMirroring
import top.yukonga.miuix.kmp.icon.symbol.Sleep
import top.yukonga.miuix.kmp.icon.symbol.SmallWindow
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.icon.symbol.VolumeOff
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector

// 播放器控件语义图符: MIUIX 取官方 Symbol, COUI 优先 COUI 图标库且缺口由 Lucide 补齐, M3 取 Material Icons
internal enum class PlayerGlyph {
    Back,
    Menu,
    Play,
    Pause,
    Previous,
    Next,
    Lock,
    Unlock,
    Playlist,
    PlaybackSpeed,
    Audio,
    AudioEqualizer,
    Subtitle,
    SubtitleStyle,
    Mute,
    Mark,
    Chapters,
    Scale,
    Decoder,
    Ambience,
    VideoFilters,
    Pip,
    Screenshot,
    BackgroundPlay,
    Loop,
    Shuffle,
    SleepTimer,
    Rotate,
    Mirror,
    VideoInfo,
}

internal fun PlayerControl.toPlayerGlyph(): PlayerGlyph = when (this) {
    PlayerControl.BACK -> PlayerGlyph.Back
    PlayerControl.PLAYLIST -> PlayerGlyph.Playlist
    PlayerControl.PLAYBACK_SPEED -> PlayerGlyph.PlaybackSpeed
    PlayerControl.AUDIO -> PlayerGlyph.Audio
    PlayerControl.AUDIO_EQUALIZER -> PlayerGlyph.AudioEqualizer
    PlayerControl.SUBTITLE -> PlayerGlyph.Subtitle
    PlayerControl.SUBTITLE_STYLE -> PlayerGlyph.SubtitleStyle
    PlayerControl.PREVIOUS -> PlayerGlyph.Previous
    PlayerControl.PLAY_PAUSE -> PlayerGlyph.Play
    PlayerControl.NEXT -> PlayerGlyph.Next
    PlayerControl.LOCK -> PlayerGlyph.Lock
    PlayerControl.MUTE -> PlayerGlyph.Mute
    PlayerControl.MARK -> PlayerGlyph.Mark
    PlayerControl.CHAPTERS -> PlayerGlyph.Chapters
    PlayerControl.SCALE -> PlayerGlyph.Scale
    PlayerControl.DECODER -> PlayerGlyph.Decoder
    PlayerControl.AMBIENCE_MODE -> PlayerGlyph.Ambience
    PlayerControl.VIDEO_FILTERS -> PlayerGlyph.VideoFilters
    PlayerControl.PIP -> PlayerGlyph.Pip
    PlayerControl.SCREENSHOT -> PlayerGlyph.Screenshot
    PlayerControl.BACKGROUND_PLAY -> PlayerGlyph.BackgroundPlay
    PlayerControl.LOOP -> PlayerGlyph.Loop
    PlayerControl.SHUFFLE -> PlayerGlyph.Shuffle
    PlayerControl.SLEEP_TIMER -> PlayerGlyph.SleepTimer
    PlayerControl.ROTATE -> PlayerGlyph.Rotate
    PlayerControl.MIRROR_VIDEO -> PlayerGlyph.Mirror
    PlayerControl.VIDEO_INFO -> PlayerGlyph.VideoInfo
}

@Composable
internal fun PlayerModeIcon(
    glyph: PlayerGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    when (LocalDesignSystem.current) {
        DesignSystem.MIUIX -> {
            val symbol = glyph.miuixSymbol()
            if (symbol != null) {
                val vector = remember(symbol) { symbol.toImageVector() }
                AppIcon(
                    imageVector = vector,
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            } else {
                AppIcon(
                    imageVector = glyph.fallbackVector(),
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            }
        }
        DesignSystem.COUI -> {
            val couiVector = glyph.couiVector()
            val drawableRes = glyph.lucideDrawableRes()
            if (couiVector != null) {
                AppIcon(
                    imageVector = couiVector,
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            } else if (drawableRes != null) {
                AppIcon(
                    painter = painterResource(drawableRes),
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            } else {
                AppIcon(
                    imageVector = glyph.fallbackVector(),
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            }
        }
        DesignSystem.MATERIAL3 -> {
            val vector = glyph.materialVector()
            if (vector != null) {
                AppIcon(
                    imageVector = vector,
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            } else {
                AppIcon(
                    imageVector = glyph.fallbackVector(),
                    contentDescription = contentDescription,
                    modifier = modifier,
                    tint = tint,
                )
            }
        }
    }
}

private fun PlayerGlyph.fallbackVector(): ImageVector = when (this) {
    PlayerGlyph.Back -> AppIcons.ArrowBack
    PlayerGlyph.Menu -> AppIcons.Menu
    PlayerGlyph.Play -> AppIcons.Play
    PlayerGlyph.Pause -> AppIcons.Pause
    PlayerGlyph.Previous -> AppIcons.SkipPrevious
    PlayerGlyph.Next -> AppIcons.SkipNext
    PlayerGlyph.Lock -> AppIcons.Lock
    PlayerGlyph.Unlock -> AppIcons.Unlock
    PlayerGlyph.Playlist -> AppIcons.PlaylistPlay
    PlayerGlyph.PlaybackSpeed -> AppIcons.Speed
    PlayerGlyph.Audio -> AppIcons.Audio
    PlayerGlyph.AudioEqualizer -> AppIcons.Equalizer
    PlayerGlyph.Subtitle -> AppIcons.Subtitle
    PlayerGlyph.SubtitleStyle -> AppIcons.FontSize
    PlayerGlyph.Mute -> AppIcons.VolumeUp
    PlayerGlyph.Mark -> AppIcons.History
    PlayerGlyph.Chapters -> AppIcons.PlaylistPlay
    PlayerGlyph.Scale -> AppIcons.Frame
    PlayerGlyph.Decoder -> AppIcons.Decoder
    PlayerGlyph.Ambience -> AppIcons.Ambience
    PlayerGlyph.VideoFilters -> AppIcons.Sensitivity
    PlayerGlyph.Pip -> AppIcons.Pip
    PlayerGlyph.Screenshot -> AppIcons.Screenshot
    PlayerGlyph.BackgroundPlay -> AppIcons.Headset
    PlayerGlyph.Loop -> AppIcons.Loop
    PlayerGlyph.Shuffle -> AppIcons.Shuffle
    PlayerGlyph.SleepTimer -> AppIcons.Timer
    PlayerGlyph.Rotate -> AppIcons.Rotation
    PlayerGlyph.Mirror -> AppIcons.Size
    PlayerGlyph.VideoInfo -> AppIcons.Info
}

// MIUIX 官方 Symbol 集；随机播放无对应符号时回退通用图标
private fun PlayerGlyph.miuixSymbol(): VariableSymbol? = when (this) {
    PlayerGlyph.Back -> MiuixIcons.Symbol.Back
    PlayerGlyph.Menu -> MiuixIcons.Symbol.Menu
    PlayerGlyph.Play -> MiuixIcons.Symbol.Play
    PlayerGlyph.Pause -> MiuixIcons.Symbol.Pause
    // JumpPrevious 字形朝右、JumpNext 朝左（MIUIX 实测），对调使左钮朝左、右钮朝右
    PlayerGlyph.Previous -> MiuixIcons.Symbol.JumpNext
    PlayerGlyph.Next -> MiuixIcons.Symbol.JumpPrevious
    PlayerGlyph.Lock -> MiuixIcons.Symbol.Lock
    PlayerGlyph.Unlock -> MiuixIcons.Symbol.Unlock
    PlayerGlyph.Playlist -> MiuixIcons.Symbol.Playlist
    PlayerGlyph.PlaybackSpeed -> MiuixIcons.Symbol.PlaybackSpeed
    PlayerGlyph.Audio -> MiuixIcons.Symbol.Audio
    PlayerGlyph.AudioEqualizer -> MiuixIcons.Symbol.SoundWave
    PlayerGlyph.Subtitle -> MiuixIcons.Symbol.EditSubtitle
    PlayerGlyph.SubtitleStyle -> MiuixIcons.Symbol.AnnotationSettings
    PlayerGlyph.Mute -> MiuixIcons.Symbol.VolumeOff
    PlayerGlyph.Mark -> MiuixIcons.Symbol.Bookmark
    PlayerGlyph.Chapters -> MiuixIcons.Symbol.ListView
    PlayerGlyph.Scale -> MiuixIcons.Symbol.FullScreen
    PlayerGlyph.Decoder -> MiuixIcons.Symbol.Processor
    PlayerGlyph.Ambience -> MiuixIcons.Symbol.Background
    PlayerGlyph.VideoFilters -> MiuixIcons.Symbol.Filter
    PlayerGlyph.Pip -> MiuixIcons.Symbol.SmallWindow
    PlayerGlyph.Screenshot -> MiuixIcons.Symbol.ScreenCapture
    PlayerGlyph.BackgroundPlay -> MiuixIcons.Symbol.Music1
    PlayerGlyph.Loop -> MiuixIcons.Symbol.Cycle
    PlayerGlyph.Shuffle -> null
    PlayerGlyph.SleepTimer -> MiuixIcons.Symbol.Sleep
    PlayerGlyph.Rotate -> MiuixIcons.Symbol.RotateLeft
    PlayerGlyph.Mirror -> MiuixIcons.Symbol.ScreenMirroring
    PlayerGlyph.VideoInfo -> MiuixIcons.Symbol.Info
}

// COUI 图标库优先: 有对应图标的语义取库内图标, 其余为 null 回退 Lucide 线性图标
@Composable
private fun PlayerGlyph.couiVector(): ImageVector? = when (this) {
    PlayerGlyph.Back -> CouiIcons.Filled.Back
    PlayerGlyph.Menu -> CouiIcons.Filled.More
    PlayerGlyph.Play -> null
    PlayerGlyph.Pause -> null
    PlayerGlyph.Previous -> null
    PlayerGlyph.Next -> null
    PlayerGlyph.Lock -> CouiIcons.Filled.Lock
    PlayerGlyph.Unlock -> null
    PlayerGlyph.Playlist -> null
    PlayerGlyph.PlaybackSpeed -> null
    PlayerGlyph.Audio -> null
    PlayerGlyph.AudioEqualizer -> CouiIcons.Filled.GridSliders
    PlayerGlyph.Subtitle -> null
    PlayerGlyph.SubtitleStyle -> null
    PlayerGlyph.Mute -> null
    PlayerGlyph.Mark -> null
    PlayerGlyph.Chapters -> null
    PlayerGlyph.Scale -> CouiIcons.Filled.Scan
    PlayerGlyph.Decoder -> null
    PlayerGlyph.Ambience -> CouiIcons.Filled.Sun
    PlayerGlyph.VideoFilters -> CouiIcons.Outlined.SliderCustom
    PlayerGlyph.Pip -> null
    PlayerGlyph.Screenshot -> CouiIcons.Outlined.Camera
    PlayerGlyph.BackgroundPlay -> CouiIcons.Outlined.Headset
    PlayerGlyph.Loop -> null
    PlayerGlyph.Shuffle -> null
    PlayerGlyph.SleepTimer -> null
    PlayerGlyph.Rotate -> null
    PlayerGlyph.Mirror -> null
    PlayerGlyph.VideoInfo -> CouiIcons.Outlined.Info
}

// COUI 图标库无对应图标的语义以 Lucide 线性图标补齐
@DrawableRes
private fun PlayerGlyph.lucideDrawableRes(): Int? = when (this) {
    PlayerGlyph.Back -> com.composables.icons.lucide.R.drawable.lucide_ic_arrow_left
    PlayerGlyph.Menu -> com.composables.icons.lucide.R.drawable.lucide_ic_menu
    PlayerGlyph.Play -> com.composables.icons.lucide.R.drawable.lucide_ic_play
    PlayerGlyph.Pause -> com.composables.icons.lucide.R.drawable.lucide_ic_pause
    PlayerGlyph.Previous -> com.composables.icons.lucide.R.drawable.lucide_ic_skip_back
    PlayerGlyph.Next -> com.composables.icons.lucide.R.drawable.lucide_ic_skip_forward
    PlayerGlyph.Lock -> com.composables.icons.lucide.R.drawable.lucide_ic_lock
    PlayerGlyph.Unlock -> com.composables.icons.lucide.R.drawable.lucide_ic_lock_open
    PlayerGlyph.Playlist -> com.composables.icons.lucide.R.drawable.lucide_ic_list_video
    PlayerGlyph.PlaybackSpeed -> com.composables.icons.lucide.R.drawable.lucide_ic_gauge
    PlayerGlyph.Audio -> com.composables.icons.lucide.R.drawable.lucide_ic_audio_lines
    PlayerGlyph.AudioEqualizer -> com.composables.icons.lucide.R.drawable.lucide_ic_audio_waveform
    PlayerGlyph.Subtitle -> com.composables.icons.lucide.R.drawable.lucide_ic_captions
    PlayerGlyph.SubtitleStyle -> com.composables.icons.lucide.R.drawable.lucide_ic_type
    PlayerGlyph.Mute -> com.composables.icons.lucide.R.drawable.lucide_ic_volume_off
    PlayerGlyph.Mark -> com.composables.icons.lucide.R.drawable.lucide_ic_bookmark
    PlayerGlyph.Chapters -> com.composables.icons.lucide.R.drawable.lucide_ic_list_tree
    PlayerGlyph.Scale -> com.composables.icons.lucide.R.drawable.lucide_ic_maximize
    PlayerGlyph.Decoder -> com.composables.icons.lucide.R.drawable.lucide_ic_cpu
    PlayerGlyph.Ambience -> com.composables.icons.lucide.R.drawable.lucide_ic_sun_moon
    PlayerGlyph.VideoFilters -> com.composables.icons.lucide.R.drawable.lucide_ic_sliders_horizontal
    PlayerGlyph.Pip -> com.composables.icons.lucide.R.drawable.lucide_ic_picture_in_picture_2
    PlayerGlyph.Screenshot -> com.composables.icons.lucide.R.drawable.lucide_ic_camera
    PlayerGlyph.BackgroundPlay -> com.composables.icons.lucide.R.drawable.lucide_ic_monitor_play
    PlayerGlyph.Loop -> com.composables.icons.lucide.R.drawable.lucide_ic_repeat
    PlayerGlyph.Shuffle -> com.composables.icons.lucide.R.drawable.lucide_ic_shuffle
    PlayerGlyph.SleepTimer -> com.composables.icons.lucide.R.drawable.lucide_ic_moon
    PlayerGlyph.Rotate -> com.composables.icons.lucide.R.drawable.lucide_ic_rotate_cw
    PlayerGlyph.Mirror -> com.composables.icons.lucide.R.drawable.lucide_ic_flip_horizontal_2
    PlayerGlyph.VideoInfo -> com.composables.icons.lucide.R.drawable.lucide_ic_info
}

private fun PlayerGlyph.materialVector(): ImageVector? = when (this) {
    PlayerGlyph.Back -> Icons.AutoMirrored.Filled.ArrowBack
    PlayerGlyph.Menu -> Icons.Filled.Menu
    PlayerGlyph.Play -> Icons.Filled.PlayArrow
    PlayerGlyph.Pause -> Icons.Filled.Pause
    PlayerGlyph.Previous -> Icons.Filled.SkipPrevious
    PlayerGlyph.Next -> Icons.Filled.SkipNext
    PlayerGlyph.Lock -> Icons.Filled.Lock
    PlayerGlyph.Unlock -> Icons.Filled.LockOpen
    PlayerGlyph.Playlist -> Icons.Filled.QueueMusic
    PlayerGlyph.PlaybackSpeed -> Icons.Filled.Speed
    PlayerGlyph.Audio -> Icons.Filled.Audiotrack
    PlayerGlyph.AudioEqualizer -> Icons.Filled.GraphicEq
    PlayerGlyph.Subtitle -> Icons.Filled.Subtitles
    PlayerGlyph.SubtitleStyle -> Icons.Filled.TextFields
    PlayerGlyph.Mute -> Icons.Filled.VolumeOff
    PlayerGlyph.Mark -> Icons.Filled.Bookmark
    PlayerGlyph.Chapters -> Icons.Filled.List
    PlayerGlyph.Scale -> Icons.Filled.Fullscreen
    PlayerGlyph.Decoder -> Icons.Filled.Memory
    PlayerGlyph.Ambience -> Icons.Filled.Lightbulb
    PlayerGlyph.VideoFilters -> Icons.Filled.Tune
    PlayerGlyph.Pip -> Icons.Filled.PictureInPictureAlt
    PlayerGlyph.Screenshot -> Icons.Filled.CameraAlt
    PlayerGlyph.BackgroundPlay -> Icons.Filled.PlayCircle
    PlayerGlyph.Loop -> Icons.Filled.Repeat
    PlayerGlyph.Shuffle -> Icons.Filled.Shuffle
    PlayerGlyph.SleepTimer -> Icons.Filled.Bedtime
    PlayerGlyph.Rotate -> Icons.Filled.ScreenRotation
    PlayerGlyph.Mirror -> Icons.Filled.Flip
    PlayerGlyph.VideoInfo -> Icons.Filled.Info
}

// 播放器图标默认尺寸，控件布局统一引用
internal val PlayerIconDefaultSize = 24.dp
