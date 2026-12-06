package one.only.player.feature.player.subtitle

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.getFilenameFromUri
import one.only.player.core.common.extensions.isSubtitleExtension

class SubtitleExportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val onlineSubtitleRepository: OnlineSubtitleRepository,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun prepareExport(uri: Uri): SubtitleExportSource = withContext(ioDispatcher) {
        try {
            val source = onlineSubtitleRepository.resolveSubtitle(uri)
            val filename = context.getFilenameFromUri(source)
            val extension = filename.substringAfterLast('.', "").lowercase()
            require(extension.isSubtitleExtension()) { "Unsupported subtitle export format" }
            val title = onlineSubtitleRepository.getMetadata(source)?.title?.takeIf { it.isNotBlank() } ?: filename
            val baseName = if (title.endsWith(".$extension", ignoreCase = true)) title.dropLast(extension.length + 1) else title
            val safeName = baseName.replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]"), "_").trim().trim('.').take(120).ifBlank { "subtitle" }
            context.contentResolver.openInputStream(source)?.use { input ->
                if (input.read() == -1) throw IOException("Subtitle source is empty")
            } ?: throw IOException("Unable to open subtitle source")
            SubtitleExportSource(uri = source, filename = "$safeName.$extension")
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Logger.error(TAG, "Failed to prepare subtitle export", exception)
            throw exception
        }
    }

    suspend fun exportSubtitle(source: Uri, destination: Uri) = withContext(ioDispatcher) {
        try {
            context.contentResolver.openInputStream(source)?.use { input ->
                context.contentResolver.openOutputStream(destination, "wt")?.use { output ->
                    input.copyTo(output)
                } ?: throw IOException("Unable to open subtitle destination")
            } ?: throw IOException("Unable to open subtitle source")
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Logger.error(TAG, "Failed to export subtitle", exception)
            throw exception
        }
    }

    private companion object {
        const val TAG = "SubtitleExportRepository"
    }
}

data class SubtitleExportSource(
    val uri: Uri,
    val filename: String,
)
