package one.only.player.core.ui.designsystem

import androidx.compose.ui.graphics.vector.ImageVector
import one.only.player.core.model.AppEntry
import one.only.player.core.ui.R

val AppEntry.labelRes: Int
    get() = when (this) {
        AppEntry.PROFILE -> R.string.tab_profile
        AppEntry.LOCAL -> R.string.tab_local
        AppEntry.CLOUD -> R.string.tab_cloud
        AppEntry.FAVORITES -> R.string.tab_favorites
        AppEntry.HISTORY -> R.string.watch_history
        AppEntry.PLAYLISTS -> R.string.playlists
        AppEntry.SETTINGS -> R.string.settings
        AppEntry.SEARCH -> R.string.search
        AppEntry.RECYCLE_BIN -> R.string.recycle_bin
        AppEntry.OPEN_FILE -> R.string.home_open_file
        AppEntry.STREAM -> R.string.home_stream
        AppEntry.EQUALIZER -> R.string.home_equalizer
        AppEntry.VIEW_SETTINGS -> R.string.home_view_settings
        AppEntry.NAVIGATION -> R.string.customize_navigation
    }

val AppEntry.tabLabelRes: Int
    get() = when (this) {
        AppEntry.HISTORY -> R.string.tab_history
        AppEntry.PLAYLISTS -> R.string.tab_playlists
        else -> labelRes
    }

fun AppEntry.icon(isSelected: Boolean = false): ImageVector = when (this) {
    AppEntry.PROFILE -> if (isSelected) ProfileIcons.Filled else ProfileIcons.Line
    AppEntry.LOCAL -> if (isSelected) AppIcons.LocalFilled else AppIcons.LocalLine
    AppEntry.CLOUD -> if (isSelected) AppIcons.CloudFilled else AppIcons.CloudLine
    AppEntry.FAVORITES -> if (isSelected) AppIcons.FavoritesFilled else AppIcons.FavoritesLine
    AppEntry.HISTORY -> AppIcons.History
    AppEntry.PLAYLISTS -> AppIcons.PlaylistPlay
    AppEntry.SETTINGS -> AppIcons.SettingsLine
    AppEntry.SEARCH -> AppIcons.Search
    AppEntry.RECYCLE_BIN -> AppIcons.Delete
    AppEntry.OPEN_FILE -> AppIcons.FileOpen
    AppEntry.STREAM -> AppIcons.Link
    AppEntry.EQUALIZER -> AppIcons.Equalizer
    AppEntry.VIEW_SETTINGS -> AppIcons.ExtraSettings
    AppEntry.NAVIGATION -> AppIcons.BottomBarStyle
}
