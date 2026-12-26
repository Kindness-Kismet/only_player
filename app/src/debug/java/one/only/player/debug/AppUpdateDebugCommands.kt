package one.only.player.debug

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import one.only.player.MainActivity
import one.only.player.core.data.repository.AppUpdateChecker
import one.only.player.core.data.repository.AppUpdateDownloadRepository
import one.only.player.core.data.repository.AppUpdateResult
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.AppUpdateAsset
import one.only.player.core.model.AppUpdateInfo
import one.only.player.update.AppUpdateInstaller

internal val UPDATE_METHODS = setOf("update.check", "update.state", "update.download", "update.cancel", "update.install")

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface AppUpdateDebugEntryPoint {
    fun checker(): AppUpdateChecker
    fun downloads(): AppUpdateDownloadRepository
    fun preferences(): PreferencesRepository
}

internal fun Context.runAppUpdateCommand(method: String, extras: Bundle?): Bundle = try {
    val entry = EntryPointAccessors.fromApplication(applicationContext, AppUpdateDebugEntryPoint::class.java)
    val repository = entry.downloads()
    runBlocking {
        when (method) {
            "update.check" -> {
                val currentVersion = extras?.getString("version") ?: packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
                when (val result = entry.checker().checkForUpdate(currentVersion, entry.preferences().applicationPreferences.value.updateChannel)) {
                    AppUpdateResult.Failed -> error("Update check failed")
                    AppUpdateResult.UpToDate -> debugResult(true, "Application is up to date", method)
                    is AppUpdateResult.Available -> debugResult(true, "Update is available", method).apply {
                        putString("version", result.info.latestVersion)
                        putString("download_url", result.info.downloadAsset?.downloadUrl)
                        putString("sha256", result.info.downloadAsset?.sha256)
                        putLong("size_bytes", result.info.downloadAsset?.sizeBytes ?: 0L)
                        putString("abi", result.info.downloadAsset?.abi)
                    }
                }
            }
            "update.state", "update.cancel", "update.install" -> {
                if (method == "update.cancel") repository.cancelDownload() else repository.refresh()
                if (method == "update.install") {
                    check(repository.state.value.isReadyToInstall) { "No verified update is ready to install" }
                    startActivity(
                        Intent(this@runAppUpdateCommand, MainActivity::class.java)
                            .setAction(AppUpdateInstaller.ACTION_INSTALL_UPDATE)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                }
                repository.debugState(method)
            }
            "update.download" -> {
                val fixtureExtras = extras ?: Bundle.EMPTY
                val fixtureUrl = fixtureExtras.getString("download_url")?.let { Uri.decode(it) }
                val info = if (fixtureUrl != null) {
                    val uri = Uri.parse(fixtureUrl)
                    require(uri.scheme == "http" && uri.host == "127.0.0.1") { "Debug update fixture must use HTTP loopback" }
                    val version = requireNotNull(fixtureExtras.getString("version")) { "Fixture version is required" }
                    val sha256 = requireNotNull(fixtureExtras.getString("sha256")) { "Fixture SHA-256 is required" }
                    val size = fixtureExtras.getLong("size_bytes")
                    require(size > 0L && sha256.matches(Regex("[a-f0-9]{64}"))) { "Invalid fixture size or SHA-256" }
                    AppUpdateInfo(
                        latestVersion = version,
                        releaseUrl = "https://github.com/Kindness-Kismet/only_player/releases",
                        releaseNotes = "Debug update fixture",
                        downloadAsset = AppUpdateAsset(1L, "debug-update.apk", fixtureUrl, size, sha256, fixtureExtras.getString("abi") ?: Build.SUPPORTED_ABIS.first()),
                    )
                } else {
                    val currentVersion = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
                    val result = entry.checker().checkForUpdate(currentVersion, entry.preferences().applicationPreferences.value.updateChannel)
                    (result as? AppUpdateResult.Available)?.info ?: error("No update is available")
                }
                val started = repository.startDownload(info)
                repository.debugState(method).apply { putBoolean("started", started) }
            }
            else -> error("Unknown update command: $method")
        }
    }
} catch (exception: Exception) {
    debugResult(false, exception.message ?: "Update command failed", method)
}

private fun AppUpdateDownloadRepository.debugState(method: String): Bundle {
    val current = state.value
    return debugResult(true, "Update state queried", method).apply {
        putString("status", current.status.name)
        putString("version", current.info?.latestVersion)
        putLong("download_id", current.downloadId)
        putLong("downloaded_bytes", current.downloadedBytes)
        putLong("installation_version_code", current.installationVersionCode)
        putBoolean("should_request_installation", current.shouldRequestInstallation)
        putString("failure", current.failure?.name)
    }
}
