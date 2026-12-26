package one.only.player.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class McpTransport {
    STREAMABLE_HTTP,
    SSE,
}

@Serializable
data class McpServerConfig(
    val id: String,
    val name: String,
    val url: String,
    val transport: McpTransport = McpTransport.STREAMABLE_HTTP,
    val bearerToken: String = "",
    val customHeaders: Map<String, String> = emptyMap(),
    val isEnabled: Boolean = true,
) {
    fun normalizedUrl(): String = url.trim().trimEnd('/')

    fun isValid(): Boolean {
        val trimmedName = name.trim()
        val trimmedUrl = url.trim()
        val hasHttpScheme = trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true)
        return trimmedName.isNotEmpty() && hasHttpScheme && trimmedUrl.length > "http://".length
    }
}

@Serializable
data class LocalMcpServerConfig(
    val isEnabled: Boolean = false,
    val port: Int = DEFAULT_PORT,
    val shouldAllowLanAccess: Boolean = false,
    val bearerToken: String = "",
) {
    fun normalized(): LocalMcpServerConfig = copy(
        port = port.coerceIn(MIN_PORT, MAX_PORT),
        bearerToken = bearerToken.trim(),
    )

    companion object {
        const val DEFAULT_PORT = 18765
        const val MIN_PORT = 1024
        const val MAX_PORT = 65535
    }
}

@Serializable
data class McpPreferences(
    val localServer: LocalMcpServerConfig = LocalMcpServerConfig(),
    val externalServers: List<McpServerConfig> = emptyList(),
)

data class McpToolInfo(
    val name: String,
    val description: String = "",
)

enum class McpProbeFailureReason {
    INVALID_CONFIG,
    TIMEOUT,
    CONNECTION_REFUSED,
    UNAUTHORIZED,
    HTTP_ERROR,
    INVALID_RESPONSE,
    NETWORK_ERROR,
}

sealed interface McpProbeResult {
    data class Connected(
        val serverName: String,
        val protocolVersion: String,
        val tools: List<McpToolInfo>,
    ) : McpProbeResult

    data class Failed(
        val reason: McpProbeFailureReason,
        val detail: String = "",
    ) : McpProbeResult
}

enum class LocalMcpServerErrorReason {
    PORT_IN_USE,
    START_FAILED,
}

sealed interface LocalMcpServerState {
    data object Stopped : LocalMcpServerState

    data class Running(
        val loopbackUrl: String,
        val lanUrls: List<String>,
        val port: Int,
    ) : LocalMcpServerState

    data class Error(
        val reason: LocalMcpServerErrorReason,
        val port: Int,
        val detail: String = "",
    ) : LocalMcpServerState
}
