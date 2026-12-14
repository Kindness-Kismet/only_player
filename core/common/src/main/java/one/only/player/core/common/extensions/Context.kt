package one.only.player.core.common.extensions

import android.app.UiModeManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.TypedValue
import androidx.core.text.isDigitsOnly
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import one.only.player.core.common.Logger
import org.mozilla.universalchardet.UniversalDetector

val VIDEO_COLLECTION_URI: Uri
    get() = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

fun Context.getPath(uri: Uri): String? {
    if (DocumentsContract.isDocumentUri(this, uri)) {
        when {
            uri.isExternalStorageDocument -> {
                val docId = DocumentsContract.getDocumentId(uri)
                val split = docId
                    .split(":".toRegex())
                    .dropLastWhile { it.isEmpty() }
                    .toTypedArray()
                if ("primary".equals(split[0], ignoreCase = true)) {
                    return Environment.getExternalStorageDirectory().path + "/" + split[1]
                }
                // 非 primary 卷暂不支持路径回填
            }

            uri.isDownloadsDocument -> {
                val docId = DocumentsContract.getDocumentId(uri)
                if (docId.isDigitsOnly()) {
                    return try {
                        val contentUri = ContentUris.withAppendedId(
                            Uri.parse("content://downloads/public_downloads"),
                            docId.toLong(),
                        )
                        getDataColumn(contentUri, null, null)
                    } catch (e: Exception) {
                        null
                    }
                }
            }

            uri.isMediaDocument -> {
                val docId = DocumentsContract.getDocumentId(uri)
                val split = docId.split(":".toRegex()).dropLastWhile { it.isEmpty() }
                    .toTypedArray()
                val contentUri = when (split[0]) {
                    "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    else -> return null
                }
                return getDataColumn(contentUri, "_id=?", arrayOf(split[1]))
            }
        }
        return null
    }

    if (ContentResolver.SCHEME_CONTENT.equals(uri.scheme, ignoreCase = true)) {
        if (uri.isLocalPhotoPickerUri) return null
        if (uri.isCloudPhotoPickerUri) return null
        return if (uri.isGooglePhotosUri) uri.lastPathSegment else getDataColumn(uri, null, null)
    }

    if (ContentResolver.SCHEME_FILE.equals(uri.scheme, ignoreCase = true)) {
        return uri.path
    }

    return null
}

private fun Context.getDataColumn(
    uri: Uri,
    selection: String? = null,
    selectionArgs: Array<String>? = null,
): String? {
    val column = MediaStore.Images.Media.DATA
    val projection = arrayOf(column)
    try {
        contentResolver.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndexOrThrow(column)
                return cursor.getString(index)
            }
        }
    } catch (e: Exception) {
        return null
    }
    return null
}

fun Context.getFilenameFromUri(uri: Uri): String = if (ContentResolver.SCHEME_FILE.equals(uri.scheme, ignoreCase = true)) {
    uri.path?.let(::File)?.name ?: uri.lastPathSegment ?: ""
} else {
    getFilenameFromContentUri(uri) ?: uri.lastPathSegment ?: ""
}

fun Context.getFilenameFromContentUri(uri: Uri): String? {
    val projection = arrayOf(
        OpenableColumns.DISPLAY_NAME,
    )

    try {
        val cursor = contentResolver.query(uri, projection, null, null, null)
        cursor?.use {
            if (cursor.moveToFirst()) {
                return cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            }
        }
    } catch (e: Exception) {
        return null
    }
    return null
}

fun Context.getMediaContentUri(uri: Uri): Uri? {
    val rawPath = getPath(uri) ?: return null
    // 解析符号链接，将 /sdcard 等别名映射到 /storage/emulated/0
    val path = rawPath.canonicalPathOrSelf()

    val column = MediaStore.Video.Media._ID
    val projection = arrayOf(column)
    try {
        contentResolver.query(
            VIDEO_COLLECTION_URI,
            projection,
            "${MediaStore.Images.Media.DATA} = ?",
            arrayOf(path),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndexOrThrow(column)
                val id = cursor.getLong(index)
                return ContentUris.withAppendedId(VIDEO_COLLECTION_URI, id)
            }
        }
    } catch (e: Exception) {
        return null
    }
    return null
}

fun Context.getMediaFileContentUri(path: String): Uri? {
    val filesUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    val projection = arrayOf(MediaStore.Files.FileColumns._ID)

    return try {
        contentResolver.query(
            filesUri,
            projection,
            "${MediaStore.Files.FileColumns.DATA} = ?",
            arrayOf(path),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                ContentUris.withAppendedId(filesUri, cursor.getLong(index))
            } else {
                null
            }
        }
    } catch (e: Exception) {
        null
    }
}

