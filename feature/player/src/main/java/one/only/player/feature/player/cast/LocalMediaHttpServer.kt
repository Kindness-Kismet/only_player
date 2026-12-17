package one.only.player.feature.player.cast

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import one.only.player.core.common.Logger

// 局域网轻量 HTTP 媒体代理，支持 HEAD 与 HTTP 206 Range 拖动。
class LocalMediaHttpServer(
    private val context: Context,
) {
    data class PublishedMedia(
        val url: String,
        val mimeType: String,
        val contentLength: Long,
        val port: Int,
    )

    private data class ServedEntry(
        val token: String,
        val uri: Uri,
        val mimeType: String,
        val contentLength: Long,
        val fileName: String,
    )

    private val isRunning = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null

    @Volatile
    private var currentEntry: ServedEntry? = null

    val listeningPort: Int
        get() = serverSocket?.localPort ?: 0

    @Synchronized
    fun publish(
        source: CastMediaSource,
        preferredPort: Int = PREFERRED_PORT,
    ): PublishedMedia {
        val scheme = source.uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (scheme == "http" || scheme == "https") {
            return PublishedMedia(
                url = source.uri.toString(),
                mimeType = resolveMimeType(source.uri, source.mimeType),
                contentLength = -1L,
                port = listeningPort,
            )
        }

        val hostIp = resolveLocalIpv4Address() ?: throw IOException("No active local IPv4 interface")
        ensureStarted(preferredPort)

        val fileName = resolveFileName(source.uri, source.title)
        val mimeType = resolveMimeType(source.uri, source.mimeType)
        val contentLength = resolveContentLength(source.uri)
        val token = UUID.randomUUID().toString().replace("-", "")
        currentEntry = ServedEntry(
            token = token,
            uri = source.uri,
            mimeType = mimeType,
            contentLength = contentLength,
            fileName = fileName,
        )

        val encodedName = URLEncoder.encode(fileName, Charsets.UTF_8.name()).replace("+", "%20")
        val port = serverSocket?.localPort ?: throw IOException("HTTP media server is not listening")
        val url = "http://$hostIp:$port/media/$token/$encodedName"
        Logger.info(TAG, "Published local cast stream port=$port mime=$mimeType length=$contentLength")
        return PublishedMedia(
            url = url,
            mimeType = mimeType,
            contentLength = contentLength,
            port = port,
        )
    }

    @Synchronized
    fun stop() {
        currentEntry = null
        if (!isRunning.compareAndSet(true, false)) return

        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
        workerPool?.shutdownNow()
        workerPool = null
        Logger.info(TAG, "Stopped local cast HTTP media server")
    }

    private fun ensureStarted(preferredPort: Int) {
        if (isRunning.get() && serverSocket?.isClosed == false) return

        val socket = openServerSocket(preferredPort)
        val pool = Executors.newCachedThreadPool()
        serverSocket = socket
        workerPool = pool
        isRunning.set(true)

        val thread = Thread(
            { acceptLoop(socket, pool) },
            "OnlyPlayer-CastHttpServer",
        ).apply {
            isDaemon = true
            start()
        }
        acceptThread = thread
    }

    private fun openServerSocket(preferredPort: Int): ServerSocket {
        if (preferredPort > 0) {
            try {
                return ServerSocket(preferredPort).apply { reuseAddress = true }
            } catch (exception: IOException) {
                Logger.info(TAG, "Preferred cast HTTP port $preferredPort busy, falling back to ephemeral port")
            }
        }
        return ServerSocket(0).apply { reuseAddress = true }
    }

    private fun acceptLoop(
        socket: ServerSocket,
        pool: ExecutorService,
    ) {
        while (isRunning.get() && !socket.isClosed) {
            try {
                val client = socket.accept()
                pool.execute { handleClient(client) }
            } catch (exception: SocketException) {
                if (isRunning.get()) {
                    Logger.error(TAG, "Cast HTTP accept socket error", exception)
                }
            } catch (exception: IOException) {
                if (isRunning.get()) {
                    Logger.error(TAG, "Cast HTTP accept IO error", exception)
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = CLIENT_TIMEOUT_MS
            try {
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.ISO_8859_1))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return

                val method = parts[0].uppercase(Locale.ROOT)
                val path = parts[1].substringBefore('?')
                val headers = readHeaders(reader)
                val output = client.getOutputStream()

                if (method != "GET" && method != "HEAD") {
                    writeSimpleResponse(output, 405, "Method Not Allowed")
                    return
                }

                val entry = currentEntry
                if (entry == null || !path.startsWith("/media/${entry.token}/")) {
                    writeSimpleResponse(output, 404, "Not Found")
                    return
                }

                serveEntry(
                    entry = entry,
                    isHeadOnly = method == "HEAD",
                    rangeHeader = headers["range"],
                    output = output,
                )
            } catch (exception: IOException) {
                // 电视端快进或关闭连接时主动断开旧流属常态。
                Logger.debug(TAG, "Cast HTTP client connection closed: ${exception.message}")
            }
        }
    }

    private fun readHeaders(reader: BufferedReader): Map<String, String> {
        val headers = HashMap<String, String>()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val name = line.substring(0, colon).trim().lowercase(Locale.ROOT)
            val value = line.substring(colon + 1).trim()
            headers[name] = value
        }
        return headers
    }

    private fun serveEntry(
        entry: ServedEntry,
        isHeadOnly: Boolean,
        rangeHeader: String?,
        output: OutputStream,
    ) {
        val totalLength = entry.contentLength
        val byteRange = parseRangeHeader(rangeHeader, totalLength)
        if (rangeHeader != null && totalLength > 0L && byteRange == null) {
            writeRangeNotSatisfiable(output, totalLength)
            return
        }

        val isPartial = byteRange != null && totalLength > 0L
        val start = byteRange?.first ?: 0L
        val end = byteRange?.last ?: (totalLength - 1L)
        val responseLength = if (totalLength > 0L) (end - start + 1L) else -1L

        val headerText = buildString {
            append(if (isPartial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
            append("Content-Type: ").append(entry.mimeType).append("\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("transferMode.dlna.org: Streaming\r\n")
            append("contentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_CI=0\r\n")
            if (isPartial) {
                append("Content-Range: bytes ").append(start).append('-').append(end).append('/').append(totalLength).append("\r\n")
            }
            if (responseLength >= 0L) {
                append("Content-Length: ").append(responseLength).append("\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        output.write(headerText.toByteArray(Charsets.ISO_8859_1))
        output.flush()
        if (isHeadOnly) return

        streamMediaBytes(
            uri = entry.uri,
            startOffset = start,
            bytesToSend = responseLength,
            output = output,
        )
    }

    private fun streamMediaBytes(
        uri: Uri,
        startOffset: Long,
        bytesToSend: Long,
        output: OutputStream,
    ) {
        val localFile = resolveLocalFile(uri)
        if (localFile != null) {
            RandomAccessFile(localFile, "r").use { raf ->
                if (startOffset > 0L) raf.seek(startOffset)
                copyFromRandomAccessFile(raf, bytesToSend, output)
            }
            return
        }

        val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
            ?: throw IOException("Unable to open content URI for casting")
        afd.use { descriptor ->
            FileInputStream(descriptor.fileDescriptor).use { inputStream ->
                val baseOffset = descriptor.startOffset.coerceAtLeast(0L) + startOffset
                if (baseOffset > 0L) {
                    inputStream.channel.position(baseOffset)
                }
                copyFromInputStream(BufferedInputStream(inputStream, STREAM_BUFFER_SIZE), bytesToSend, output)
            }
        }
    }

    private fun copyFromRandomAccessFile(
        raf: RandomAccessFile,
        bytesToSend: Long,
        output: OutputStream,
    ) {
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var remaining = if (bytesToSend >= 0L) bytesToSend else Long.MAX_VALUE
        while (remaining > 0L) {
            val chunkSize = minOf(buffer.size.toLong(), remaining).toInt()
            val read = raf.read(buffer, 0, chunkSize)
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
        output.flush()
    }

    private fun copyFromInputStream(
        input: BufferedInputStream,
        bytesToSend: Long,
        output: OutputStream,
    ) {
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var remaining = if (bytesToSend >= 0L) bytesToSend else Long.MAX_VALUE
        while (remaining > 0L) {
            val chunkSize = minOf(buffer.size.toLong(), remaining).toInt()
            val read = input.read(buffer, 0, chunkSize)
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
        output.flush()
    }

    private fun writeSimpleResponse(
        output: OutputStream,
        code: Int,
        reason: String,
    ) {
        val response = "HTTP/1.1 $code $reason\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        output.write(response.toByteArray(Charsets.ISO_8859_1))
        output.flush()
    }

    private fun writeRangeNotSatisfiable(
        output: OutputStream,
        totalLength: Long,
    ) {
        val response =
            "HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$totalLength\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        output.write(response.toByteArray(Charsets.ISO_8859_1))
        output.flush()
    }

    private fun parseRangeHeader(
        rangeHeader: String?,
        totalLength: Long,
    ): LongRange? {
        if (rangeHeader.isNullOrBlank() || totalLength <= 0L) return null
        val trimmed = rangeHeader.trim()
        if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
        val firstRange = trimmed.substringAfter('=').substringBefore(',').trim()
        val dashIndex = firstRange.indexOf('-')
        if (dashIndex < 0) return null

        val startPart = firstRange.substring(0, dashIndex).trim()
        val endPart = firstRange.substring(dashIndex + 1).trim()
        if (startPart.isEmpty()) {
            val suffix = endPart.toLongOrNull() ?: return null
            if (suffix <= 0L) return null
            val start = (totalLength - suffix).coerceAtLeast(0L)
            return start until totalLength
        }

        val start = startPart.toLongOrNull() ?: return null
        val end = if (endPart.isEmpty()) {
            totalLength - 1L
        } else {
            (endPart.toLongOrNull() ?: return null).coerceAtMost(totalLength - 1L)
        }
        if (start < 0L || start >= totalLength || end < start) return null
        return start..end
    }

    private fun resolveLocalFile(uri: Uri): File? {
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme == "file" || scheme == null) {
            val path = uri.path ?: return null
            return File(path).takeIf(File::isFile)
        }
        return null
    }

    private fun resolveContentLength(uri: Uri): Long {
        resolveLocalFile(uri)?.let { return it.length() }

        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            if (afd.length >= 0L) return afd.length
            if (afd.declaredLength >= 0L) return afd.declaredLength
        }
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) {
                    return cursor.getLong(index)
                }
            }
        }
        return -1L
    }

    private fun resolveFileName(
        uri: Uri,
        fallbackTitle: String,
    ): String {
        resolveLocalFile(uri)?.name?.takeIf(String::isNotBlank)?.let { return it }
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && !cursor.isNull(index)) {
                    cursor.getString(index)?.takeIf(String::isNotBlank)?.let { return it }
                }
            }
        }
        val safeTitle = fallbackTitle.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "video" }
        return if (safeTitle.contains('.')) safeTitle else "$safeTitle.mp4"
    }

    private fun resolveMimeType(
        uri: Uri,
        explicitMimeType: String?,
    ): String {
        if (!explicitMimeType.isNullOrBlank()) return explicitMimeType
        if (uri.scheme.equals("content", ignoreCase = true)) {
            context.contentResolver.getType(uri)?.takeIf(String::isNotBlank)?.let { return it }
        }
        val extension = uri.lastPathSegment
            ?.substringAfterLast('.', missingDelimiterValue = "")
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        return when (extension) {
            "mkv" -> "video/x-matroska"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "ts", "m2ts" -> "video/mp2t"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "m3u8" -> "application/vnd.apple.mpegurl"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "video/mp4"
        }
    }

    fun resolveLocalIpv4Address(): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return null
        while (interfaces.hasMoreElements()) {
            val networkInterface = interfaces.nextElement()
            if (!networkInterface.isUp || networkInterface.isLoopback) continue
            val name = networkInterface.name.lowercase(Locale.ROOT)
            val priority = when {
                name.startsWith("wlan") -> 0
                name.startsWith("eth") -> 1
                name.startsWith("ap") -> 2
                else -> 3
            }
            val addresses = networkInterface.inetAddresses
            while (addresses.hasMoreElements()) {
                val address = addresses.nextElement()
                if (address !is Inet4Address || address.isLoopbackAddress) continue
                val hostAddress = address.hostAddress ?: continue
                if (address.isSiteLocalAddress || isPrivateIpv4(address)) {
                    candidates += priority to hostAddress
                }
            }
        }
        return candidates.minByOrNull(Pair<Int, String>::first)?.second
    }

    private fun isPrivateIpv4(address: InetAddress): Boolean {
        val bytes = address.address
        if (bytes.size != 4) return false
        val first = bytes[0].toInt() and 0xFF
        val second = bytes[1].toInt() and 0xFF
        return first == 10 || (first == 172 && second in 16..31) || (first == 192 && second == 168)
    }

    companion object {
        private const val TAG = "LocalMediaHttpServer"
        const val PREFERRED_PORT = 8989
        private const val CLIENT_TIMEOUT_MS = 15_000
        private const val STREAM_BUFFER_SIZE = 64 * 1024
    }
}
