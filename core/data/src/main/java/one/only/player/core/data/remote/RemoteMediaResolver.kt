package one.only.player.core.data.remote

import android.net.Uri
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.model.RemoteFile
import one.only.player.core.model.RemoteServer
import one.only.player.core.model.ServerProtocol

class RemoteMediaResolver @Inject constructor(
    private val webDavClient: WebDavClient,
    private val smbClient: SmbClient,
    private val ftpClient: FtpClient,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) {

    // 仅探测 TCP 可达性，用于点击前的快速提示；认证与文件错误仍由播放器处理
    suspend fun isServerReachable(server: RemoteServer): Boolean = withContext(ioDispatcher) {
        val target = resolveReachabilityTarget(server) ?: return@withContext false
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(target.first, target.second), REACHABILITY_TIMEOUT_MS)
            }
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun resolveReachabilityTarget(server: RemoteServer): Pair<String, Int>? {
        if (server.protocol == ServerProtocol.WEBDAV) {
            if (server.isProxyEnabled && server.proxyHost.isNotBlank()) {
                return server.proxyHost.trim() to (server.proxyPort ?: 8080)
            }
            val rawHost = server.host.trim()
            if (rawHost.isBlank()) return null
            val uri = Uri.parse(
                if (rawHost.startsWith("http://", ignoreCase = true) || rawHost.startsWith("https://", ignoreCase = true)) {
                    rawHost
                } else {
                    "http://$rawHost"
                },
            )
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            val defaultPort = when (uri.scheme?.lowercase()) {
                "https" -> 443
                else -> 80
            }
            return host to (uri.port.takeIf { it > 0 } ?: server.port ?: defaultPort)
        }
        val host = server.host.trim().takeIf { it.isNotBlank() } ?: return null
        val defaultPort = when (server.protocol) {
            ServerProtocol.SMB -> 445
            ServerProtocol.FTP -> 21
            ServerProtocol.WEBDAV -> 80
        }
        return host to (server.port ?: defaultPort)
    }

    suspend fun listBrowsableFiles(
        server: RemoteServer,
        path: String,
        forceRefresh: Boolean = false,
    ): Result<List<RemoteFile>> {
        val normalizedPath = normalizeDirectoryPath(server, path)
        return when (server.protocol) {
            ServerProtocol.WEBDAV -> webDavClient.listDirectory(server, normalizedPath, forceRefresh)
            ServerProtocol.SMB -> smbClient.listDirectory(server, normalizedPath, forceRefresh)
            ServerProtocol.FTP -> ftpClient.listDirectory(server, normalizedPath, forceRefresh)
        }.map { files -> files.filterBrowsableFiles() }
    }

    fun buildPlayUrl(
        server: RemoteServer,
        file: RemoteFile,
    ): String = when (server.protocol) {
        ServerProtocol.WEBDAV -> webDavClient.buildFileUrl(server, file.path)
        ServerProtocol.SMB -> buildSmbFileUrl(server, file)
        ServerProtocol.FTP -> ftpClient.buildFileUrl(server, file.path)
    }

    // 由已保存的归一化路径重建播放文件；WebDAV href 需要逐段百分号编码，SMB/FTP 原样
    fun buildPlaybackFile(
        server: RemoteServer,
        filePath: String,
    ): RemoteFile {
        val normalizedPath = normalizeFilePath(server, filePath)
        val urlPath = when (server.protocol) {
            ServerProtocol.WEBDAV -> normalizedPath.split('/').joinToString(separator = "/") { Uri.encode(it) }
            ServerProtocol.SMB,
            ServerProtocol.FTP,
            -> normalizedPath
        }
        return RemoteFile(
            name = normalizedPath.substringAfterLast('/', missingDelimiterValue = normalizedPath),
            path = urlPath,
            isDirectory = false,
        )
    }

    fun buildVideoPlaylist(
        server: RemoteServer,
        files: List<RemoteFile>,
    ): List<Uri> = files
        .filter { file -> !file.isDirectory && file.hasBrowsableVideoExtension() }
        .map { file -> Uri.parse(buildPlayUrl(server, file)) }

    fun buildVideoPlaylistRemotePaths(files: List<RemoteFile>): List<String> = files
        .filter { file -> !file.isDirectory && file.hasBrowsableVideoExtension() }
        .map(RemoteFile::path)

    fun buildAuthHeaders(
        server: RemoteServer,
        file: RemoteFile,
    ): Map<String, String> = when (server.protocol) {
        ServerProtocol.WEBDAV -> buildMap {
            putAll(webDavClient.buildAuthHeaders(server))
            putRemoteMetadata(server, file, "webdav")
            if (server.username.isNotBlank()) {
                put("_webdav_username", server.username)
                put("_webdav_password", server.password)
            }
        }

        ServerProtocol.SMB -> buildMap {
            putRemoteMetadata(server, file, "smb")
            if (server.username.isNotBlank()) {
                put("_smb_username", server.username)
                put("_smb_password", server.password)
            }
        }

        ServerProtocol.FTP -> buildMap {
            putRemoteMetadata(server, file, "ftp")
            if (server.username.isNotBlank()) {
                put("_ftp_username", server.username)
                put("_ftp_password", server.password)
            }
        }
    }

    fun buildDocumentId(
        server: RemoteServer,
        path: String,
    ): String = "${server.id}|${Uri.encode(path)}"

    fun buildCurrentDirectoryDocumentId(
        server: RemoteServer,
        currentPath: String,
    ): String {
        val documentPath = if (isAtServerRoot(currentPath, server)) {
            "/"
        } else {
            currentPath
        }
        return buildDocumentId(server, documentPath)
    }

    fun normalizeDirectoryPath(
        server: RemoteServer,
        path: String,
    ): String = when (server.protocol) {
        ServerProtocol.SMB -> SmbClient.normalizeRemotePath(path, isDirectory = true)
        ServerProtocol.WEBDAV,
        ServerProtocol.FTP,
        -> path.ensureLeadingSlash().ensureTrailingSlash()
    }

    fun normalizeFilePath(
        server: RemoteServer,
        path: String,
    ): String = when (server.protocol) {
        ServerProtocol.SMB -> SmbClient.normalizeRemotePath(path, isDirectory = false)
        ServerProtocol.WEBDAV,
        ServerProtocol.FTP,
        -> path.ensureLeadingSlash()
    }

    fun isAtServerRoot(
        currentPath: String,
        server: RemoteServer,
    ): Boolean {
        if (server.protocol == ServerProtocol.SMB) {
            val current = SmbClient.normalizeRemotePath(currentPath, isDirectory = true).removeSuffix("/")
            val root = SmbClient.normalizeRemotePath(server.path, isDirectory = true).removeSuffix("/")
            return current.equals(root, ignoreCase = true)
        }

        val current = currentPath.removeSuffix("/")
        val root = normalizeDirectoryPath(server, server.path).removeSuffix("/")
        return if (server.protocol == ServerProtocol.WEBDAV) Uri.decode(current) == Uri.decode(root) else current == root
    }

    // 逐级匹配配置的根目录。收藏直达的旧路径若已不在该根下，不展示其上级目录。
    fun directoryTrail(
        server: RemoteServer,
        currentPath: String,
    ): List<String> {
        val trail = mutableListOf<String>()
        var path = normalizeDirectoryPath(server, currentPath)
        while (!isAtServerRoot(path, server)) {
            if (path == "/") return listOf(currentPath)
            trail += path
            path = path.trimEnd('/').substringBeforeLast('/') + "/"
        }
        return trail.asReversed()
    }

    fun protocolKey(protocol: ServerProtocol): String = when (protocol) {
        ServerProtocol.WEBDAV -> "webdav"
        ServerProtocol.SMB -> "smb"
        ServerProtocol.FTP -> "ftp"
    }

    private fun MutableMap<String, String>.putRemoteMetadata(
        server: RemoteServer,
        file: RemoteFile,
        protocol: String,
    ) {
        put("_remote_server_id", server.id.toString())
        put("_remote_file_path", file.path)
        put("_remote_protocol", protocol)
    }

    private fun List<RemoteFile>.filterBrowsableFiles(): List<RemoteFile> = filter { file ->
        file.isDirectory || file.hasBrowsableVideoExtension()
    }

    private fun RemoteFile.hasBrowsableVideoExtension(): Boolean {
        val extension = name.substringAfterLast('.', missingDelimiterValue = "")
        if (extension.isBlank()) return false
        return extension.lowercase() in BROWSABLE_VIDEO_EXTENSIONS
    }

    private fun String.ensureLeadingSlash(): String = if (startsWith('/')) this else "/$this"

    private fun String.ensureTrailingSlash(): String = if (endsWith('/')) this else "$this/"

    private fun buildSmbFileUrl(
        server: RemoteServer,
        file: RemoteFile,
    ): String {
        val sharePath = SmbClient.resolveSharePath(
            serverPath = server.path,
            path = file.path,
        )
        val relativePath = sharePath.relativePath.replace('\\', '/').trim('/')
        val uriPath = buildList {
            add(sharePath.shareName)
            if (relativePath.isNotBlank()) add(relativePath)
        }.joinToString(separator = "/")
        return Uri.Builder()
            .scheme("smb")
            .encodedAuthority("${server.host}:${server.port ?: DEFAULT_SMB_PORT}")
            .path(uriPath)
            .build()
            .toString()
    }

    companion object {
        private const val REACHABILITY_TIMEOUT_MS = 3_000
        private const val DEFAULT_SMB_PORT = 445
        val BROWSABLE_VIDEO_EXTENSIONS = setOf(
            "3gp",
            "avi",
            "flv",
            "m2ts",
            "m4v",
            "mkv",
            "mov",
            "mp4",
            "mts",
            "ts",
            "webm",
            "wmv",
        )
    }
}
