package one.only.player.core.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.isSubtitleExtension
import one.only.player.core.common.extensions.matchesSubtitleBase
import one.only.player.core.model.SubtitleDirectoryStatus

class LocalSubtitleDirectoryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : SubtitleDirectoryRepository {
    private val writeMutex = Mutex()

    override suspend fun selectDirectory(uri: Uri) = accessDirectory {
        require(DocumentsContract.isTreeUri(uri)) { "Subtitle directory must be a document tree" }
        val resolver = context.contentResolver
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val root = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
        val name = resolver.query(root, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: throw IOException("Unable to access subtitle directory")
        preferencesRepository.updatePlayerPreferences {
            it.copy(subtitleDirectory = it.subtitleDirectory.copy(uri = uri.toString(), name = name))
        }
    }

    override suspend fun status(): SubtitleDirectoryStatus = withContext(ioDispatcher) {
        currentCoroutineContext().ensureActive()
        val uri = directoryUri() ?: return@withContext SubtitleDirectoryStatus(false, false)
        try {
            val permission = context.contentResolver.persistedUriPermissions.find { it.uri == uri }
            val root = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            val flags = context.contentResolver.query(root, arrayOf(DocumentsContract.Document.COLUMN_FLAGS), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else null
            }
            SubtitleDirectoryStatus(
                canRead = permission?.isReadPermission == true && flags != null,
                canWrite = permission?.isWritePermission == true && flags != null && flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE != 0,
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Logger.error(TAG, "Unable to inspect subtitle directory", exception)
            SubtitleDirectoryStatus(false, false)
        }
    }

    override suspend fun findMatchingSubtitles(videoName: String): List<Uri> = accessDirectory {
        val preferences = preferencesRepository.playerPreferences.value.subtitleDirectory
        val tree = directoryUri()?.takeIf { preferences.shouldMatchFileNames } ?: return@accessDirectory emptyList()
        val baseName = videoName.substringBeforeLast('.', videoName)
        listChildren(tree).filter { it.name.substringAfterLast('.', "").isSubtitleExtension() && it.name.matchesSubtitleBase(baseName) }.map { it.uri }
    }

    override suspend fun save(
        source: Uri,
        filename: String,
        conflict: SubtitleFileConflict,
    ): SubtitleDirectorySaveResult = writeMutex.withLock {
        accessDirectory {
            val tree = directoryUri() ?: throw IOException("Subtitle directory is not configured")
            val files = listChildren(tree)
            val existing = files.find { it.name.equals(filename, ignoreCase = true) }
            if (existing != null && conflict == SubtitleFileConflict.ASK) return@accessDirectory SubtitleDirectorySaveResult.AlreadyExists
            val staged = File.createTempFile("subtitle-export-", ".tmp", context.cacheDir)
            try {
                // 先读完源文件再写入，URI 别名指向同一文件时原内容保持完整。
                context.contentResolver.openInputStream(source)?.use { input ->
                    staged.outputStream().use { copySubtitle(input, it) }
                } ?: throw IOException("Unable to open subtitle source")
                require(staged.length() > 0L) { "Subtitle source is empty" }
                writeSubtitle(tree, filename, staged, files, existing, conflict)
                SubtitleDirectorySaveResult.Saved
            } finally {
                staged.delete()
            }
        }
    }

    private suspend fun writeSubtitle(
        tree: Uri,
        filename: String,
        staged: File,
        files: List<SubtitleDocument>,
        existing: SubtitleDocument?,
        conflict: SubtitleFileConflict,
    ) {
        val shouldReplace = existing != null && conflict == SubtitleFileConflict.REPLACE
        val destinationName = if (existing != null && conflict == SubtitleFileConflict.KEEP_BOTH) uniqueName(filename, files.map { it.name }) else filename
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val destination = if (existing != null && shouldReplace) {
            existing.uri
        } else {
            DocumentsContract.createDocument(context.contentResolver, root, "application/octet-stream", destinationName)
                ?: throw IOException("Unable to create subtitle file")
        }
        try {
            staged.inputStream().use { input ->
                context.contentResolver.openOutputStream(destination, "wt")?.use { copySubtitle(input, it) }
                    ?: throw IOException("Unable to write subtitle file")
            }
        } catch (exception: Exception) {
            if (!shouldReplace) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, destination) }
                    .onFailure { Logger.error(TAG, "Unable to clean up incomplete subtitle export", it) }
            }
            throw exception
        }
    }

    private suspend fun copySubtitle(
        input: InputStream,
        output: OutputStream,
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = input.read(buffer)
            if (count < 0) return
            output.write(buffer, 0, count)
        }
    }

    private suspend fun <T> accessDirectory(action: suspend () -> T): T = withContext(ioDispatcher) {
        try {
            action()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Logger.error(TAG, "Subtitle directory operation failed", exception)
            throw exception
        }
    }

    private fun directoryUri(): Uri? = preferencesRepository.playerPreferences.value.subtitleDirectory.uri?.let(Uri::parse)

    private fun listChildren(tree: Uri): List<SubtitleDocument> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(SubtitleDocument(cursor.getString(1), DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))))
                }
            }
        } ?: throw IOException("Unable to list subtitle directory")
    }

    private fun uniqueName(
        filename: String,
        names: List<String>,
    ): String {
        val base = filename.substringBeforeLast('.', filename)
        val extension = filename.substringAfterLast('.', "")
        var index = 2
        var candidate: String
        do {
            candidate = "$base ($index).$extension"
            index++
        } while (names.any { it.equals(candidate, ignoreCase = true) })
        return candidate
    }

    private data class SubtitleDocument(
        val name: String,
        val uri: Uri,
    )

    private companion object {
        const val TAG = "LocalSubtitleDirectoryRepository"
    }
}
