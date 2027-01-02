package one.only.player.feature.videopicker.screens.history

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.PlaybackProgressLog
import one.only.player.core.data.remote.RemoteMediaResolver
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.data.repository.RemoteServerRepository
import one.only.player.core.domain.GetWatchHistoryUseCase
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.RemoteFile
import one.only.player.core.model.RemoteVideoInfo
import one.only.player.core.model.ServerProtocol
import one.only.player.core.model.Video
import one.only.player.feature.videopicker.extensions.remoteThumbnailCacheIdentity

@HiltViewModel
class HistoryViewModel @Inject constructor(
    getWatchHistoryUseCase: GetWatchHistoryUseCase,
    private val mediaRepository: MediaRepository,
    private val remoteServerRepository: RemoteServerRepository,
    private val remoteMediaResolver: RemoteMediaResolver,
    preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
    @Dispatcher(DispatcherType.Default) defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val openTarget = MutableStateFlow<HistoryRemoteOpenTarget?>(null)
    private val openMessage = MutableStateFlow<HistoryOpenMessage?>(null)
    private val connectingState = MutableStateFlow<HistoryConnectingState?>(null)
    private val initialPreferences = preferencesRepository.applicationPreferences.value
    private val initialPlayerPreferences = preferencesRepository.playerPreferences.value
    private var openRemoteJob: Job? = null

    val uiState = combine(
        combine(getWatchHistoryUseCase(), searchQuery, remoteServerRepository.getAll(), ::Triple),
        combine(
            preferencesRepository.applicationPreferences,
            preferencesRepository.playerPreferences,
            ::Pair,
        ),
        combine(openTarget, openMessage, connectingState, ::Triple),
    ) { historyState, preferencesState, overlayState ->
        val (allVideos, query, servers) = historyState
        val (preferences, playerPreferences) = preferencesState
        val (target, message, connecting) = overlayState
        val normalizedQuery = query.trim()
        val visibleVideos = if (normalizedQuery.isBlank()) {
            allVideos
        } else {
            allVideos.filter { video -> video.matchesSearch(normalizedQuery) }
        }
        val serverById = servers.associateBy { it.id }
        val serverCacheIdentities = servers.associate { it.id to it.remoteThumbnailCacheIdentity() }
        val remoteThumbnails = visibleVideos.mapNotNull { video ->
            val info = video.remoteInfo ?: return@mapNotNull null
            val server = serverById[info.serverId]?.takeIf { it.protocol == info.protocol } ?: return@mapNotNull null
            val file = remoteMediaResolver.buildPlaybackFile(server, info.filePath)
            video.uriString to HistoryRemoteThumbnail(
                file = file,
                documentId = remoteMediaResolver.buildDocumentId(server, file.path),
                cacheIdentity = serverCacheIdentities.getValue(server.id),
            )
        }.toMap()
        HistoryUiState(
            hasLoaded = true,
            videos = visibleVideos,
            remoteThumbnails = remoteThumbnails,
            totalCount = allVideos.size,
            searchQuery = query,
            preferences = preferences,
            playerPreferences = playerPreferences,
            openTarget = target,
            openMessage = message,
            connectingState = connecting,
        )
    }.flowOn(defaultDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState(
            preferences = initialPreferences,
            playerPreferences = initialPlayerPreferences,
        ),
    )

    fun onEvent(event: HistoryUiEvent) {
        when (event) {
            is HistoryUiEvent.UpdateSearchQuery -> searchQuery.value = event.value
            is HistoryUiEvent.Remove -> remove(event.video)
            HistoryUiEvent.Clear -> clear()
            is HistoryUiEvent.OpenRemoteVideo -> openRemoteVideo(event.video)
            HistoryUiEvent.CancelConnecting -> cancelConnecting()
            HistoryUiEvent.ConsumeOpenTarget -> openTarget.value = null
            HistoryUiEvent.ConsumeOpenMessage -> openMessage.value = null
        }
    }

    private fun remove(video: Video) {
        viewModelScope.launch {
            mediaRepository.clearMediumLastPlayedTime(video.uriString)
        }
    }

    private fun clear() {
        viewModelScope.launch {
            mediaRepository.clearAllLastPlayedTimes()
        }
    }

    private fun cancelConnecting() {
        openRemoteJob?.cancel()
        openRemoteJob = null
        connectingState.value = null
    }

    // 远程条目重开：先查服务器配置与可达性，不可达时留在历史页提示；通过后再重建播放地址
    private fun openRemoteVideo(video: Video) {
        val remoteInfo = video.remoteInfo ?: return
        if (connectingState.value != null) return
        PlaybackProgressLog.event(
            "history.remote.open",
            "stateId=${PlaybackProgressLog.mediaId(video.uriString)} positionMs=${video.playbackPosition} " +
                "lastPlayedTimeMs=${video.lastPlayedAt?.time} resume=${uiState.value.playerPreferences.resume}",
        )
        val initialLabel = remoteInfo.formatServerSourceLabel(includeAddress = true)?.let { label ->
            "${remoteInfo.protocol.displayLabel()} · $label"
        }
        connectingState.value = HistoryConnectingState(
            videoUri = video.uriString,
            serverLabel = initialLabel,
        )
        openRemoteJob = viewModelScope.launch(ioDispatcher) {
            try {
                val server = remoteServerRepository.getById(remoteInfo.serverId)
                if (server == null) {
                    openMessage.value = HistoryOpenMessage.ServerRemoved
                    return@launch
                }
                val serverName = server.name.takeIf { it.isNotBlank() } ?: server.host
                connectingState.value = HistoryConnectingState(
                    videoUri = video.uriString,
                    serverLabel = "${server.protocol.displayLabel()} · $serverName",
                )
                if (!remoteMediaResolver.isServerReachable(server)) {
                    openMessage.value = HistoryOpenMessage.ServerUnreachable(serverName)
                    return@launch
                }
                val file = remoteMediaResolver.buildPlaybackFile(server, remoteInfo.filePath)
                openTarget.value = HistoryRemoteOpenTarget(
                    uri = Uri.parse(remoteMediaResolver.buildPlayUrl(server, file)),
                    headers = remoteMediaResolver.buildAuthHeaders(server, file),
                )
            } catch (exception: CancellationException) {
                throw exception
            } finally {
                connectingState.value = null
                openRemoteJob = null
            }
        }
    }
}