suspend fun Context.scanPaths(paths: List<String>): Boolean {
    if (paths.isEmpty()) return true

    return withTimeoutOrNull(15_000L) {
        suspendCancellableCoroutine { continuation ->
            try {
                var remaining = paths.size
                var hasSuccess = false
                MediaScannerConnection.scanFile(
                    this@scanPaths,
                    paths.toTypedArray(),
                    null,
                ) { path, uri ->
                    Logger.debug("ScanPath", "scanPaths: path=${path.toPrivateLogSummary()}, uri=${uri?.toPrivateLogSummary().orEmpty()}")
                    synchronized(paths) {
                        if (uri != null) {
                            hasSuccess = true
                        }
                        remaining--
                        if (remaining == 0) {
                            continuation.resumeWith(Result.success(hasSuccess))
                        }
                    }
                }
            } catch (e: Exception) {
                continuation.resumeWith(Result.failure(e))
            }
        }
    } ?: false
}

// 扫描单个文件并从回调获取 content URI，超时返回 null
suspend fun Context.scanFileForContentUri(
    path: String,
    timeoutMs: Long = 3000L,
): Uri? = withContext(Dispatchers.IO) {
    try {
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                MediaScannerConnection.scanFile(
                    this@scanFileForContentUri,
                    arrayOf(path),
                    null,
                ) { _, uri ->
                    continuation.resumeWith(Result.success(uri))
                }
            }
        }
    } catch (_: Exception) {
        null
    }
}

suspend fun Context.scanStorage(
    storagePath: String? = Environment.getExternalStorageDirectory()?.path,
): Boolean = withContext(Dispatchers.IO) {
    if (storagePath == null) return@withContext false

    scanPaths(listOf(storagePath))
}

suspend fun Context.convertToUTF8(uri: Uri, charset: Charset? = null): Uri = withContext(Dispatchers.IO) {
    try {
        when {
            uri.scheme?.let { it in listOf("http", "https", "ftp") } == true -> {
                val url = URL(uri.toString())
                val detectedCharset = charset ?: detectCharset(url)
                if (detectedCharset == StandardCharsets.UTF_8) {
                    uri
                } else {
                    convertNetworkUriToUTF8(url = url, sourceCharset = detectedCharset)
                }
            }

            else -> {
                val detectedCharset = charset ?: detectCharset(uri = uri, context = this@convertToUTF8)
                if (detectedCharset == StandardCharsets.UTF_8) {
                    uri
                } else {
                    convertLocalUriToUTF8(uri = uri, sourceCharset = detectedCharset)
                }
            }
        }
    } catch (exception: Exception) {
        Logger.error("Context", "Failed to convert subtitle to UTF-8", exception)
        uri
    }
}

private fun detectCharset(uri: Uri, context: Context): Charset = context.contentResolver.openInputStream(uri)?.use { inputStream ->
    detectCharsetFromStream(inputStream)
} ?: StandardCharsets.UTF_8

private fun detectCharset(url: URL): Charset = url.openStream().use { inputStream ->
    detectCharsetFromStream(inputStream)
}

private fun detectCharsetFromStream(inputStream: InputStream): Charset {
    return BufferedInputStream(inputStream).use { bufferedStream ->
        val maxBytes = 32 * 1024
        val buffer = ByteArray(4096)
        val detector = UniversalDetector(null)
        var totalRead = 0
        while (totalRead < maxBytes && !detector.isDone) {
            val toRead = minOf(buffer.size, maxBytes - totalRead)
            val bytesRead = bufferedStream.read(buffer, 0, toRead)
            if (bytesRead <= 0) break
            detector.handleData(buffer, 0, bytesRead)
            totalRead += bytesRead
        }

        if (totalRead <= 0) {
            return@use StandardCharsets.UTF_8
        }

        detector.dataEnd()
        val detected = detector.detectedCharset
        if (detected != null) {
            runCatching { Charset.forName(detected) }.getOrDefault(StandardCharsets.UTF_8)
        } else {
            StandardCharsets.UTF_8
        }
    }
}

val subtitleCacheLock = Any()

private fun Context.convertLocalUriToUTF8(uri: Uri, sourceCharset: Charset): Uri {
    val fileName = getFilenameFromUri(uri)
    val file = buildUniqueUtf8SubtitleCacheFile(
        cacheDir = subtitleCacheDir,
        sourceKey = uri.toString(),
        sourceCharset = sourceCharset,
        fileName = fileName,
    )
    return contentResolver.openInputStream(uri)?.use { stream ->
        val publishedFile = writeSubtitleAtomically(file) { writer ->
            stream.reader(sourceCharset).buffered().use { reader ->
                reader.copyTo(writer)
            }
        }
        Uri.fromFile(publishedFile)
    } ?: uri
}

