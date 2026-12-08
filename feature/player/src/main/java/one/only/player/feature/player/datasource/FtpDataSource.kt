package one.only.player.feature.player.datasource

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import one.only.player.core.data.remote.FtpClient
import org.apache.commons.net.ftp.FTPClient

@OptIn(UnstableApi::class)
class FtpDataSource private constructor(
    private val username: String,
    private val password: String,
    private val fileSizeCache: ConcurrentHashMap<String, Long>,
) : BaseDataSource(true) {

    private var client: FTPClient? = null
    private var inputStream: InputStream? = null
    private var uri: Uri? = null
    private var bytesRemaining: Long = 0
    private var hasStartedTransfer: Boolean = false
    private var hasReachedEndOfStream: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        hasReachedEndOfStream = false
        transferInitializing(dataSpec)

        val host = dataSpec.uri.host ?: throw IOException("FTP URI missing host")
        val port = dataSpec.uri.port.takeIf { it > 0 } ?: FtpClient.DEFAULT_PORT
        val path = dataSpec.uri.path?.ifBlank { null } ?: throw IOException("FTP URI missing path")
        val sizeCacheKey = "$host:$port$path"

        val ftpClient = FTPClient().apply {
            connectTimeout = FtpClient.CONNECT_TIMEOUT_MS
            dataTimeout = java.time.Duration.ofMillis(FtpClient.DATA_TIMEOUT_MS.toLong())
            bufferSize = FTP_BUFFER_SIZE_BYTES
            setControlEncoding(Charsets.UTF_8.name())
            setAutodetectUTF8(true)
        }
        client = ftpClient
        try {
            ftpClient.connect(host, port)
            val loginOk = if (username.isBlank()) {
                ftpClient.login("anonymous", "")
            } else {
                ftpClient.login(username, password)
            }
            if (!loginOk) throw IOException("FTP login failed")

            ftpClient.enterLocalPassiveMode()
            ftpClient.setFileType(FTPClient.BINARY_FILE_TYPE)
            val fileSize = fileSizeCache[sizeCacheKey]
                ?: (ftpClient.mlistFile(path)?.size ?: C.LENGTH_UNSET.toLong()).also { resolvedSize ->
                    if (resolvedSize > 0L) {
                        if (fileSizeCache.size >= MAX_FILE_SIZE_CACHE_ENTRIES) {
                            fileSizeCache.clear()
                        }
                        fileSizeCache[sizeCacheKey] = resolvedSize
                    }
                }
            if (dataSpec.position > 0) {
                ftpClient.setRestartOffset(dataSpec.position)
            }

            val stream = ftpClient.retrieveFileStream(path) ?: throw IOException("FTP retrieve failed: $path")
            inputStream = BufferedInputStream(stream, FTP_BUFFER_SIZE_BYTES)
            bytesRemaining = when {
                dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
                fileSize != C.LENGTH_UNSET.toLong() -> fileSize - dataSpec.position
                else -> C.LENGTH_UNSET.toLong()
            }

            transferStarted(dataSpec)
            hasStartedTransfer = true
            return bytesRemaining
        } catch (exception: Exception) {
            close()
            // Media3 只会重试 IOException，其他异常会被判成致命错误
            throw if (exception is IOException) exception else IOException("Failed to open FTP file", exception)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (bytesRemaining == 0L) {
            hasReachedEndOfStream = true
            return C.RESULT_END_OF_INPUT
        }

        val bytesToRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesRemaining).toInt()
        }
        val bytesRead = inputStream?.read(buffer, offset, bytesToRead)
            ?: return C.RESULT_END_OF_INPUT
        if (bytesRead == -1) {
            hasReachedEndOfStream = true
            return C.RESULT_END_OF_INPUT
        }

        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= bytesRead
            if (bytesRemaining == 0L) {
                hasReachedEndOfStream = true
            }
        }
        bytesTransferred(bytesRead)
        return bytesRead
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val shouldCompletePendingCommand = inputStream != null && hasReachedEndOfStream
        runCatching { inputStream?.close() }
        // 中途 seek 断流时不等待服务端排空控制应答，避免阻塞最长 30 秒数据超时。
        if (shouldCompletePendingCommand) {
            runCatching { client?.completePendingCommand() }
            runCatching {
                if (client?.isConnected == true) client?.logout()
            }
        }
        runCatching {
            if (client?.isConnected == true) client?.disconnect()
        }
        inputStream = null
        client = null
        uri = null
        bytesRemaining = 0
        hasReachedEndOfStream = false
        if (hasStartedTransfer) {
            hasStartedTransfer = false
            transferEnded()
        }
    }

    class Factory(
        private val username: String,
        private val password: String,
    ) : DataSource.Factory {
        private val fileSizeCache = ConcurrentHashMap<String, Long>()

        override fun createDataSource(): FtpDataSource = FtpDataSource(
            username = username,
            password = password,
            fileSizeCache = fileSizeCache,
        )
    }

    private companion object {
        private const val FTP_BUFFER_SIZE_BYTES = 256 * 1024
        private const val MAX_FILE_SIZE_CACHE_ENTRIES = 64
    }
}
