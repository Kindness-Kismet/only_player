package one.only.player.core.model

import kotlinx.serialization.Serializable

@Serializable
data class AppUpdateDownloadState(
    val info: AppUpdateInfo? = null,
    val status: AppUpdateDownloadStatus = AppUpdateDownloadStatus.IDLE,
    val downloadId: Long = -1L,
    val downloadedBytes: Long = 0L,
    val installationVersionCode: Long = 0L,
    val shouldRequestInstallation: Boolean = false,
    val failure: AppUpdateDownloadFailure? = null,
) {
    fun matchesPackage(candidate: AppUpdateInfo): Boolean = info?.latestVersion == candidate.latestVersion &&
        info.downloadAsset?.id == candidate.downloadAsset?.id &&
        info.downloadAsset?.sha256 == candidate.downloadAsset?.sha256

    val progressPercent: Int
        get() {
            val size = info?.downloadAsset?.sizeBytes ?: return 0
            return if (size > 0L) (downloadedBytes * 100L / size).coerceIn(0L, 100L).toInt() else 0
        }

    val isBusy: Boolean
        get() = status == AppUpdateDownloadStatus.DOWNLOADING || status == AppUpdateDownloadStatus.VERIFYING

    val isReadyToInstall: Boolean
        get() = status == AppUpdateDownloadStatus.READY_TO_INSTALL
}

@Serializable
enum class AppUpdateDownloadStatus {
    IDLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    FAILED,
}

@Serializable
enum class AppUpdateDownloadFailure {
    DOWNLOAD,
    STORAGE,
    VERIFICATION,
    INCOMPATIBLE,
    MISSING_ASSET,
}
