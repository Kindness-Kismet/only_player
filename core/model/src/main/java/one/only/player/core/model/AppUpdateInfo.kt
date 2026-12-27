package one.only.player.core.model

import kotlinx.serialization.Serializable

@Serializable
data class AppUpdateInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val releaseNotes: String,
    val downloadAsset: AppUpdateAsset? = null,
)

@Serializable
data class AppUpdateAsset(
    val id: Long,
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256: String,
    val abi: String,
)