private fun Context.convertNetworkUriToUTF8(url: URL, sourceCharset: Charset): Uri {
    val fileName = url.path.substringAfterLast('/')
    val file = buildUniqueUtf8SubtitleCacheFile(
        cacheDir = subtitleCacheDir,
        sourceKey = url.toString(),
        sourceCharset = sourceCharset,
        fileName = fileName,
    )
    val publishedFile = url.openStream().use { inputStream ->
        writeSubtitleAtomically(file) { writer ->
            inputStream.reader(sourceCharset).buffered().use { reader ->
                reader.copyTo(writer)
            }
        }
    }
    return Uri.fromFile(publishedFile)
}

private fun buildUniqueUtf8SubtitleCacheFile(
    cacheDir: File,
    sourceKey: String,
    sourceCharset: Charset,
    fileName: String,
): File {
    val sanitizedName = fileName.substringAfterLast('/').ifBlank { "subtitle.srt" }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest("$sourceKey|${sourceCharset.name()}".toByteArray(StandardCharsets.UTF_8))
    val keyPrefix = buildString(16) {
        val hex = "0123456789abcdef"
        for (index in 0 until 8) {
            val value = digest[index].toInt() and 0xFF
            append(hex[value ushr 4])
            append(hex[value and 0x0F])
        }
    }
    return File(cacheDir, "${keyPrefix}_$sanitizedName")
}

private inline fun writeSubtitleAtomically(
    targetFile: File,
    writeContent: (java.io.Writer) -> Unit,
): File {
    targetFile.parentFile?.mkdirs()
    val tempFile = File.createTempFile("sub_utf8_", ".tmp", targetFile.parentFile)
    try {
        tempFile.outputStream().writer(StandardCharsets.UTF_8).buffered().use { writer ->
            writeContent(writer)
        }
        synchronized(subtitleCacheLock) {
            if (tempFile.renameTo(targetFile)) {
                return targetFile
            }
        }
        // 原子替换失败时不覆盖目标文件，保留已完整写入的临时文件返回以避免暴露半写内容。
        return tempFile
    } catch (throwable: Throwable) {
        tempFile.delete()
        throw throwable
    }
}

fun Context.isDeviceTvBox(): Boolean {
    val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    if (uiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    // Fire TV 设备直接判定为盒子
    if (packageManager.hasSystemFeature("amazon.hardware.fire_tv")) return true
    // 缺少 DocumentsUI 时按盒子处理
    if (!hasStorageAccessFrameworkChooser()) return true

    return false
}

fun Context.hasStorageAccessFrameworkChooser(): Boolean {
    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
    intent.addCategory(Intent.CATEGORY_OPENABLE)
    intent.type = "video/*"
    return intent.resolveActivity(packageManager) != null
}

fun Context.pxToDp(px: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_PX, px, resources.displayMetrics)

fun Context.dpToPx(dp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)

val Context.subtitleCacheDir: File
    get() {
        val dir = File(cacheDir, "subtitles")
        if (!dir.exists()) dir.mkdir()
        return dir
    }

val Context.thumbnailCacheDir: File
    get() {
        val dir = File(cacheDir, "thumbnails")
        if (!dir.exists()) dir.mkdir()
        return dir
    }

val Context.externalSubtitleFontDir: File
    get() {
        val dir = File(filesDir, "subtitle-fonts")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

val Context.externalSubtitleFontFilesDir: File
    get() {
        val dir = File(externalSubtitleFontDir, "fonts")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

suspend fun ContentResolver.updateMedia(
    uri: Uri,
    contentValues: ContentValues,
): Boolean = withContext(Dispatchers.IO) {
    return@withContext try {
        update(
            uri,
            contentValues,
            null,
            null,
        ) > 0
    } catch (e: Exception) {
        Logger.error("ContentResolver", "Failed to update media", e)
        false
    }
}

suspend fun ContentResolver.deleteMedia(
    uri: Uri,
): Boolean = withContext(Dispatchers.IO) {
    return@withContext try {
        delete(uri, null, null) > 0
    } catch (e: Exception) {
        Logger.error("ContentResolver", "Failed to delete media", e)
        false
    }
}

// 已挂载外部存储卷的根目录。必须走 StorageManager：应用专属目录要求卷上存在 Android/data，
// USB OTG 通常没有该目录，据此枚举会整卷漏掉
fun Context.getStorageVolumes(): List<File> = try {
    getSystemService(StorageManager::class.java)
        .storageVolumes
        .mapNotNull { volume -> volume.directory }
        .filter(File::exists)
        .ifEmpty { listOf(Environment.getExternalStorageDirectory()) }
} catch (e: Exception) {
    Logger.error("StorageVolumes", "Failed to enumerate storage volumes", e)
    listOf(Environment.getExternalStorageDirectory())
}

val Context.isPipFeatureSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
