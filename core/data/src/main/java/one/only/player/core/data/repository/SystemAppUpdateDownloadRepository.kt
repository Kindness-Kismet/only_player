package one.only.player.core.data.repository

import android.app.DownloadManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.datastore.datasource.AppUpdateDownloadDataSource
import one.only.player.core.model.AppUpdateDownloadFailure
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.model.AppUpdateInfo

@Singleton
class SystemAppUpdateDownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataSource: AppUpdateDownloadDataSource,
    private val validator: AppUpdatePackageValidator,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
    @ApplicationScope private val scope: CoroutineScope,
) : AppUpdateDownloadRepository {
    private val downloadManager = context.getSystemService(DownloadManager::class.java)
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow(AppUpdateDownloadState())
    override val state = mutableState.asStateFlow()
    private var monitorJob: Job? = null

    private val restoration = scope.async(ioDispatcher) {
        try {
            mutex.withLock {
                mutableState.value = dataSource.state.first()
                removeOrphanFilesLocked()
                refreshLocked()
                startMonitoringLocked()
            }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            Logger.error(TAG, "Failed to restore update download", exception)
            mutableState.value = mutableState.value.copy(status = AppUpdateDownloadStatus.FAILED, failure = AppUpdateDownloadFailure.STORAGE)
        }
    }

    override suspend fun startDownload(info: AppUpdateInfo, replaceReady: AppUpdateInfo?): Boolean = withContext(ioDispatcher) {
        try {
            restoration.await()
            mutex.withLock {
                val current = state.value
                if (current.isBusy) return@withLock false
                // 仅在用户确认下载另一个包时替换弹窗对应的已校验包。
                if (current.isReadyToInstall && (current.info != replaceReady || current.matchesPackage(info))) return@withLock false
                val asset = info.downloadAsset ?: throw AppUpdatePackageException(AppUpdateDownloadFailure.MISSING_ASSET, "No compatible update asset")
                require(asset.id > 0L && asset.sizeBytes > 0L && asset.sha256.matches(Regex("[a-f0-9]{64}"))) { "Invalid update asset metadata" }
                val uri = Uri.parse(asset.downloadUrl)
                val isDebugLoopback = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 &&
                    uri.scheme == "http" &&
                    uri.host == "127.0.0.1"
                require(uri.scheme == "https" || isDebugLoopback) { "Update download requires HTTPS" }
                cleanupLocked()
                val directory = externalDirectory()
                if (!directory.exists() && !directory.mkdirs()) throw IOException("Cannot create update download directory")
                if (StatFs(directory.path).availableBytes < asset.sizeBytes) {
                    throw AppUpdatePackageException(AppUpdateDownloadFailure.STORAGE, "Insufficient update download storage")
                }
                // 先保存目标，再提交系统任务；进程在保存 ID 前退出时可按目标路径找回。
                persistLocked(AppUpdateDownloadState(info = info, status = AppUpdateDownloadStatus.DOWNLOADING, shouldRequestInstallation = true))
                val request = DownloadManager.Request(uri)
                    .setTitle("Only Player ${info.latestVersion}")
                    .setMimeType("application/octet-stream")
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(false)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN)
                    .setDestinationInExternalFilesDir(context, EXTERNAL_DIRECTORY, stagingFile(info).name)
                val id = downloadManager.enqueue(request)
                mutableState.value = state.value.copy(downloadId = id)
                persistLocked(state.value)
                startMonitoringLocked()
                true
            }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            Logger.error(TAG, "Failed to start update download", exception)
            mutex.withLock { failLocked(exception, info) }
            false
        }
    }

    override suspend fun refresh(shouldClearFailure: Boolean) = withContext(ioDispatcher) {
        try {
            restoration.await()
            mutex.withLock {
                refreshLocked()
                if (shouldClearFailure && state.value.status == AppUpdateDownloadStatus.FAILED) {
                    persistLocked(AppUpdateDownloadState())
                }
            }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            Logger.error(TAG, "Failed to refresh update download", exception)
            mutex.withLock { failLocked(exception) }
        }
    }

    override suspend fun prepareInstallation(): File? = withContext(ioDispatcher) {
        try {
            restoration.await()
            mutex.withLock {
                refreshLocked()
                val current = state.value
                if (!current.isReadyToInstall) return@withLock null
                val info = current.info ?: return@withLock null
                persistLocked(current.copy(status = AppUpdateDownloadStatus.VERIFYING))
                val file = installationFile(info)
                val versionCode = validator.validate(file, info)
                persistLocked(current.copy(installationVersionCode = versionCode))
                file
            }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            Logger.error(TAG, "Failed to prepare update installation", exception)
            mutex.withLock { failLocked(exception) }
            null
        }
    }

    override suspend fun acknowledgeInstallationRequest() = withContext(ioDispatcher) {
        restoration.await()
        mutex.withLock {
            if (state.value.info != null) persistLocked(state.value.copy(shouldRequestInstallation = false))
        }
    }

    override suspend fun cancelDownload(expectedDownloadId: Long?) = withContext(ioDispatcher) {
        restoration.await()
        mutex.withLock {
            val current = state.value
            if (expectedDownloadId != null && (current.status != AppUpdateDownloadStatus.DOWNLOADING || current.downloadId != expectedDownloadId)) {
                return@withLock
            }
            try {
                cleanupLocked()
                persistLocked(AppUpdateDownloadState())
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                Logger.error(TAG, "Failed to cancel update download", exception)
                failLocked(exception)
            }
        }
    }

    private fun startMonitoringLocked() {
        if (state.value.status != AppUpdateDownloadStatus.DOWNLOADING) return
        monitorJob?.cancel()
        monitorJob = scope.launch(ioDispatcher) {
            while (isActive && state.value.status == AppUpdateDownloadStatus.DOWNLOADING) {
                delay(1_000L)
                refresh()
            }
        }
    }

    private suspend fun refreshLocked() {
        val current = state.value
        val info = current.info ?: return
        if (isInstalled(current)) {
            cleanupLocked()
            persistLocked(AppUpdateDownloadState())
            return
        }
        when (current.status) {
            AppUpdateDownloadStatus.IDLE -> Unit
            AppUpdateDownloadStatus.FAILED -> cleanupLocked()
            AppUpdateDownloadStatus.READY_TO_INSTALL -> {
                if (!installationFile(info).isFile) throw AppUpdatePackageException(AppUpdateDownloadFailure.VERIFICATION, "Update installation file is missing")
                cleanupStagingLocked(info)
            }
            AppUpdateDownloadStatus.VERIFYING -> completeDownloadLocked(info)
            AppUpdateDownloadStatus.DOWNLOADING -> refreshSystemDownloadLocked(info)
        }
    }

    private suspend fun refreshSystemDownloadLocked(info: AppUpdateInfo) {
        var id = state.value.downloadId
        if (id < 0L) {
            id = findSubmittedDownload(info)
            if (id < 0L) throw AppUpdatePackageException(AppUpdateDownloadFailure.DOWNLOAD, "Update download task is missing")
            persistLocked(state.value.copy(downloadId = id))
        }
        downloadManager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (!cursor.moveToFirst()) throw AppUpdatePackageException(AppUpdateDownloadFailure.DOWNLOAD, "Update download task was removed")
            when (val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> completeDownloadLocked(info)
                DownloadManager.STATUS_FAILED -> {
                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    val failure = if (reason == DownloadManager.ERROR_INSUFFICIENT_SPACE) AppUpdateDownloadFailure.STORAGE else AppUpdateDownloadFailure.DOWNLOAD
                    throw AppUpdatePackageException(failure, "Update download failed: reason=$reason")
                }
                DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED -> {
                    val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)).coerceAtLeast(0L)
                    mutableState.value = state.value.copy(downloadedBytes = downloaded)
                }
                else -> error("Unexpected update download status: $status")
            }
        }
    }

    private fun findSubmittedDownload(info: AppUpdateInfo): Long {
        val destination = Uri.fromFile(stagingFile(info)).toString()
        downloadManager.query(DownloadManager.Query()).use { cursor ->
            while (cursor.moveToNext()) {
                val localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                val source = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
                if (localUri == destination && source == info.downloadAsset?.downloadUrl) {
                    return cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                }
            }
        }
        return -1L
    }

    private suspend fun completeDownloadLocked(info: AppUpdateInfo) {
        persistLocked(state.value.copy(status = AppUpdateDownloadStatus.VERIFYING))
        val directory = internalDirectory()
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Cannot create update installation directory")
        val destination = installationFile(info)
        val versionCode = if (!destination.isFile) {
            val source = stagingFile(info)
            if (StatFs(directory.path).availableBytes < (info.downloadAsset?.sizeBytes ?: 0L)) {
                throw AppUpdatePackageException(AppUpdateDownloadFailure.STORAGE, "Insufficient update verification storage")
            }
            val temporary = File(directory, "${destination.name}.part")
            source.inputStream().use { input -> temporary.outputStream().use { input.copyTo(it) } }
            val verifiedVersionCode = validator.validate(temporary, info)
            if (!temporary.renameTo(destination)) throw IOException("Cannot publish verified update package")
            verifiedVersionCode
        } else {
            validator.validate(destination, info)
        }
        // 可安装状态先持久化，再移除系统暂存任务，避免恢复时丢失已校验包。
        persistLocked(state.value.copy(status = AppUpdateDownloadStatus.READY_TO_INSTALL, installationVersionCode = versionCode))
        cleanupStagingLocked(info)
        Logger.info(TAG, "Verified update package: version=${info.latestVersion} asset=${info.downloadAsset?.id}")
    }

    private suspend fun cleanupStagingLocked(info: AppUpdateInfo) {
        try {
            val id = state.value.downloadId
            if (id >= 0L) downloadManager.remove(id)
            deleteOwnedFile(stagingFile(info))
            if (id >= 0L) persistLocked(state.value.copy(downloadId = -1L))
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            Logger.error(TAG, "Failed to remove verified update staging download", exception)
        }
    }

    private fun isInstalled(current: AppUpdateDownloadState): Boolean {
        if (current.installationVersionCode <= 0L) return false
        val installed = context.packageManager.getPackageInfo(context.packageName, 0)
        return installed.longVersionCode > current.installationVersionCode ||
            (installed.longVersionCode == current.installationVersionCode && installed.versionName == current.info?.latestVersion)
    }

    private suspend fun persistLocked(next: AppUpdateDownloadState) {
        dataSource.save(next)
        mutableState.value = next
    }

    private suspend fun failLocked(exception: Exception, info: AppUpdateInfo? = state.value.info) {
        try {
            cleanupLocked()
        } catch (cleanupException: Exception) {
            Logger.error(TAG, "Failed to clean update download files", cleanupException)
        }
        val failed = AppUpdateDownloadState(
            info = info,
            status = AppUpdateDownloadStatus.FAILED,
            failure = (exception as? AppUpdatePackageException)?.failure ?: AppUpdateDownloadFailure.STORAGE,
        )
        mutableState.value = failed
        try {
            dataSource.save(failed)
        } catch (storageException: Exception) {
            Logger.error(TAG, "Failed to persist update download failure", storageException)
        }
    }

    private fun cleanupLocked() {
        val current = state.value
        if (current.downloadId >= 0L) downloadManager.remove(current.downloadId)
        val info = current.info
        if (info?.downloadAsset != null) {
            deleteOwnedFile(stagingFile(info))
            val file = installationFile(info)
            deleteOwnedFile(file)
            deleteOwnedFile(File(file.parentFile, "${file.name}.part"))
        }
    }

    private fun removeOrphanFilesLocked() {
        val info = state.value.info
        val retainedNames = if (info?.downloadAsset != null) {
            val installationName = installationFile(info).name
            setOf(stagingFile(info).name, installationName, "$installationName.part")
        } else {
            emptySet()
        }
        listOf(internalDirectory(), context.getExternalFilesDir(EXTERNAL_DIRECTORY)).filterNotNull().forEach { directory ->
            directory.listFiles()?.filter { it.name !in retainedNames && it.name.matches(OWNED_FILE_NAME) }?.forEach(::deleteOwnedFile)
        }
    }

    private fun deleteOwnedFile(file: File) {
        if (file.exists() && !file.delete()) throw IOException("Cannot delete update file: ${file.name}")
    }

    private fun internalDirectory() = File(context.filesDir, "updates")

    private fun externalDirectory(): File = context.getExternalFilesDir(EXTERNAL_DIRECTORY)
        ?: throw IOException("Update download storage is unavailable")

    private fun stagingFile(info: AppUpdateInfo) = File(externalDirectory(), "${fileStem(info)}.download")

    private fun installationFile(info: AppUpdateInfo) = File(internalDirectory(), "${fileStem(info)}.apk")

    private fun fileStem(info: AppUpdateInfo): String {
        val asset = requireNotNull(info.downloadAsset)
        require(asset.id > 0L && asset.sha256.matches(Regex("[a-f0-9]{64}"))) { "Invalid update file identity" }
        return "update-${asset.id}-${asset.sha256}"
    }

    private companion object {
        const val TAG = "AppUpdateDownload"
        const val EXTERNAL_DIRECTORY = "updates"
        val OWNED_FILE_NAME = Regex("update-[0-9]+-[a-f0-9]{64}\\.(download|apk|apk\\.part)")
    }
}
