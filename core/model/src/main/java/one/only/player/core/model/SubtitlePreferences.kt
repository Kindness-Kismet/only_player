package one.only.player.core.model

fun PlayerPreferences.withSubtitleLoadingFrom(preferences: PlayerPreferences): PlayerPreferences = copy(
    isSubtitleAutoLoadEnabled = preferences.isSubtitleAutoLoadEnabled,
    preferredSubtitleLanguage = preferences.preferredSubtitleLanguage,
    shouldRememberSubtitleTrack = preferences.shouldRememberSubtitleTrack,
    subtitleTextEncoding = preferences.subtitleTextEncoding,
    subtitleDirectory = preferences.subtitleDirectory,
)
