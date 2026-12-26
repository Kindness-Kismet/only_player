package one.only.player.settings.screens.mcp

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.only.player.core.data.mcp.LocalMcpServerManager
import one.only.player.core.data.mcp.McpClientRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.LocalMcpServerConfig
import one.only.player.core.model.LocalMcpServerState
import one.only.player.core.model.McpPreferences
import one.only.player.core.model.McpProbeResult
import one.only.player.core.model.McpServerConfig
import one.only.player.core.model.McpTransport

@HiltViewModel
class McpPreferencesViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val localMcpServerManager: LocalMcpServerManager,
    private val mcpClientRepository: McpClientRepository,
) : ViewModel() {

    private val probeJobs = mutableMapOf<String, Job>()
    private val internalState = MutableStateFlow(
        McpPreferencesUiState(
            preferences = preferencesRepository.applicationPreferences.value.mcpPreferences,
            localServerState = localMcpServerManager.state.value,
        ),
    )
    val uiState: StateFlow<McpPreferencesUiState> = internalState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { appPreferences ->
                internalState.update { it.copy(preferences = appPreferences.mcpPreferences) }
            }
        }
        viewModelScope.launch {
            localMcpServerManager.state.collect { serverState ->
                internalState.update { it.copy(localServerState = serverState) }
            }
        }
    }

    fun refreshLocalEndpoints() {
        localMcpServerManager.refreshEndpoints()
    }

    fun retryLocalServer() {
        localMcpServerManager.retryStart()
    }

    fun switchToAvailablePort() {
        viewModelScope.launch {
            val current = internalState.value.preferences.localServer
            val available = localMcpServerManager.findAvailablePort(
                preferredPort = current.port,
                shouldAllowLanAccess = current.shouldAllowLanAccess,
            ) ?: return@launch
            updateLocalConfig { it.copy(port = available, isEnabled = true) }
        }
    }

    fun toggleLocalServer(isEnabled: Boolean) {
        updateLocalConfig { it.copy(isEnabled = isEnabled) }
    }

    fun updateLocalPort(port: Int) {
        updateLocalConfig { it.copy(port = port).normalized() }
    }

    fun toggleLocalLanAccess(shouldAllow: Boolean) {
        updateLocalConfig { it.copy(shouldAllowLanAccess = shouldAllow) }
    }

    fun updateLocalToken(token: String) {
        updateLocalConfig { it.copy(bearerToken = token.trim()) }
    }

    fun generateRandomToken(): String {
        val bytes = ByteArray(18)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    fun isValidEndpointUrl(rawUrl: String): Boolean = mcpClientRepository.isValidEndpointUrl(rawUrl)

    fun hasDuplicateUrl(
        rawUrl: String,
        excludingId: String?,
    ): Boolean {
        val target = rawUrl.trim().trimEnd('/')
        if (target.isEmpty()) return false
        return internalState.value.preferences.externalServers.any { server ->
            server.id != excludingId && server.normalizedUrl().equals(target, ignoreCase = true)
        }
    }

    fun saveExternalServer(
        editingId: String?,
        name: String,
        url: String,
        transport: McpTransport,
        bearerToken: String,
        customHeaders: Map<String, String>,
    ) {
        val server = McpServerConfig(
            id = editingId ?: UUID.randomUUID().toString(),
            name = name.trim(),
            url = url.trim(),
            transport = transport,
            bearerToken = bearerToken.trim(),
            customHeaders = customHeaders,
            isEnabled = internalState.value.preferences.externalServers
                .firstOrNull { it.id == editingId }
                ?.isEnabled
                ?: true,
        )
        if (!server.isValid() || !isValidEndpointUrl(server.url)) return

        cancelProbe(server.id)
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { current ->
                val existing = current.mcpPreferences.externalServers
                val updated = if (editingId == null) {
                    existing + server
                } else {
                    existing.map { if (it.id == editingId) server else it }
                }
                current.copy(mcpPreferences = current.mcpPreferences.copy(externalServers = updated))
            }
        }
        internalState.update { state ->
            state.copy(
                probingServerIds = state.probingServerIds - server.id,
                probeResults = state.probeResults - server.id,
            )
        }
    }

    fun toggleExternalServer(serverId: String) {
        val willDisable = internalState.value.preferences.externalServers
            .firstOrNull { it.id == serverId }
            ?.isEnabled == true
        if (willDisable) {
            cancelProbe(serverId)
        }
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { current ->
                val updated = current.mcpPreferences.externalServers.map { server ->
                    if (server.id == serverId) server.copy(isEnabled = !server.isEnabled) else server
                }
                current.copy(mcpPreferences = current.mcpPreferences.copy(externalServers = updated))
            }
        }
        if (willDisable) {
            internalState.update { state ->
                state.copy(probingServerIds = state.probingServerIds - serverId)
            }
        }
    }

    fun deleteExternalServer(serverId: String) {
        cancelProbe(serverId)
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { current ->
                val updated = current.mcpPreferences.externalServers.filterNot { it.id == serverId }
                current.copy(mcpPreferences = current.mcpPreferences.copy(externalServers = updated))
            }
        }
        internalState.update { state ->
            state.copy(
                probingServerIds = state.probingServerIds - serverId,
                probeResults = state.probeResults - serverId,
            )
        }
    }

    fun probeExternalServer(server: McpServerConfig) {
        if (server.id in internalState.value.probingServerIds) return
        internalState.update { it.copy(probingServerIds = it.probingServerIds + server.id) }
        val job = viewModelScope.launch {
            val result = mcpClientRepository.probeServer(server)
            val stillExists = internalState.value.preferences.externalServers.any { it.id == server.id }
            internalState.update { state ->
                val nextResults = if (stillExists) state.probeResults + (server.id to result) else state.probeResults - server.id
                state.copy(
                    probingServerIds = state.probingServerIds - server.id,
                    probeResults = nextResults,
                )
            }
            probeJobs.remove(server.id)
        }
        probeJobs[server.id] = job
    }

    private fun cancelProbe(serverId: String) {
        probeJobs.remove(serverId)?.cancel()
    }

    private fun updateLocalConfig(transform: (LocalMcpServerConfig) -> LocalMcpServerConfig) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { current ->
                val updatedLocal = transform(current.mcpPreferences.localServer).normalized()
                current.copy(mcpPreferences = current.mcpPreferences.copy(localServer = updatedLocal))
            }
        }
    }
}

@Stable
data class McpPreferencesUiState(
    val preferences: McpPreferences = McpPreferences(),
    val localServerState: LocalMcpServerState = LocalMcpServerState.Stopped,
    val probingServerIds: Set<String> = emptySet(),
    val probeResults: Map<String, McpProbeResult> = emptyMap(),
)