data class HistoryRemoteThumbnail(
    val file: RemoteFile,
    val documentId: String,
    val cacheIdentity: String,
)

data class HistoryConnectingState(
    val videoUri: String,
    val serverLabel: String?,
)

data class HistoryRemoteOpenTarget(
    val uri: Uri,
    val headers: Map<String, String>,
)

sealed interface HistoryOpenMessage {
    data object ServerRemoved : HistoryOpenMessage
    data class ServerUnreachable(val serverName: String) : HistoryOpenMessage
}

@Stable
data class HistoryUiState(
    val hasLoaded: Boolean = false,
    val videos: List<Video> = emptyList(),
    val remoteThumbnails: Map<String, HistoryRemoteThumbnail> = emptyMap(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val playerPreferences: PlayerPreferences = PlayerPreferences(),
    val openTarget: HistoryRemoteOpenTarget? = null,
    val openMessage: HistoryOpenMessage? = null,
    val connectingState: HistoryConnectingState? = null,
)

sealed interface HistoryUiEvent {
    data class UpdateSearchQuery(val value: String) : HistoryUiEvent
    data class Remove(val video: Video) : HistoryUiEvent
    data object Clear : HistoryUiEvent
    data class OpenRemoteVideo(val video: Video) : HistoryUiEvent
    data object CancelConnecting : HistoryUiEvent
    data object ConsumeOpenTarget : HistoryUiEvent
    data object ConsumeOpenMessage : HistoryUiEvent
}

private fun Video.matchesSearch(query: String): Boolean {
    if (displayName.contains(query, ignoreCase = true)) return true
    if (nameWithExtension.contains(query, ignoreCase = true)) return true
    if (parentPath.substringAfterLast('/').contains(query, ignoreCase = true)) return true
    val info = remoteInfo ?: return false
    return info.displayServerName?.contains(query, ignoreCase = true) == true ||
        info.serverAddress?.contains(query, ignoreCase = true) == true ||
        info.protocol.displayLabel().contains(query, ignoreCase = true)
}

internal fun RemoteVideoInfo.formatServerSourceLabel(
    includeAddress: Boolean = false,
): String? {
    val name = displayServerName ?: return null
    val address = serverAddress
    return if (includeAddress && address != null && !address.equals(name, ignoreCase = true)) {
        "$name ($address)"
    } else {
        name
    }
}

internal fun ServerProtocol.displayLabel(): String = when (this) {
    ServerProtocol.WEBDAV -> "WebDAV"
    ServerProtocol.SMB -> "SMB"
    ServerProtocol.FTP -> "FTP"
}
