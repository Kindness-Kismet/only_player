package one.only.player.feature.videopicker.screens.profile

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.AppEntry
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.ProfilePreferences

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) defaultDispatcher: CoroutineDispatcher,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val storageSummary = combine(
        mediaRepository.observeFolderSummaries(),
        preferencesRepository.applicationPreferences,
    ) { folders, preferences ->
        val excluded = preferences.excludeFolders
        var videoCount = 0
        var videoBytes = 0L
        var recycledCount = 0
        var recycledBytes = 0L
        folders.asSequence()
            .filterNot { folder -> excluded.any(folder.path::isInside) }
            .forEach { folder ->
                val activeCount = (folder.total - folder.recycled).coerceAtLeast(0)
                val activeBytes = (folder.totalBytes - folder.recycledBytes).coerceAtLeast(0L)
                videoCount += if (preferences.isRecycleBinEnabled) activeCount else folder.total
                videoBytes += if (preferences.isRecycleBinEnabled) activeBytes else folder.totalBytes
                if (preferences.isRecycleBinEnabled) {
                    recycledCount += folder.recycled.coerceAtLeast(0)
                    recycledBytes += folder.recycledBytes.coerceAtLeast(0L)
                }
            }
        val thumbnailBytes = readDirectoryBytes(File(context.filesDir, THUMBNAILS_DIR_NAME))
        ProfileStorageSummary(
            videoCount = videoCount,
            videoBytes = videoBytes,
            thumbnailBytes = thumbnailBytes,
            recycledCount = recycledCount,
            recycledBytes = recycledBytes,
        )
    }.catch { error ->
        Logger.error(TAG, "Failed to load profile storage summary", error)
        emit(ProfileStorageSummary())
    }

    val uiState = combine(
        preferencesRepository.applicationPreferences,
        storageSummary,
    ) { preferences, summary ->
        ProfileUiState(
            preferences = preferences,
            storage = summary,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ProfileUiState(),
        )

    fun onEvent(event: ProfileEvent) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { preferences ->
                val profile = preferences.profilePreferences
                when (event) {
                    is ProfileEvent.ToggleQuickEntry -> preferences.copy(
                        profilePreferences = profile.toggleQuickEntry(event.entry),
                    )
                    is ProfileEvent.MoveQuickEntry -> preferences.copy(
                        profilePreferences = profile.moveQuickEntry(
                            entry = event.entry,
                            offset = event.offset,
                            isRecycleBinEnabled = preferences.isRecycleBinEnabled,
                        ),
                    )
                    is ProfileEvent.ToggleToolEntry -> preferences.copy(
                        profilePreferences = profile.toggleToolEntry(event.entry),
                    )
                    is ProfileEvent.MoveToolEntry -> preferences.copy(
                        profilePreferences = profile.moveToolEntry(
                            entry = event.entry,
                            offset = event.offset,
                            isRecycleBinEnabled = preferences.isRecycleBinEnabled,
                        ),
                    )
                    ProfileEvent.ResetShortcuts -> preferences.copy(
                        profilePreferences = ProfilePreferences(),
                    )
                    is ProfileEvent.UpdateViewSettings -> event.transform(preferences)
                }
            }
        }
    }

    private suspend fun readDirectoryBytes(directory: File): Long = withContext(ioDispatcher) {
        if (!directory.exists()) return@withContext 0L
        try {
            directory.walkTopDown()
                .filter(File::isFile)
                .sumOf(File::length)
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to measure thumbnail cache size", error)
            0L
        }
    }

    private companion object {
        const val TAG = "ProfileViewModel"
        const val THUMBNAILS_DIR_NAME = "thumbnails"
    }
}

@Stable
data class ProfileUiState(
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val storage: ProfileStorageSummary = ProfileStorageSummary(),
)

@Stable
data class ProfileStorageSummary(
    val videoCount: Int = 0,
    val videoBytes: Long = 0L,
    val thumbnailBytes: Long = 0L,
    val recycledCount: Int = 0,
    val recycledBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = videoBytes + thumbnailBytes + recycledBytes
}

sealed interface ProfileEvent {
    data class ToggleQuickEntry(val entry: AppEntry) : ProfileEvent
    data class MoveQuickEntry(val entry: AppEntry, val offset: Int) : ProfileEvent
    data class ToggleToolEntry(val entry: AppEntry) : ProfileEvent
    data class MoveToolEntry(val entry: AppEntry, val offset: Int) : ProfileEvent
    data object ResetShortcuts : ProfileEvent
    data class UpdateViewSettings(val transform: (ApplicationPreferences) -> ApplicationPreferences) : ProfileEvent
}
