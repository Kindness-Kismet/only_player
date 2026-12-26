package one.only.player.core.data.mcp

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.model.McpProbeFailureReason
import one.only.player.core.model.McpProbeResult
import one.only.player.core.model.McpServerConfig
import one.only.player.core.model.McpToolInfo

interface McpClientRepository {
    suspend fun probeServer(config: McpServerConfig): McpProbeResult
    fun isValidEndpointUrl(rawUrl: String): Boolean
}

@Singleton
class HttpMcpClientRepository @Inject constructor(
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : McpClientRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    override fun isValidEndpointUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
        return parsed.scheme.equals("http", ignoreCase = true) ||
            parsed.scheme.equals("https", ignoreCase = true)
    }

    override suspend fun probeServer(config: McpServerConfig): McpProbeResult = withContext(ioDispatcher) {
        if (!config.isValid() || !isValidEndpointUrl(config.url)) {
            return@withContext McpProbeResult.Failed(McpProbeFailureReason.INVALID_CONFIG)
        }

        try {
            val initBody = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", 1)
                put("method", "initialize")
                put(
                    "params",
                    buildJsonObject {
                        put("protocolVersion", MCP_PROTOCOL_VERSION)
                        put("capabilities", buildJsonObject {})
                        put(
                            "clientInfo",
                            buildJsonObject {
                                put("name", "Only Player")
                                put("version", "2.0.8")
                            },
                        )
                    },
                )
            }
            val initOutcome = postJsonRpc(config = config, payload = initBody, sessionId = null)
            if (initOutcome.failure != null) {
                return@withContext initOutcome.failure
            }

            val initResult = initOutcome.result?.jsonObject
                ?: return@withContext McpProbeResult.Failed(McpProbeFailureReason.INVALID_RESPONSE)
            val serverInfo = initResult["serverInfo"]?.jsonObject
            val serverName = serverInfo?.get("name")?.jsonPrimitive?.contentOrNull
                ?.takeIf(String::isNotBlank)
                ?: config.name
            val protocolVersion = initResult["protocolVersion"]?.jsonPrimitive?.contentOrNull
                ?.takeIf(String::isNotBlank)
                ?: MCP_PROTOCOL_VERSION

            // 发送 initialized 通知；部分无状态服务端不要求返回内容，忽略非致命响应。
            val initializedNotification = buildJsonObject {
                put("jsonrpc", "2.0")
                put("method", "notifications/initialized")
            }
            runCatching { postJsonRpc(config = config, payload = initializedNotification, sessionId = initOutcome.sessionId) }

            val toolsBody = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", 2)
                put("method", "tools/list")
                put("params", buildJsonObject {})
            }
            val toolsOutcome = postJsonRpc(config = config, payload = toolsBody, sessionId = initOutcome.sessionId)
            val tools = toolsOutcome.result?.jsonObject?.get("tools")?.jsonArray?.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
                    ?: return@mapNotNull null
                val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                McpToolInfo(name = name, description = description)
            }.orEmpty()

            McpProbeResult.Connected(
                serverName = serverName,
                protocolVersion = protocolVersion,
                tools = tools,
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IllegalArgumentException) {
            Logger.error(TAG, "Invalid MCP request header or URL for ${config.name}", exception)
            McpProbeResult.Failed(McpProbeFailureReason.INVALID_CONFIG)
        } catch (exception: SocketTimeoutException) {
            Logger.error(TAG, "MCP probe timed out for ${config.name}", exception)
            McpProbeResult.Failed(McpProbeFailureReason.TIMEOUT)
        } catch (exception: ConnectException) {
            Logger.error(TAG, "MCP probe connection refused for ${config.name}", exception)
            McpProbeResult.Failed(McpProbeFailureReason.CONNECTION_REFUSED)
        } catch (exception: Exception) {
            Logger.error(TAG, "Failed to probe MCP server ${config.name}", exception)
            McpProbeResult.Failed(McpProbeFailureReason.NETWORK_ERROR)
        }
    }

    private fun postJsonRpc(
        config: McpServerConfig,
        payload: JsonObject,
        sessionId: String?,
    ): RpcOutcome {
        val parsedUrl = config.url.trim().toHttpUrlOrNull()
            ?: return RpcOutcome(failure = McpProbeResult.Failed(McpProbeFailureReason.INVALID_CONFIG))
        val requestBuilder = Request.Builder()
            .url(parsedUrl)
            .header("Accept", "application/json, text/event-stream")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))

        if (config.bearerToken.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${config.bearerToken.trim()}")
        }
        if (!sessionId.isNullOrBlank()) {
            requestBuilder.header("Mcp-Session-Id", sessionId)
        }
        config.customHeaders.forEach { (key, value) ->
            val trimmedKey = key.trim()
            if (trimmedKey.isNotEmpty()) {
                requestBuilder.header(trimmedKey, value.trim())
            }
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val responseSessionId = response.header("Mcp-Session-Id") ?: sessionId
            val rawBody = response.body.string()
            if (!response.isSuccessful) {
                val failure = when (response.code) {
                    401, 403 -> McpProbeResult.Failed(
                        reason = McpProbeFailureReason.UNAUTHORIZED,
                        detail = response.code.toString(),
                    )

                    else -> McpProbeResult.Failed(
                        reason = McpProbeFailureReason.HTTP_ERROR,
                        detail = response.code.toString(),
                    )
                }
                return RpcOutcome(sessionId = responseSessionId, failure = failure)
            }
            if (rawBody.isBlank()) {
                return RpcOutcome(sessionId = responseSessionId)
            }

            val jsonBody = extractJsonPayload(rawBody, response.header("Content-Type"))
                ?: return RpcOutcome(
                    sessionId = responseSessionId,
                    failure = McpProbeResult.Failed(McpProbeFailureReason.INVALID_RESPONSE),
                )
            val parsed = json.parseToJsonElement(jsonBody).jsonObject
            val rpcError = parsed["error"]?.jsonObject
            if (rpcError != null) {
                val message = (rpcError["message"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                return RpcOutcome(
                    sessionId = responseSessionId,
                    failure = McpProbeResult.Failed(McpProbeFailureReason.INVALID_RESPONSE, detail = message),
                )
            }
            return RpcOutcome(
                result = parsed["result"],
                sessionId = responseSessionId,
            )
        }
    }

    private fun extractJsonPayload(
        rawBody: String,
        contentType: String?,
    ): String? {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) return trimmed
        val isSse = contentType?.contains("text/event-stream", ignoreCase = true) == true ||
            trimmed.contains("data:")
        if (!isSse) return null
        return trimmed.lineSequence()
            .map(String::trim)
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .lastOrNull { it.startsWith("{") }
    }

    private data class RpcOutcome(
        val result: JsonElement? = null,
        val sessionId: String? = null,
        val failure: McpProbeResult.Failed? = null,
    )

    companion object {
        private const val TAG = "HttpMcpClient"
        private const val TIMEOUT_SECONDS = 10L
        private const val MCP_PROTOCOL_VERSION = "2025-03-26"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
