package one.only.player.core.data.repository

import java.io.File
import kotlinx.coroutines.flow.StateFlow
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateInfo

interface AppUpdateDownloadRepository {
    val state: StateFlow<AppUpdateDownloadState>

    suspend fun startDownload(info: AppUpdateInfo, replaceReady: AppUpdateInfo? = null): Boolean

    suspend fun refresh(shouldClearFailure: Boolean = false)

    suspend fun prepareInstallation(): File?

    suspend fun acknowledgeInstallationRequest()

    suspend fun cancelDownload(expectedDownloadId: Long? = null)
}
