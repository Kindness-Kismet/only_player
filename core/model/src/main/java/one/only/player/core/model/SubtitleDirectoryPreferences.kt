package one.only.player.core.model

import kotlinx.serialization.Serializable

@Serializable
data class SubtitleDirectoryPreferences(
    val uri: String? = null,
    val name: String = "",
    val shouldOpenFromDirectory: Boolean = true,
    val shouldMatchFileNames: Boolean = true,
    val shouldSaveOnlineSubtitles: Boolean = false,
)

data class SubtitleDirectoryStatus(
    val canRead: Boolean,
    val canWrite: Boolean,
)
