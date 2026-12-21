package one.only.player.feature.videopicker.screens.history

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.data.remote.RemoteMediaResolver
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.data.repository.RemoteServerRepository
import one.only.player.core.domain.GetWatchHistoryUseCase
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Video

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
    private val connectingVideoUri = MutableStateFlow<String?>(null)
    private val initialPreferences = preferencesRepository.applicationPreferences.value
    private val initialPlayerPreferences = preferencesRepository.playerPreferences.value

    val uiState = combine(
        combine(getWatchHistoryUseCase(), searchQuery, ::Pair),
        combine(
            preferencesRepository.applicationPreferences,
            preferencesRepository.playerPreferences,
            ::Pair,
        ),
        combine(openTarget, openMessage, connectingVideoUri, ::Triple),
    ) { historyState, preferencesState, overlayState ->
        val (videos, query) = historyState
        val (preferences, playerPreferences) = preferencesState
        val (target, message, connectingUri) = overlayState
        val normalizedQuery = query.trim()
        val visibleVideos = if (normalizedQuery.isBlank()) {
            videos
        } else {
            videos.filter { video ->
                video.displayName.contains(normalizedQuery, ignoreCase = true) ||
                    video.nameWithExtension.contains(normalizedQuery, ignoreCase = true) ||
                    video.parentPath.substringAfterLast('/').contains(normalizedQuery, ignoreCase = true)
            }
        }
        HistoryUiState(
            videos = visibleVideos,
            searchQuery = query,
            preferences = preferences,
            playerPreferences = playerPreferences,
            openTarget = target,
            openMessage = message,
            connectingVideoUri = connectingUri,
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

    // 远程条目重开：先查服务器配置与可达性，不可达时留在历史页提示；通过后再重建播放地址
    private fun openRemoteVideo(video: Video) {
        val remoteInfo = video.remoteInfo ?: return
        if (connectingVideoUri.value != null) return
        connectingVideoUri.value = video.uriString
        viewModelScope.launch(ioDispatcher) {
            try {
                val server = remoteServerRepository.getById(remoteInfo.serverId)
                if (server == null) {
                    openMessage.value = HistoryOpenMessage.ServerRemoved
                    return@launch
                }
                if (!remoteMediaResolver.isServerReachable(server)) {
                    val serverName = server.name.takeIf { it.isNotBlank() } ?: server.host
                    openMessage.value = HistoryOpenMessage.ServerUnreachable(serverName)
                    return@launch
                }
                val file = remoteMediaResolver.buildPlaybackFile(server, remoteInfo.filePath)
                openTarget.value = HistoryRemoteOpenTarget(
                    uri = Uri.parse(remoteMediaResolver.buildPlayUrl(server, file)),
                    headers = remoteMediaResolver.buildAuthHeaders(server, file),
                )
            } finally {
                connectingVideoUri.value = null
            }
        }
    }
}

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
    val videos: List<Video> = emptyList(),
    val searchQuery: String = "",
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val playerPreferences: PlayerPreferences = PlayerPreferences(),
    val openTarget: HistoryRemoteOpenTarget? = null,
    val openMessage: HistoryOpenMessage? = null,
    val connectingVideoUri: String? = null,
)

sealed interface HistoryUiEvent {
    data class UpdateSearchQuery(val value: String) : HistoryUiEvent
    data class Remove(val video: Video) : HistoryUiEvent
    data object Clear : HistoryUiEvent
    data class OpenRemoteVideo(val video: Video) : HistoryUiEvent
    data object ConsumeOpenTarget : HistoryUiEvent
    data object ConsumeOpenMessage : HistoryUiEvent
}
