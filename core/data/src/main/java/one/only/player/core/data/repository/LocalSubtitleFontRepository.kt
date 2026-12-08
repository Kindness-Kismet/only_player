package one.only.player.core.data.repository

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.common.extensions.externalSubtitleFontDir
import one.only.player.core.common.extensions.externalSubtitleFontFilesDir
import one.only.player.core.data.model.ExternalSubtitleFontMeta
import one.only.player.core.model.SubtitleFontInfo
import one.only.player.core.model.SubtitleFontLibrary

class LocalSubtitleFontRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
    private val subtitleFontFileValidator: SubtitleFontFileValidator,
) : SubtitleFontRepository {
    private val writeMutex = Mutex()
    private val stateInternal = MutableStateFlow(ExternalSubtitleFontState())
    private val sourceInternal = MutableStateFlow<ExternalSubtitleFontSource?>(null)
    private val libraryInternal = MutableStateFlow(SubtitleFontLibrary())
    private val metaFile get() = AtomicFile(File(context.externalSubtitleFontDir, "library.json"))
    private var hasLoadedLibrary = false

    override val state = stateInternal.asStateFlow()
    override val source = sourceInternal.asStateFlow()
    override val library = libraryInternal.asStateFlow()

    init {
        applicationScope.launch {
            try {
                accessLibrary { }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to load subtitle font library", exception)
            }
        }
    }

    override suspend fun importFonts(uris: List<Uri>) = accessLibrary {
        importFontsLocked(uris.distinct())
    }

    override suspend fun importDirectory(uri: Uri) = accessLibrary {
        require(DocumentsContract.isTreeUri(uri)) { "Subtitle font directory must be a document tree" }
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
        val fonts = context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            buildList<Uri> {
                while (cursor.moveToNext()) {
                    if (cursor.getString(1).substringAfterLast('.', "").lowercase() !in SUPPORTED_EXTENSIONS) continue
                    add(DocumentsContract.buildDocumentUriUsingTree(uri, cursor.getString(0)))
                }
            }
        } ?: throw IOException("Unable to read subtitle font directory")
        importFontsLocked(fonts)
    }

    override suspend fun selectFont(id: String?) = accessLibrary {
        require(id == null || libraryInternal.value.fonts.any { it.id == id }) { "Subtitle font is unavailable" }
        saveLibrary(libraryInternal.value.copy(selectedId = id))
    }

    override suspend fun removeFont(id: String) = accessLibrary {
        val current = libraryInternal.value
        val target = current.fonts.find { it.id == id } ?: return@accessLibrary
        saveLibrary(
            current.copy(
                fonts = current.fonts - target,
                selectedId = current.selectedId.takeUnless { it == id },
            ),
        )
        deleteFontFile(target.id)
    }

    override suspend fun clearFont() = accessLibrary {
        val fonts = libraryInternal.value.fonts
        saveLibrary(SubtitleFontLibrary())
        fonts.forEach { deleteFontFile(it.id) }
    }

    private suspend fun accessLibrary(action: suspend () -> Unit) {
        writeMutex.withLock {
            withContext(ioDispatcher) {
                try {
                    if (!hasLoadedLibrary) loadLibrary()
                    action()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    Logger.error(TAG, "Subtitle font library operation failed", exception)
                    throw exception
                }
            }
        }
    }

    private fun loadLibrary() {
        val stored = if (metaFile.baseFile.exists()) {
            val document = Json.parseToJsonElement(metaFile.openRead().use { it.readBytes().decodeToString() }).jsonObject
            ExternalSubtitleFontMeta(
                fonts = document.getValue("fonts").jsonArray.map { element ->
                    val font = element.jsonObject
                    SubtitleFontInfo(font.getValue("id").jsonPrimitive.content, font.getValue("name").jsonPrimitive.content)
                },
                selectedId = document["selectedId"]?.jsonPrimitive?.contentOrNull,
            )
        } else {
            ExternalSubtitleFontMeta()
        }
        val available = stored.fonts.filter { font ->
            FONT_ID_PATTERN.matches(font.id) && File(context.externalSubtitleFontFilesDir, font.id).isFile
        }
        publishLibrary(SubtitleFontLibrary(available, stored.selectedId?.takeIf { id -> available.any { it.id == id } }))
        hasLoadedLibrary = true
    }

    private suspend fun importFontsLocked(uris: List<Uri>) {
        require(uris.isNotEmpty()) { "No subtitle fonts selected" }
        val current = libraryInternal.value
        val imported = current.fonts.associateByTo(linkedMapOf()) { it.id }
        var selectedId = current.selectedId
        var supportedCount = 0
        context.externalSubtitleFontFilesDir.mkdirs()
        val createdFiles = mutableListOf<File>()
        try {
            for (uri in uris) {
                currentCoroutineContext().ensureActive()
                val name = resolveDisplayName(uri)
                val extension = name.substringAfterLast('.', "").lowercase()
                if (extension !in SUPPORTED_EXTENSIONS) continue
                val temporary = File.createTempFile("font-", ".tmp", context.externalSubtitleFontDir)
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        temporary.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var size = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                size += count
                                require(size <= MAX_FONT_BYTES) { "Subtitle font exceeds the size limit" }
                                output.write(buffer, 0, count)
                            }
                        }
                    } ?: throw IOException("Unable to read subtitle font")
                    subtitleFontFileValidator.validate(temporary)
                    val digest = MessageDigest.getInstance("SHA-256")
                    temporary.inputStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                        }
                    }
                    val hash = digest.digest().joinToString("") { "%02x".format(it) }
                    val id = imported.keys.firstOrNull { it.substringBeforeLast('.') == hash } ?: "$hash.$extension"
                    if (id !in imported) {
                        val target = File(context.externalSubtitleFontFilesDir, id)
                        if (!target.exists()) {
                            check(temporary.renameTo(target)) { "Unable to store subtitle font" }
                            createdFiles += target
                        }
                        imported[id] = SubtitleFontInfo(id, name)
                    }
                    selectedId = id
                    supportedCount++
                } finally {
                    temporary.delete()
                }
            }
            require(supportedCount > 0) { "No supported subtitle fonts selected" }
            saveLibrary(SubtitleFontLibrary(imported.values.toList(), selectedId))
        } catch (exception: Exception) {
            createdFiles.forEach { file ->
                if (!file.delete()) Logger.error(TAG, "Unable to clean up uncommitted subtitle font")
            }
            throw exception
        }
    }

    private fun saveLibrary(library: SubtitleFontLibrary) {
        val source = fontSource(library)
        val bytes = buildJsonObject {
            put("selectedId", library.selectedId?.let(::JsonPrimitive) ?: JsonNull)
            put(
                "fonts",
                JsonArray(
                    library.fonts.map { font ->
                        buildJsonObject {
                            put("id", font.id)
                            put("name", font.name)
                        }
                    },
                ),
            )
        }.toString().encodeToByteArray()
        val file = metaFile
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (exception: Exception) {
            file.failWrite(output)
            throw exception
        }
        publishLibrary(library, source)
    }

    private fun publishLibrary(library: SubtitleFontLibrary, source: ExternalSubtitleFontSource? = fontSource(library)) {
        libraryInternal.value = library
        stateInternal.value = ExternalSubtitleFontState(library.fonts.isNotEmpty(), library.selectedFont?.name.orEmpty())
        sourceInternal.value = source
    }

    private fun fontSource(library: SubtitleFontLibrary): ExternalSubtitleFontSource? = library.selectedFont?.let {
        ExternalSubtitleFontSource(
            fonts = listOf(ExternalSubtitleFontFile(it.name, File(context.externalSubtitleFontFilesDir, it.id).absolutePath)),
            typeface = Typeface.createFromFile(File(context.externalSubtitleFontFilesDir, it.id)),
        )
    }

    private fun deleteFontFile(id: String) {
        val file = File(context.externalSubtitleFontFilesDir, id)
        if (file.exists() && !file.delete()) Logger.error(TAG, "Unable to remove stored subtitle font")
    }

    private fun resolveDisplayName(uri: Uri): String = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: throw IOException("Unable to resolve subtitle font name")

    private companion object {
        const val TAG = "LocalSubtitleFontRepository"
        const val MAX_FONT_BYTES = 64L * 1024 * 1024
        val SUPPORTED_EXTENSIONS = setOf("ttf", "otf")
        val FONT_ID_PATTERN = Regex("[a-f0-9]{64}\\.(ttf|otf)")
    }
}
