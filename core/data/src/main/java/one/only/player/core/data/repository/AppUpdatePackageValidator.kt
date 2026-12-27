package one.only.player.core.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import one.only.player.core.model.AppUpdateDownloadFailure
import one.only.player.core.model.AppUpdateInfo

internal class AppUpdatePackageException(
    val failure: AppUpdateDownloadFailure,
    message: String,
) : IOException(message)

class AppUpdatePackageValidator @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun validate(file: File, info: AppUpdateInfo): Long {
        val asset = info.downloadAsset ?: throw AppUpdatePackageException(
            AppUpdateDownloadFailure.MISSING_ASSET,
            "No compatible update asset",
        )
        if (!file.isFile || file.length() != asset.sizeBytes) {
            throw AppUpdatePackageException(AppUpdateDownloadFailure.VERIFICATION, "Update package size mismatch")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
        if (actualHash != asset.sha256) {
            throw AppUpdatePackageException(AppUpdateDownloadFailure.VERIFICATION, "Update package SHA-256 mismatch")
        }
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archive = context.packageManager.getPackageArchiveInfo(file.path, flags)
            ?: throw AppUpdatePackageException(AppUpdateDownloadFailure.VERIFICATION, "Cannot parse update package")
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        if (
            archive.packageName != context.packageName ||
            archive.versionName != info.latestVersion ||
            archive.longVersionCode < installed.longVersionCode ||
            (archive.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT ||
            asset.abi !in Build.SUPPORTED_ABIS
        ) {
            throw AppUpdatePackageException(AppUpdateDownloadFailure.INCOMPATIBLE, "Update package is incompatible with installed application")
        }
        val archiveSigning = archive.signingInfo
        val installedSigning = installed.signingInfo
        val installedSigners = installedSigning?.apkContentsSigners?.toSet().orEmpty()
        val compatibleSigners = if (installedSigning?.hasMultipleSigners() == true) {
            installedSigners == archiveSigning?.apkContentsSigners?.toSet()
        } else {
            installedSigners.isNotEmpty() && installedSigners.all { it in archiveSigning?.signingCertificateHistory.orEmpty() }
        }
        if (!compatibleSigners) {
            throw AppUpdatePackageException(AppUpdateDownloadFailure.INCOMPATIBLE, "Update package signing certificate mismatch")
        }
        ZipFile(file).use { zip ->
            val hasMatchingLibraries = zip.entries().asSequence().any { it.name.startsWith("lib/${asset.abi}/") && it.name.endsWith(".so") }
            if (!hasMatchingLibraries) {
                throw AppUpdatePackageException(AppUpdateDownloadFailure.INCOMPATIBLE, "Update package ABI mismatch")
            }
        }
        return archive.longVersionCode
    }
}
