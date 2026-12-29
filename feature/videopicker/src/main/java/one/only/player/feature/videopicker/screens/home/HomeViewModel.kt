package one.only.player.feature.videopicker.screens.home

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PlaylistRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.AppEntry
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Playlist
import one.only.player.core.model.StoragePath
import one.only.player.core.ui.base.DataState

@HiltViewModel
class HomeViewModel @Inject constructor(
    mediaRepository: MediaRepository,
    playlistRepository: PlaylistRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val recentFolders = combine(
        mediaRepository.observeFolderSummaries(),
        preferencesRepository.applicationPreferences.map { it.excludeFolders to it.isRecycleBinEnabled }.distinctUntilChanged(),
    ) { folders, (excluded, recycleEnabled) ->
        // 先过滤再截取，隐藏目录不能占用首页名额。
        folders.asSequence().filterNot { excluded.any(it.path::isInside) }.mapNotNull { folder ->
            val count = if (recycleEnabled) folder.total - folder.recycled else folder.total
            if (count > 0) RecentFolder(folder.path, folder.modified, count) else null
        }.take(2).toList()
    }

    val library = combine(recentFolders, playlistRepository.observePlaylists()) { folders, playlists ->
        HomeLibrary(folders, playlists.take(2))
    }.map<HomeLibrary, DataState<HomeLibrary>> { DataState.Success(it) }
        .catch { error ->
            Logger.error("HomeViewModel", "Failed to load the home library", error)
            emit(DataState.Error(error))
        }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DataState.Loading)

    fun onEvent(event: HomeEvent) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { preferences ->
                val shortcuts = preferences.homeShortcuts
                when (event) {
                    is HomeEvent.Assign -> preferences.copy(homeShortcuts = shortcuts.assign(event.slot, event.entry, preferences.isRecycleBinEnabled))
                    is HomeEvent.UpdateView -> event.transform(preferences)
                }
            }
        }
    }
}

@Stable
data class HomeLibrary(
    val folders: List<RecentFolder>,
    val playlists: List<Playlist>,
)

data class RecentFolder(
    val path: StoragePath,
    val modifiedMs: Long,
    val count: Int,
)

sealed interface HomeEvent {
    data class Assign(val slot: Int, val entry: AppEntry) : HomeEvent
    data class UpdateView(val transform: (ApplicationPreferences) -> ApplicationPreferences) : HomeEvent
}
