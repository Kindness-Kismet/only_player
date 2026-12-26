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
