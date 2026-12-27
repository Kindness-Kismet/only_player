package one.only.player.core.data.mcp

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.BindException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.LocalMcpServerConfig
import one.only.player.core.model.LocalMcpServerErrorReason
import one.only.player.core.model.LocalMcpServerState

@Singleton
class LocalMcpServerManager @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serverMutex = Mutex()
    private val clientSemaphore = Semaphore(MAX_CONCURRENT_CLIENTS)
    private val internalState = MutableStateFlow<LocalMcpServerState>(LocalMcpServerState.Stopped)
    val state: StateFlow<LocalMcpServerState> = internalState.asStateFlow()

    @Volatile
    private var activeSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val isEnabled = MutableStateFlow(false)

    init {
        applicationScope.launch(ioDispatcher) {
            combine(isEnabled, preferencesRepository.applicationPreferences) { enabled, preferences ->
                if (enabled) preferences.mcpPreferences.localServer.normalized() else null
            }.distinctUntilChanged().collect { config -> reconcileServer(config) }
        }
    }

    fun setEnabled(enabled: Boolean) {
        isEnabled.value = enabled
    }

    fun retryStart() {
        applicationScope.launch(ioDispatcher) {
            val config = preferencesRepository.applicationPreferences.value.mcpPreferences.localServer.normalized()
            reconcileServer(config)
        }
    }

    fun refreshEndpoints() {
        applicationScope.launch(ioDispatcher) {
            serverMutex.withLock {
                val running = internalState.value as? LocalMcpServerState.Running ?: return@withLock
                val config = preferencesRepository.applicationPreferences.value.mcpPreferences.localServer.normalized()
                val lanUrls = if (config.shouldAllowLanAccess) {
                    discoverLanIpv4Addresses().map { ip -> "http://$ip:${running.port}$MCP_ENDPOINT_PATH" }
                } else {
                    emptyList()
                }
                internalState.value = running.copy(lanUrls = lanUrls)
            }
        }
    }

    suspend fun findAvailablePort(
        preferredPort: Int,
        shouldAllowLanAccess: Boolean,
    ): Int? = withContext(ioDispatcher) {
        val bindHost = if (shouldAllowLanAccess) "0.0.0.0" else "127.0.0.1"
        val startPort = (preferredPort + 1).coerceIn(LocalMcpServerConfig.MIN_PORT, LocalMcpServerConfig.MAX_PORT)
        val endPort = (startPort + PORT_SCAN_WINDOW).coerceAtMost(LocalMcpServerConfig.MAX_PORT)
        for (candidate in startPort..endPort) {
            if (isPortBindable(bindHost, candidate)) return@withContext candidate
        }
        runCatching {
            ServerSocket().use { probe ->
                probe.reuseAddress = true
                probe.bind(InetSocketAddress(InetAddress.getByName(bindHost), 0))
                probe.localPort.takeIf { it in LocalMcpServerConfig.MIN_PORT..LocalMcpServerConfig.MAX_PORT }
            }
        }.getOrNull()
    }

    private fun isPortBindable(
        bindHost: String,
        port: Int,
    ): Boolean = runCatching {
        ServerSocket().use { probe ->
            probe.reuseAddress = true
            probe.bind(InetSocketAddress(InetAddress.getByName(bindHost), port))
        }
        true
    }.getOrDefault(false)

    private suspend fun reconcileServer(config: LocalMcpServerConfig?) {
        serverMutex.withLock {
            val hadPreviousSocket = activeSocket != null
            stopServerLocked()
            if (config == null || !isEnabled.value) {
                internalState.value = LocalMcpServerState.Stopped
                return
            }

            try {
                val bindHost = if (config.shouldAllowLanAccess) "0.0.0.0" else "127.0.0.1"
                val socket = bindServerSocket(
                    bindHost = bindHost,
                    port = config.port,
                    allowTransientRetry = hadPreviousSocket,
                )
                activeSocket = socket
                val loopbackUrl = "http://127.0.0.1:${config.port}$MCP_ENDPOINT_PATH"
                val lanUrls = if (config.shouldAllowLanAccess) {
                    discoverLanIpv4Addresses().map { ip -> "http://$ip:${config.port}$MCP_ENDPOINT_PATH" }
                } else {
                    emptyList()
                }
                internalState.value = LocalMcpServerState.Running(
                    loopbackUrl = loopbackUrl,
                    lanUrls = lanUrls,
                    port = config.port,
                )
                Logger.info(TAG, "Local MCP server listening on $bindHost:${config.port}")

                serverJob = applicationScope.launch(ioDispatcher) {
                    while (isActive && !socket.isClosed) {
                        val client = try {
                            socket.accept()
                        } catch (exception: IOException) {
                            if (!socket.isClosed) {
                                Logger.error(TAG, "Local MCP accept failed", exception)
                            }
                            break
                        }
                        clients.add(client)
                        launch(ioDispatcher) {
                            try {
                                clientSemaphore.withPermit { handleClient(client, config) }
                            } catch (exception: IOException) {
                                if (isActive) Logger.error(TAG, "Local MCP client failed", exception)
                            }
                        }.invokeOnCompletion {
                            clients.remove(client)
                            runCatching { client.close() }
                        }
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: BindException) {
                Logger.error(TAG, "Port ${config.port} already in use for local MCP server", exception)
                stopServerLocked()
                internalState.value = LocalMcpServerState.Error(
                    reason = LocalMcpServerErrorReason.PORT_IN_USE,
                    port = config.port,
                    detail = exception.message.orEmpty(),
                )
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to start local MCP server on port ${config.port}", exception)
                stopServerLocked()
                internalState.value = LocalMcpServerState.Error(
                    reason = LocalMcpServerErrorReason.START_FAILED,
                    port = config.port,
                    detail = exception.message.orEmpty(),
                )
            }
        }
    }

    private suspend fun bindServerSocket(
        bindHost: String,
        port: Int,
        allowTransientRetry: Boolean,
    ): ServerSocket {
        val attempts = if (allowTransientRetry) REBIND_RETRY_ATTEMPTS else 1
        var lastBindError: BindException? = null
        repeat(attempts) { attempt ->
            try {
                return ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(InetAddress.getByName(bindHost), port))
                }
            } catch (exception: BindException) {
                lastBindError = exception
                if (attempt < attempts - 1) {
                    delay(REBIND_RETRY_DELAY_MS)
                }
            }
        }
        throw checkNotNull(lastBindError)
    }

    private suspend fun stopServerLocked() {
        val socket = activeSocket
        activeSocket = null
        if (socket != null) {
            runCatching { socket.close() }
        }
        val job = serverJob
        serverJob = null
        job?.cancel()
        // 取消协程不会中断阻塞中的套接字读取。
        clients.forEach { client -> runCatching { client.close() } }
        job?.join()
    }

    private suspend fun handleClient(
        socket: Socket,
        config: LocalMcpServerConfig,
    ) {
        socket.use { client ->
            client.soTimeout = CLIENT_TIMEOUT_MS
            val parsed = readHttpRequest(BufferedInputStream(client.getInputStream()))
            val response = when (parsed) {
                HttpReadResult.Empty -> return
                HttpReadResult.PayloadTooLarge -> HttpResponse(
                    statusCode = 413,
                    statusText = "Payload Too Large",
                    body = buildJsonObject { put("error", "Payload too large") }.toString(),
                )

                is HttpReadResult.Success -> routeRequest(parsed.request, config)
            }
            writeHttpResponse(client, response)
        }
    }

    private suspend fun routeRequest(
        request: HttpRequest,
        config: LocalMcpServerConfig,
    ): HttpResponse {
        if (request.method == "OPTIONS") {
            return HttpResponse(statusCode = 204, statusText = "No Content", body = "")
        }

        val path = request.path.substringBefore('?')
        if (request.method == "GET" && path == HEALTH_ENDPOINT_PATH) {
            val health = buildJsonObject {
                put("status", "ok")
                put("service", "only-player-mcp")
                put("protocolVersion", MCP_PROTOCOL_VERSION)
            }
            return HttpResponse(statusCode = 200, statusText = "OK", body = health.toString())
        }

        if (config.bearerToken.isNotBlank()) {
            val expected = "Bearer ${config.bearerToken}"
            val actual = request.headers["authorization"]?.trim()
            if (actual != expected) {
                val unauthorized = buildJsonObject {
                    put("error", "Unauthorized")
                }
                return HttpResponse(statusCode = 401, statusText = "Unauthorized", body = unauthorized.toString())
            }
        }

        if (request.method == "DELETE" && path == MCP_ENDPOINT_PATH) {
            return HttpResponse(statusCode = 200, statusText = "OK", body = "{}")
        }

        if (request.method != "POST" || path != MCP_ENDPOINT_PATH) {
            val notFound = buildJsonObject {
                put("error", "Not found")
            }
            return HttpResponse(statusCode = 404, statusText = "Not Found", body = notFound.toString())
        }

        val payload = try {
            json.parseToJsonElement(request.body).jsonObject
        } catch (_: Exception) {
            return jsonRpcErrorResponse(id = null, code = -32700, message = "Parse error")
        }

        val id = payload["id"]
        val method = payload["method"]?.jsonPrimitive?.contentOrNull
            ?: return jsonRpcErrorResponse(id = id, code = -32600, message = "Missing method")
        val params = payload["params"] as? JsonObject

        return when (method) {
            "initialize" -> jsonRpcResultResponse(id = id, result = buildInitializeResult())
            "notifications/initialized" -> HttpResponse(statusCode = 202, statusText = "Accepted", body = "")
            "ping" -> jsonRpcResultResponse(id = id, result = buildJsonObject {})
            "tools/list" -> jsonRpcResultResponse(id = id, result = buildToolsListResult())
            "tools/call" -> handleToolCall(id = id, params = params)
            else -> jsonRpcErrorResponse(id = id, code = -32601, message = "Method not found: $method")
        }
    }

    private fun buildInitializeResult(): JsonObject = buildJsonObject {
        put("protocolVersion", MCP_PROTOCOL_VERSION)
        put(
            "capabilities",
            buildJsonObject {
                put("tools", buildJsonObject {})
            },
        )
        put(
            "serverInfo",
            buildJsonObject {
                put("name", "Only Player")
                put("version", "2.0.8")
            },
        )
    }

    private fun buildToolsListResult(): JsonObject = buildJsonObject {
        put(
            "tools",
            buildJsonArray {
                add(
                    toolSchema(
                        name = "get_app_info",
                        description = "Get Only Player local MCP server status and basic app info",
                    ),
                )
                add(
                    toolSchema(
                        name = "list_videos",
                        description = "List local videos from the media library with optional title filter",
                        properties = buildJsonObject {
                            put(
                                "query",
                                buildJsonObject {
                                    put("type", "string")
                                    put("description", "Optional case-insensitive substring filter on title or path")
                                },
                            )
                            put(
                                "limit",
                                buildJsonObject {
                                    put("type", "integer")
                                    put("description", "Maximum number of items to return (default 20, max 100)")
                                },
                            )
                        },
                    ),
                )
                add(
                    toolSchema(
                        name = "list_folders",
                        description = "List local video folders and item counts",
                    ),
                )
                add(
                    toolSchema(
                        name = "get_settings",
                        description = "Read non-sensitive application and player preferences summary",
                    ),
                )
            },
        )
    }

    private suspend fun handleToolCall(
        id: JsonElement?,
        params: JsonObject?,
    ): HttpResponse {
        val toolName = params?.get("name")?.jsonPrimitive?.contentOrNull
            ?: return jsonRpcErrorResponse(id = id, code = -32602, message = "Missing tool name")
        val arguments = params["arguments"] as? JsonObject

        val resultJson = when (toolName) {
            "get_app_info" -> buildAppInfoToolOutput()
            "list_videos" -> buildVideosToolOutput(arguments)
            "list_folders" -> buildFoldersToolOutput()
            "get_settings" -> buildSettingsToolOutput()
            else -> return jsonRpcErrorResponse(id = id, code = -32602, message = "Unknown tool: $toolName")
        }

        val mcpContent = buildJsonObject {
            put(
                "content",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("type", "text")
                            put("text", resultJson.toString())
                        },
                    )
                },
            )
            put("isError", false)
        }
        return jsonRpcResultResponse(id = id, result = mcpContent)
    }

    private fun buildAppInfoToolOutput(): JsonObject {
        val current = internalState.value
        val appPrefs = preferencesRepository.applicationPreferences.value
        return buildJsonObject {
            put("app", "Only Player")
            put("protocolVersion", MCP_PROTOCOL_VERSION)
            put("configuredExternalServers", appPrefs.mcpPreferences.externalServers.size)
            if (current is LocalMcpServerState.Running) {
                put("endpoint", current.loopbackUrl)
                put("port", current.port)
            }
        }
    }

    private suspend fun buildVideosToolOutput(arguments: JsonObject?): JsonObject {
        val query = arguments?.get("query")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val limit = (arguments?.get("limit")?.jsonPrimitive?.intOrNull ?: 20).coerceIn(1, 100)
        val allVideos = mediaRepository.getVideosFlow().first()
        val filtered = if (query.isEmpty()) {
            allVideos
        } else {
            allVideos.filter { video ->
                video.displayName.contains(query, ignoreCase = true) ||
                    video.path.contains(query, ignoreCase = true)
            }
        }
        return buildJsonObject {
            put("total", filtered.size)
            put(
                "videos",
                buildJsonArray {
                    filtered.take(limit).forEach { video ->
                        add(
                            buildJsonObject {
                                put("name", video.displayName)
                                put("path", video.path)
                                put("durationMs", video.duration)
                                put("sizeBytes", video.size)
                            },
                        )
                    }
                },
            )
        }
    }

    private suspend fun buildFoldersToolOutput(): JsonObject {
        val folders = mediaRepository.getFoldersFlow().first()
        return buildJsonObject {
            put("total", folders.size)
            put(
                "folders",
                buildJsonArray {
                    folders.forEach { folder ->
                        add(
                            buildJsonObject {
                                put("name", folder.name)
                                put("path", folder.path)
                                put("mediaCount", folder.mediaList.size)
                                put("folderCount", folder.folderList.size)
                            },
                        )
                    }
                },
            )
        }
    }

    private fun buildSettingsToolOutput(): JsonObject {
        val app = preferencesRepository.applicationPreferences.value
        val player = preferencesRepository.playerPreferences.value
        return buildJsonObject {
            put("theme", app.themeConfig.name)
            put("iconStyle", app.appIconStyle.name)
            put("mediaViewMode", app.mediaViewMode.name)
            put("controlsLayout", player.controlsLayout.name)
            put("defaultPlaybackSpeed", player.defaultPlaybackSpeed)
            put("seekIncrementSeconds", player.seekIncrement)
            put("preferredSubtitleLanguage", player.preferredSubtitleLanguage)
        }
    }

    private fun toolSchema(
        name: String,
        description: String,
        properties: JsonObject = buildJsonObject {},
    ): JsonObject = buildJsonObject {
        put("name", name)
        put("description", description)
        put(
            "inputSchema",
            buildJsonObject {
                put("type", "object")
                put("properties", properties)
            },
        )
    }

    private fun jsonRpcResultResponse(
        id: JsonElement?,
        result: JsonObject,
    ): HttpResponse {
        val body = buildJsonObject {
            put("jsonrpc", "2.0")
            if (id != null) put("id", id)
            put("result", result)
        }
        return HttpResponse(statusCode = 200, statusText = "OK", body = body.toString())
    }

    private fun jsonRpcErrorResponse(
        id: JsonElement?,
        code: Int,
        message: String,
    ): HttpResponse {
        val body = buildJsonObject {
            put("jsonrpc", "2.0")
            if (id != null) put("id", id)
            put(
                "error",
                buildJsonObject {
                    put("code", code)
                    put("message", message)
                },
            )
        }
        return HttpResponse(statusCode = 200, statusText = "OK", body = body.toString())
    }

    private fun readHttpRequest(input: BufferedInputStream): HttpReadResult {
        val headerBytes = ByteArrayOutputStream()
        var matched = 0
        while (headerBytes.size() < MAX_HEADER_BYTES) {
            val byteRead = input.read()
            if (byteRead == -1) return HttpReadResult.Empty
            headerBytes.write(byteRead)
            matched = when {
                matched == 0 && byteRead == '\r'.code -> 1
                matched == 1 && byteRead == '\n'.code -> 2
                matched == 2 && byteRead == '\r'.code -> 3
                matched == 3 && byteRead == '\n'.code -> 4
                byteRead == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        if (matched != 4) return HttpReadResult.Empty

        val headerText = headerBytes.toString(StandardCharsets.UTF_8.name())
        val lines = headerText.split("\r\n").filter(String::isNotEmpty)
        val requestLine = lines.firstOrNull()?.split(' ') ?: return HttpReadResult.Empty
        if (requestLine.size < 2) return HttpReadResult.Empty

        val headers = mutableMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val colonIndex = line.indexOf(':')
            if (colonIndex > 0) {
                val key = line.substring(0, colonIndex).trim().lowercase(Locale.US)
                val value = line.substring(colonIndex + 1).trim()
                headers[key] = value
            }
        }

        val declaredLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (declaredLength > MAX_BODY_BYTES) return HttpReadResult.PayloadTooLarge
        val contentLength = declaredLength.coerceAtLeast(0)
        val bodyBuffer = ByteArray(contentLength)
        var readTotal = 0
        while (readTotal < contentLength) {
            val count = input.read(bodyBuffer, readTotal, contentLength - readTotal)
            if (count <= 0) break
            readTotal += count
        }

        return HttpReadResult.Success(
            HttpRequest(
                method = requestLine[0].uppercase(Locale.US),
                path = requestLine[1],
                headers = headers,
                body = String(bodyBuffer, 0, readTotal, StandardCharsets.UTF_8),
            ),
        )
    }

    private fun writeHttpResponse(
        socket: Socket,
        response: HttpResponse,
    ) {
        val bodyBytes = response.body.toByteArray(StandardCharsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ${response.statusCode} ${response.statusText}\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Mcp-Protocol-Version: $MCP_PROTOCOL_VERSION\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Headers: Content-Type, Authorization, Mcp-Session-Id\r\n")
            append("Access-Control-Allow-Methods: GET, POST, DELETE, OPTIONS\r\n")
            append("Connection: close\r\n\r\n")
        }
        val output = socket.getOutputStream()
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        if (bodyBytes.isNotEmpty()) {
            output.write(bodyBytes)
        }
        output.flush()
    }

    private fun discoverLanIpv4Addresses(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces()
            ?.toList()
            .orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
            .filter { !it.startsWith("127.") }
            .distinct()
    }.getOrDefault(emptyList())

    private sealed interface HttpReadResult {
        data object Empty : HttpReadResult
        data object PayloadTooLarge : HttpReadResult
        data class Success(val request: HttpRequest) : HttpReadResult
    }

    private data class HttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String,
    )

    private data class HttpResponse(
        val statusCode: Int,
        val statusText: String,
        val body: String,
    )

    companion object {
        private const val TAG = "LocalMcpServer"
        private const val MCP_ENDPOINT_PATH = "/mcp"
        private const val HEALTH_ENDPOINT_PATH = "/health"
        private const val MCP_PROTOCOL_VERSION = "2025-03-26"
        private const val CLIENT_TIMEOUT_MS = 10_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 256 * 1024
        private const val MAX_CONCURRENT_CLIENTS = 16
        private const val PORT_SCAN_WINDOW = 50
        private const val REBIND_RETRY_ATTEMPTS = 4
        private const val REBIND_RETRY_DELAY_MS = 80L
    }
}
