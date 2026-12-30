package one.only.player.feature.player.datasource

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import one.only.player.core.data.remote.FtpClient
import org.apache.commons.net.ftp.FTPClient

@OptIn(UnstableApi::class)
class FtpDataSource private constructor(
    private val username: String,
    private val password: String,
) : BaseDataSource(true) {

    private var client: FTPClient? = null
    private var inputStream: InputStream? = null
    private var uri: Uri? = null
    private var bytesRemaining: Long = 0
    private var hasKnownFileSize: Boolean = false
    private var hasStartedTransfer: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        val host = dataSpec.uri.host ?: throw IOException("FTP URI missing host")
        val port = dataSpec.uri.port.takeIf { it > 0 } ?: FtpClient.DEFAULT_PORT
        val path = dataSpec.uri.path?.ifBlank { null } ?: throw IOException("FTP URI missing path")

        val ftpClient = FTPClient().apply {
            connectTimeout = FtpClient.CONNECT_TIMEOUT_MS
            defaultTimeout = FtpClient.DATA_TIMEOUT_MS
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
            val fileSize = ftpClient.getSize(path)?.toLongOrNull()?.takeIf { it >= 0L }
                ?: ftpClient.mlistFile(path)?.size?.takeIf { it >= 0L }
                ?: ftpClient.listFiles(path)
                    .singleOrNull { it.isFile && it.name == path.substringAfterLast('/') }
                    ?.size?.takeIf { it >= 0L }
                ?: C.LENGTH_UNSET.toLong()
            hasKnownFileSize = fileSize != C.LENGTH_UNSET.toLong()
            if (hasKnownFileSize && dataSpec.position > fileSize) {
                throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
            }
            if (dataSpec.position > 0) {
                ftpClient.setRestartOffset(dataSpec.position)
            }

            val stream = ftpClient.retrieveFileStream(path) ?: throw IOException("FTP retrieve failed: $path")
            inputStream = BufferedInputStream(stream, FTP_BUFFER_SIZE_BYTES)
            bytesRemaining = if (hasKnownFileSize) {
                val availableBytes = fileSize - dataSpec.position
                if (dataSpec.length == C.LENGTH_UNSET.toLong()) availableBytes else minOf(dataSpec.length, availableBytes)
            } else {
                dataSpec.length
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
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val bytesToRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesRemaining).toInt()
        }
        val bytesRead = inputStream?.read(buffer, offset, bytesToRead)
            ?: return C.RESULT_END_OF_INPUT
        if (bytesRead == -1) {
            // 已知长度下的提前 EOF 交给 Media3 重试，避免把断流当作完整文件。
            if (hasKnownFileSize && bytesRemaining > 0L) throw EOFException("FTP transfer ended with $bytesRemaining bytes remaining")
            return C.RESULT_END_OF_INPUT
        }

        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= bytesRead
        }
        bytesTransferred(bytesRead)
        return bytesRead
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        runCatching { inputStream?.close() }
        // 每次 open 独占连接，关闭时直接断开，避免等待传输完成或退出应答阻塞后续加载。
        runCatching {
            if (client?.isConnected == true) client?.disconnect()
        }
        inputStream = null
        client = null
        uri = null
        bytesRemaining = 0
        hasKnownFileSize = false
        if (hasStartedTransfer) {
            hasStartedTransfer = false
            transferEnded()
        }
    }

    class Factory(
        private val username: String,
        private val password: String,
    ) : DataSource.Factory {
        override fun createDataSource(): FtpDataSource = FtpDataSource(
            username = username,
            password = password,
        )
    }

    private companion object {
        private const val FTP_BUFFER_SIZE_BYTES = 256 * 1024
    }
}
