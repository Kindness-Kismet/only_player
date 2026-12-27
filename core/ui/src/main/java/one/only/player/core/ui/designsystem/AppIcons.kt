package one.only.player.core.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import one.only.player.core.model.AppIconStyle

val LocalAppIconStyle = staticCompositionLocalOf { AppIconStyle.SOLAR_LINE_DUOTONE }

internal interface AppIconPack {
    val Add: ImageVector
    val Ambience: ImageVector
    val Appearance: ImageVector
    val ArrowBack: ImageVector
    val ArrowDownward: ImageVector
    val ArrowUpward: ImageVector
    val Audio: ImageVector
    val Background: ImageVector
    val BlurOn: ImageVector
    val Bookmark: ImageVector
    val BorderOuter: ImageVector
    val Bold: ImageVector
    val Brightness: ImageVector
    val Brush: ImageVector
    val BugReport: ImageVector
    val Caption: ImageVector
    val Cast: ImageVector
    val ChartLine: ImageVector
    val Check: ImageVector
    val CheckBox: ImageVector
    val CheckBoxOutline: ImageVector
    val Close: ImageVector
    val Code: ImageVector
    val Cloud: ImageVector
    val ColorFilter: ImageVector
    val Copy: ImageVector
    val DarkMode: ImageVector
    val DashBoard: ImageVector
    val Decoder: ImageVector
    val Delete: ImageVector
    val DeleteSweep: ImageVector
    val DeselectAll: ImageVector
    val DoubleTap: ImageVector
    val DriveFileMove: ImageVector
    val Drop: ImageVector
    val Edit: ImageVector
    val Equalizer: ImageVector
    val ExitApp: ImageVector
    val ExpandMore: ImageVector
    val Exposure: ImageVector
    val ExtraSettings: ImageVector
    val FileOpen: ImageVector
    val Focus: ImageVector
    val Folder: ImageVector
    val FolderFill: ImageVector
    val FolderOff: ImageVector
    val Font: ImageVector
    val FontSize: ImageVector
    val Frame: ImageVector
    val Gesture: ImageVector
    val Headset: ImageVector
    val HeadsetOff: ImageVector
    val HideSource: ImageVector
    val History: ImageVector
    val Image: ImageVector
    val Info: ImageVector
    val Language: ImageVector
    val Length: ImageVector
    val LibraryBooks: ImageVector
    val Link: ImageVector
    val Lock: ImageVector
    val Magic: ImageVector
    val Unlock: ImageVector
    val Loop: ImageVector
    val AbLoop: ImageVector
    val Menu: ImageVector
    val MoreVert: ImageVector
    val Movie: ImageVector
    val OpenInNew: ImageVector
    val Pan: ImageVector
    val Pause: ImageVector
    val Pinch: ImageVector
    val Pip: ImageVector
    val Play: ImageVector
    val Player: ImageVector
    val PlaylistPlay: ImageVector
    val Priority: ImageVector
    val Rainbow: ImageVector
    val Remove: ImageVector
    val Replay: ImageVector
    val Resume: ImageVector
    val Rotation: ImageVector
    val Save: ImageVector
    val Scale: ImageVector
    val Screenshot: ImageVector
    val Search: ImageVector
    val SelectAll: ImageVector
    val Sensitivity: ImageVector
    val Server: ImageVector
    val Settings: ImageVector
    val Share: ImageVector
    val Shadow: ImageVector
    val Shuffle: ImageVector
    val Size: ImageVector
    val SkipNext: ImageVector
    val SkipPrevious: ImageVector
    val SmartButton: ImageVector
    val Speed: ImageVector
    val Style: ImageVector
    val Subtitle: ImageVector
    val Support: ImageVector
    val SurroundSound: ImageVector
    val SwipeHorizontal: ImageVector
    val Tap: ImageVector
    val TextColor: ImageVector
    val Timer: ImageVector
    val Title: ImageVector
    val Transfer: ImageVector
    val Translate: ImageVector
    val Update: ImageVector
    val Video: ImageVector
    val VolumeUp: ImageVector
    val HomeLine: ImageVector
    val HomeFilled: ImageVector
    val CloudLine: ImageVector
    val CloudFilled: ImageVector
    val FavoritesLine: ImageVector
    val FavoritesFilled: ImageVector
    val SettingsLine: ImageVector
    val SettingsFilled: ImageVector
    val IconStyle: ImageVector
    val HomeReturn: ImageVector
    val TopBarStyle: ImageVector
    val BottomBarStyle: ImageVector
    val BlurSparkles: ImageVector
    val FolderPermission: ImageVector
    val BookmarkCheck: ImageVector
    val DimScreen: ImageVector
    val ClockStyle: ImageVector
    val BufferingStyle: ImageVector
    val LandscapeOrientation: ImageVector
    val PinRemember: ImageVector
    val FloatingWindowStyle: ImageVector
    val AutoPip: ImageVector
    val ColorHue: ImageVector
    val VolumePanel: ImageVector
    val VolumeLimit: ImageVector
    val SubtitleLoad: ImageVector
    val GlobalSearch: ImageVector
    val PreventScreenshot: ImageVector
    val Incognito: ImageVector
    val BackupExport: ImageVector
    val BackupRestore: ImageVector
    val AndroidDevice: ImageVector
    val VideoProcessing: ImageVector
}

