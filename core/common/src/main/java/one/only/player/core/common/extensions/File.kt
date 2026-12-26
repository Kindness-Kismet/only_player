package one.only.player.core.common.extensions

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.only.player.core.common.Logger

suspend fun File.getSubtitles(): List<File> = withContext(Dispatchers.IO) {
    val mediaName = this@getSubtitles.nameWithoutExtension
    val parentDir = this@getSubtitles.parentFile ?: return@withContext emptyList()

    parentDir.listFiles()
        ?.filter { file ->
            file.isSubtitle() &&
                file.name.matchesSubtitleBase(mediaName) &&
                file.isFile
        }
        .orEmpty()
}

suspend fun File.getLocalSubtitles(
    context: Context,
    excludeSubsList: List<Uri> = emptyList(),
): List<Uri> = withContext(Dispatchers.IO) {
    val excludeSubsPathSet = excludeSubsList.mapNotNull { subtitleUri ->
        subtitleUri.toCanonicalLocalPath(context)
    }.toSet()

    getSubtitles().mapNotNull { file ->
        val canonicalPath = file.path.canonicalPathOrSelf()
        if (canonicalPath !in excludeSubsPathSet) {
            File(canonicalPath).toUri()
        } else {
            null
        }
    }
}

fun String.getThumbnail(): File? {
    val filePathWithoutExtension = this.substringBeforeLast(".")
    val imageExtensions = listOf("png", "jpg", "jpeg")
    for (imageExtension in imageExtensions) {
        val file = File("$filePathWithoutExtension.$imageExtension")
        if (file.exists()) return file
    }
    return null
}

fun File.isSubtitle(): Boolean = extension.isSubtitleExtension()

fun String.isSubtitleExtension(): Boolean = lowercase() in SUBTITLE_EXTENSIONS

fun String.isAudioExtension(): Boolean = lowercase() in AUDIO_EXTENSIONS

fun String.matchesSubtitleBase(videoName: String): Boolean {
    val subtitleBase = substringBeforeLast('.', missingDelimiterValue = this)
    return subtitleBase.equals(videoName, ignoreCase = true) || subtitleBase.startsWith("$videoName.", ignoreCase = true)
}

fun File.deleteFiles() {
    try {
        listFiles()?.onEach {
            it.delete()
        }
    } catch (e: Exception) {
        Logger.error("File", "Failed to delete files", e)
    }
}

fun String.canonicalPathOrSelf(): String = runCatching {
    File(this).canonicalPath
}.getOrDefault(this)

fun Uri.toCanonicalLocalPath(context: Context): String? {
    val rawPath = when (scheme) {
        ContentResolver.SCHEME_FILE -> path
        else -> context.getPath(this)
    } ?: return null
    return rawPath.canonicalPathOrSelf()
}

fun Uri.toCanonicalFilePathOrNull(): String? {
    if (scheme != ContentResolver.SCHEME_FILE) return null
    return path?.canonicalPathOrSelf()
}

fun String.isInsideNoMediaDirectory(): Boolean = File(this).isInsideNoMediaDirectory()

fun File.isInsideNoMediaDirectory(): Boolean {
    var currentDirectory = parentFile
    while (currentDirectory != null && currentDirectory.exists()) {
        if (File(currentDirectory, ".nomedia").exists()) {
            return true
        }
        currentDirectory = currentDirectory.parentFile
    }
    return false
}

fun Iterable<String>.excludeNoMediaPaths(): List<String> {
    if (this is Collection && isEmpty()) return emptyList()
    val directoryNoMediaCache = HashMap<String, Boolean>()
    val result = ArrayList<String>()
    for (path in this) {
        if (!isInsideNoMediaDirectoryCached(File(path).parentFile, directoryNoMediaCache)) {
            result.add(path)
        }
    }
    return result
}

private fun isInsideNoMediaDirectoryCached(
    startDirectory: File?,
    cache: MutableMap<String, Boolean>,
): Boolean {
    var currentDirectory = startDirectory
    val visited = ArrayList<String>(8)
    while (currentDirectory != null) {
        val dirPath = currentDirectory.path
        cache[dirPath]?.let { cached ->
            for (path in visited) cache[path] = cached
            return cached
        }
        if (!currentDirectory.exists()) {
            for (path in visited) cache[path] = false
            return false
        }
        visited.add(dirPath)
        if (File(currentDirectory, ".nomedia").exists()) {
            for (path in visited) cache[path] = true
            return true
        }
        currentDirectory = currentDirectory.parentFile
    }
    for (path in visited) cache[path] = false
    return false
}

private val SUBTITLE_EXTENSIONS = setOf("srt", "ssa", "ass", "vtt", "webvtt", "ttml", "smi", "sami")

private val AUDIO_EXTENSIONS = setOf(
    "aac",
    "ac3",
    "amr",
    "caf",
    "dts",
    "eac3",
    "ec3",
    "flac",
    "m4a",
    "m4b",
    "mka",
    "mp2",
    "mp3",
    "mpga",
    "oga",
    "ogg",
    "opus",
    "wav",
    "webm",
    "wma",
)
