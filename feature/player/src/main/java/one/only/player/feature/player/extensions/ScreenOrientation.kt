package one.only.player.feature.player.extensions

import android.content.pm.ActivityInfo
import one.only.player.core.model.LastPlayerScreenOrientation
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.ScreenOrientation
import one.only.player.core.model.VideoLandscapeOrientation

fun PlayerPreferences.rememberedActivityOrientation(): Int? = lastPlayerScreenOrientation
    ?.takeIf { shouldRememberPlayerScreenOrientation }
    ?.toActivityOrientation(playbackLandscapeOrientation())

internal fun PlayerPreferences.playbackLandscapeOrientation(): VideoLandscapeOrientation = if (playerScreenOrientation == ScreenOrientation.VIDEO_ORIENTATION) videoLandscapeOrientation else VideoLandscapeOrientation.SENSOR

internal fun LastPlayerScreenOrientation.toActivityOrientation(
    landscapeOrientation: VideoLandscapeOrientation,
): Int = when (this) {
    LastPlayerScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    LastPlayerScreenOrientation.LANDSCAPE -> landscapeOrientation.toActivityOrientation()
}

internal fun VideoLandscapeOrientation.toActivityOrientation(): Int = when (this) {
    VideoLandscapeOrientation.SENSOR -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    VideoLandscapeOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    VideoLandscapeOrientation.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
}

fun ScreenOrientation.toActivityOrientation(videoOrientation: Int? = null): Int = when (this) {
    ScreenOrientation.AUTOMATIC -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
    ScreenOrientation.PORTRAIT_FIXED -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    ScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    ScreenOrientation.LANDSCAPE_REVERSE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
    ScreenOrientation.LANDSCAPE_AUTO -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    ScreenOrientation.VIDEO_ORIENTATION -> videoOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}