/** 应用语义图标入口，随 LocalAppIconStyle 实时切换 Solar 双层线框与双色实心图标包。 */
object AppIcons {
    private val currentPack: AppIconPack
        @Composable get() = when (LocalAppIconStyle.current) {
            AppIconStyle.SOLAR_LINE_DUOTONE -> SolarLineDuotonePack
            AppIconStyle.SOLAR_BOLD_DUOTONE -> SolarBoldDuotonePack
        }

    val Add: ImageVector @Composable get() = currentPack.Add
    val Ambience: ImageVector @Composable get() = currentPack.Ambience
    val Appearance: ImageVector @Composable get() = currentPack.Appearance
    val ArrowBack: ImageVector @Composable get() = currentPack.ArrowBack
    val ArrowDownward: ImageVector @Composable get() = currentPack.ArrowDownward
    val ArrowUpward: ImageVector @Composable get() = currentPack.ArrowUpward
    val Audio: ImageVector @Composable get() = currentPack.Audio
    val Background: ImageVector @Composable get() = currentPack.Background
    val BlurOn: ImageVector @Composable get() = currentPack.BlurOn
    val Bookmark: ImageVector @Composable get() = currentPack.Bookmark
    val BorderOuter: ImageVector @Composable get() = currentPack.BorderOuter
    val Bold: ImageVector @Composable get() = currentPack.Bold
    val Brightness: ImageVector @Composable get() = currentPack.Brightness
    val Brush: ImageVector @Composable get() = currentPack.Brush
    val BugReport: ImageVector @Composable get() = currentPack.BugReport
    val Caption: ImageVector @Composable get() = currentPack.Caption
    val Cast: ImageVector @Composable get() = currentPack.Cast
    val ChartLine: ImageVector @Composable get() = currentPack.ChartLine
    val Check: ImageVector @Composable get() = currentPack.Check
    val CheckBox: ImageVector @Composable get() = currentPack.CheckBox
    val CheckBoxOutline: ImageVector @Composable get() = currentPack.CheckBoxOutline
    val Close: ImageVector @Composable get() = currentPack.Close
    val Code: ImageVector @Composable get() = currentPack.Code
    val Cloud: ImageVector @Composable get() = currentPack.Cloud
    val ColorFilter: ImageVector @Composable get() = currentPack.ColorFilter
    val Copy: ImageVector @Composable get() = currentPack.Copy
    val DarkMode: ImageVector @Composable get() = currentPack.DarkMode
    val DashBoard: ImageVector @Composable get() = currentPack.DashBoard
    val Decoder: ImageVector @Composable get() = currentPack.Decoder
    val Delete: ImageVector @Composable get() = currentPack.Delete
    val DeleteSweep: ImageVector @Composable get() = currentPack.DeleteSweep
    val DeselectAll: ImageVector @Composable get() = currentPack.DeselectAll
    val DoubleTap: ImageVector @Composable get() = currentPack.DoubleTap
    val DriveFileMove: ImageVector @Composable get() = currentPack.DriveFileMove
    val Drop: ImageVector @Composable get() = currentPack.Drop
    val Edit: ImageVector @Composable get() = currentPack.Edit
    val Equalizer: ImageVector @Composable get() = currentPack.Equalizer
    val ExitApp: ImageVector @Composable get() = currentPack.ExitApp
    val ExpandMore: ImageVector @Composable get() = currentPack.ExpandMore
    val Exposure: ImageVector @Composable get() = currentPack.Exposure
    val ExtraSettings: ImageVector @Composable get() = currentPack.ExtraSettings
    val FileOpen: ImageVector @Composable get() = currentPack.FileOpen
    val Focus: ImageVector @Composable get() = currentPack.Focus
    val Folder: ImageVector @Composable get() = currentPack.Folder
    val FolderFill: ImageVector @Composable get() = currentPack.FolderFill
    val FolderOff: ImageVector @Composable get() = currentPack.FolderOff
    val Font: ImageVector @Composable get() = currentPack.Font
    val FontSize: ImageVector @Composable get() = currentPack.FontSize
    val Frame: ImageVector @Composable get() = currentPack.Frame
    val Gesture: ImageVector @Composable get() = currentPack.Gesture
    val Headset: ImageVector @Composable get() = currentPack.Headset
    val HeadsetOff: ImageVector @Composable get() = currentPack.HeadsetOff
    val HideSource: ImageVector @Composable get() = currentPack.HideSource
    val History: ImageVector @Composable get() = currentPack.History
    val Image: ImageVector @Composable get() = currentPack.Image
    val Info: ImageVector @Composable get() = currentPack.Info
    val Language: ImageVector @Composable get() = currentPack.Language
    val Length: ImageVector @Composable get() = currentPack.Length
    val LibraryBooks: ImageVector @Composable get() = currentPack.LibraryBooks
    val Link: ImageVector @Composable get() = currentPack.Link
    val Lock: ImageVector @Composable get() = currentPack.Lock
    val Magic: ImageVector @Composable get() = currentPack.Magic
    val Unlock: ImageVector @Composable get() = currentPack.Unlock
    val Loop: ImageVector @Composable get() = currentPack.Loop
    val AbLoop: ImageVector @Composable get() = currentPack.AbLoop
    val Menu: ImageVector @Composable get() = currentPack.Menu
    val MoreVert: ImageVector @Composable get() = currentPack.MoreVert
    val Movie: ImageVector @Composable get() = currentPack.Movie
    val OpenInNew: ImageVector @Composable get() = currentPack.OpenInNew
    val Pan: ImageVector @Composable get() = currentPack.Pan
    val Pause: ImageVector @Composable get() = currentPack.Pause
    val Pinch: ImageVector @Composable get() = currentPack.Pinch
    val Pip: ImageVector @Composable get() = currentPack.Pip
    val Play: ImageVector @Composable get() = currentPack.Play
    val Player: ImageVector @Composable get() = currentPack.Player
    val PlaylistPlay: ImageVector @Composable get() = currentPack.PlaylistPlay
    val Priority: ImageVector @Composable get() = currentPack.Priority
    val Rainbow: ImageVector @Composable get() = currentPack.Rainbow
    val Remove: ImageVector @Composable get() = currentPack.Remove
    val Replay: ImageVector @Composable get() = currentPack.Replay
    val Resume: ImageVector @Composable get() = currentPack.Resume
    val Rotation: ImageVector @Composable get() = currentPack.Rotation
    val Save: ImageVector @Composable get() = currentPack.Save
    val Scale: ImageVector @Composable get() = currentPack.Scale
    val Screenshot: ImageVector @Composable get() = currentPack.Screenshot
    val Search: ImageVector @Composable get() = currentPack.Search
    val SelectAll: ImageVector @Composable get() = currentPack.SelectAll
    val Sensitivity: ImageVector @Composable get() = currentPack.Sensitivity
    val Server: ImageVector @Composable get() = currentPack.Server
    val Settings: ImageVector @Composable get() = currentPack.Settings
    val Share: ImageVector @Composable get() = currentPack.Share
    val Shadow: ImageVector @Composable get() = currentPack.Shadow
    val Shuffle: ImageVector @Composable get() = currentPack.Shuffle
    val Size: ImageVector @Composable get() = currentPack.Size
    val SkipNext: ImageVector @Composable get() = currentPack.SkipNext
    val SkipPrevious: ImageVector @Composable get() = currentPack.SkipPrevious
    val SmartButton: ImageVector @Composable get() = currentPack.SmartButton
    val Speed: ImageVector @Composable get() = currentPack.Speed
    val Style: ImageVector @Composable get() = currentPack.Style
    val Subtitle: ImageVector @Composable get() = currentPack.Subtitle
    val Support: ImageVector @Composable get() = currentPack.Support
    val SurroundSound: ImageVector @Composable get() = currentPack.SurroundSound
    val SwipeHorizontal: ImageVector @Composable get() = currentPack.SwipeHorizontal
    val Tap: ImageVector @Composable get() = currentPack.Tap
    val TextColor: ImageVector @Composable get() = currentPack.TextColor
    val Timer: ImageVector @Composable get() = currentPack.Timer
    val Title: ImageVector @Composable get() = currentPack.Title
    val Transfer: ImageVector @Composable get() = currentPack.Transfer
    val Translate: ImageVector @Composable get() = currentPack.Translate
    val Update: ImageVector @Composable get() = currentPack.Update
    val Video: ImageVector @Composable get() = currentPack.Video
    val VolumeUp: ImageVector @Composable get() = currentPack.VolumeUp
    val HomeLine: ImageVector @Composable get() = currentPack.HomeLine
    val HomeFilled: ImageVector @Composable get() = currentPack.HomeFilled
    val CloudLine: ImageVector @Composable get() = currentPack.CloudLine
    val CloudFilled: ImageVector @Composable get() = currentPack.CloudFilled
    val FavoritesLine: ImageVector @Composable get() = currentPack.FavoritesLine
    val FavoritesFilled: ImageVector @Composable get() = currentPack.FavoritesFilled
    val SettingsLine: ImageVector @Composable get() = currentPack.SettingsLine
    val SettingsFilled: ImageVector @Composable get() = currentPack.SettingsFilled
    val IconStyle: ImageVector @Composable get() = currentPack.IconStyle
    val HomeReturn: ImageVector @Composable get() = currentPack.HomeReturn
    val TopBarStyle: ImageVector @Composable get() = currentPack.TopBarStyle
    val BottomBarStyle: ImageVector @Composable get() = currentPack.BottomBarStyle
    val BlurSparkles: ImageVector @Composable get() = currentPack.BlurSparkles
    val FolderPermission: ImageVector @Composable get() = currentPack.FolderPermission
    val BookmarkCheck: ImageVector @Composable get() = currentPack.BookmarkCheck
    val DimScreen: ImageVector @Composable get() = currentPack.DimScreen
    val ClockStyle: ImageVector @Composable get() = currentPack.ClockStyle
    val BufferingStyle: ImageVector @Composable get() = currentPack.BufferingStyle
    val LandscapeOrientation: ImageVector @Composable get() = currentPack.LandscapeOrientation
    val PinRemember: ImageVector @Composable get() = currentPack.PinRemember
    val FloatingWindowStyle: ImageVector @Composable get() = currentPack.FloatingWindowStyle
    val AutoPip: ImageVector @Composable get() = currentPack.AutoPip
    val ColorHue: ImageVector @Composable get() = currentPack.ColorHue
    val VolumePanel: ImageVector @Composable get() = currentPack.VolumePanel
    val VolumeLimit: ImageVector @Composable get() = currentPack.VolumeLimit
    val SubtitleLoad: ImageVector @Composable get() = currentPack.SubtitleLoad
    val GlobalSearch: ImageVector @Composable get() = currentPack.GlobalSearch
    val PreventScreenshot: ImageVector @Composable get() = currentPack.PreventScreenshot
    val Incognito: ImageVector @Composable get() = currentPack.Incognito
    val BackupExport: ImageVector @Composable get() = currentPack.BackupExport
    val BackupRestore: ImageVector @Composable get() = currentPack.BackupRestore
    val AndroidDevice: ImageVector @Composable get() = currentPack.AndroidDevice
    val VideoProcessing: ImageVector @Composable get() = currentPack.VideoProcessing
}
