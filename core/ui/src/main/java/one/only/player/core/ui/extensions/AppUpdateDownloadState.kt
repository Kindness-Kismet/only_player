package one.only.player.core.ui.extensions

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.AppUpdateDownloadFailure
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.ui.R

@StringRes
fun AppUpdateDownloadFailure.messageResource(): Int = when (this) {
    AppUpdateDownloadFailure.DOWNLOAD -> R.string.update_download_error
    AppUpdateDownloadFailure.STORAGE -> R.string.update_download_storage_error
    AppUpdateDownloadFailure.VERIFICATION -> R.string.update_download_verification_error
    AppUpdateDownloadFailure.INCOMPATIBLE -> R.string.update_download_incompatible_error
    AppUpdateDownloadFailure.MISSING_ASSET -> R.string.update_download_missing_asset
}

@Composable
fun AppUpdateDownloadState.statusText(): String = when (status) {
    AppUpdateDownloadStatus.IDLE -> ""
    AppUpdateDownloadStatus.DOWNLOADING -> {
        val size = info?.downloadAsset?.sizeBytes ?: 0L
        val progress = if (size > 0L) (downloadedBytes * 100L / size).coerceIn(0L, 100L).toInt() else 0
        stringResource(R.string.update_download_progress, progress)
    }
    AppUpdateDownloadStatus.VERIFYING -> stringResource(R.string.update_download_verifying)
    AppUpdateDownloadStatus.READY_TO_INSTALL -> stringResource(R.string.update_download_ready)
    AppUpdateDownloadStatus.FAILED -> stringResource(failure?.messageResource() ?: R.string.update_download_error)
}
