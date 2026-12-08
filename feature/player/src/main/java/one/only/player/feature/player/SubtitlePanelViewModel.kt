package one.only.player.feature.player

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.data.repository.SubtitleDirectoryRepository
import one.only.player.core.data.repository.SubtitleDirectorySaveResult
import one.only.player.core.data.repository.SubtitleFileConflict
import one.only.player.core.data.repository.SubtitleFontRepository
import one.only.player.core.model.CustomSubtitleSource
import one.only.player.core.model.Font
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleDirectoryStatus
import one.only.player.core.model.withSubtitleLoadingFrom
import one.only.player.core.model.withSubtitleStyleFrom
import one.only.player.core.ui.R
import one.only.player.feature.player.subtitle.SubtitleExportRepository

@HiltViewModel
class SubtitlePanelViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val fontRepository: SubtitleFontRepository,
    private val directoryRepository: SubtitleDirectoryRepository,
    private val exportRepository: SubtitleExportRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val operationMutex = Mutex()
    val fonts = fontRepository.library
    private val internalState = MutableStateFlow(SubtitlePanelState())
    val state = internalState.asStateFlow()
    private val internalMessages = Channel<Int>(Channel.BUFFERED)
    val messages = internalMessages.receiveAsFlow()
    val pickerOpen = savedState.getStateFlow(PICKER_OPEN, false)
    val isPickerOpen get() = pickerOpen.value

    fun setPickerOpen(isOpen: Boolean) {
        savedState[PICKER_OPEN] = isOpen
    }

    fun updateLoading(preferences: PlayerPreferences) {
        viewModelScope.launch { preferencesRepository.updatePlayerPreferences { it.withSubtitleLoadingFrom(preferences) } }
    }

    fun selectFont(
        font: Font?,
        id: String?,
    ) = runOperation(R.string.subtitle_font_update_failed) {
        fontRepository.selectFont(id)
        if (font != null) preferencesRepository.updatePlayerPreferences { it.copy(subtitleFont = font) }
    }

    fun importFonts(uris: List<Uri>) {
        setPickerOpen(false)
        if (uris.isEmpty()) return
        runOperation(R.string.external_subtitle_font_import_failed) {
            fontRepository.importFonts(uris)
            internalMessages.send(R.string.external_subtitle_font_import_success)
        }
    }

    fun importFontDirectory(uri: Uri?) {
        setPickerOpen(false)
        if (uri == null) return
        runOperation(R.string.external_subtitle_font_import_failed) {
            fontRepository.importDirectory(uri)
            internalMessages.send(R.string.external_subtitle_font_import_success)
        }
    }

    fun removeFont(id: String) = runOperation(R.string.subtitle_font_update_failed) {
        val wasSelected = fontRepository.library.value.selectedId == id
        fontRepository.removeFont(id)
        if (wasSelected) preferencesRepository.updatePlayerPreferences { it.copy(subtitleFont = Font.DEFAULT) }
    }

    fun resetStyle() = runOperation(R.string.subtitle_font_update_failed) {
        fontRepository.selectFont(null)
        preferencesRepository.updatePlayerPreferences { it.withSubtitleStyleFrom(PlayerPreferences()) }
    }

    fun updateCustomSources(sources: List<CustomSubtitleSource>) {
        require(sources.all { it.isValid() }) { "Invalid custom subtitle sources" }
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(onlineSubtitleSearchPreferences = it.onlineSubtitleSearchPreferences.copy(customSources = sources))
            }
        }
    }

    fun refreshDirectory() {
        viewModelScope.launch {
            val status = directoryRepository.status()
            internalState.update { it.copy(directoryStatus = status) }
        }
    }

    fun selectDirectory(uri: Uri?) {
        setPickerOpen(false)
        if (uri == null) {
            savedState[PENDING_SAVE] = null
            return
        }
        runOperation(R.string.subtitle_directory_failed) {
            directoryRepository.selectDirectory(uri)
            refreshDirectory()
            val pending = savedState.get<String>(PENDING_SAVE)
            savedState[PENDING_SAVE] = null
            if (pending != null) saveToDirectoryNow(pending, SubtitleFileConflict.ASK)
        }
    }

    fun saveToDirectory(
        id: String,
        conflict: SubtitleFileConflict = SubtitleFileConflict.ASK,
        onChooseDirectory: () -> Unit,
    ) {
        if (internalState.value.isBusy) return
        if (preferencesRepository.playerPreferences.value.subtitleDirectory.uri == null) {
            savedState[PENDING_SAVE] = id
            onChooseDirectory()
            return
        }
        runOperation(R.string.subtitle_save_failed) { saveToDirectoryNow(id, conflict) }
    }

    fun rememberRemoval(
        mediaId: String,
        subtitleId: String,
    ) {
        internalState.update { it.copy(removedSubtitle = RemovedSubtitle(mediaId, subtitleId)) }
    }

    fun clearRemoval() {
        internalState.update { it.copy(removedSubtitle = null) }
    }

    fun dismissConflict() {
        internalState.update { it.copy(conflictingSubtitle = null) }
    }

    fun saveOnlineSubtitle(uri: Uri) {
        if (!preferencesRepository.playerPreferences.value.subtitleDirectory.shouldSaveOnlineSubtitles) return
        runOperation(R.string.subtitle_save_failed, shouldQueue = true) {
            saveToDirectoryNow(uri.toString(), SubtitleFileConflict.KEEP_BOTH)
        }
    }

    private suspend fun saveToDirectoryNow(
        id: String,
        conflict: SubtitleFileConflict,
    ) {
        val source = exportRepository.prepareExport(Uri.parse(id))
        when (directoryRepository.save(source.uri, source.filename, conflict)) {
            SubtitleDirectorySaveResult.Saved -> {
                internalState.update { it.copy(conflictingSubtitle = null) }
                internalMessages.send(R.string.subtitle_saved)
            }
            SubtitleDirectorySaveResult.AlreadyExists -> internalState.update { it.copy(conflictingSubtitle = id) }
        }
    }

    private fun runOperation(
        failureMessage: Int,
        shouldQueue: Boolean = false,
        action: suspend () -> Unit,
    ) {
        if (internalState.value.isBusy && !shouldQueue) return
        viewModelScope.launch {
            operationMutex.withLock { executeOperation(failureMessage, action) }
        }
    }

    private suspend fun executeOperation(
        failureMessage: Int,
        action: suspend () -> Unit,
    ) {
        internalState.update { it.copy(isBusy = true) }
        try {
            action()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            internalMessages.send(failureMessage)
        } finally {
            internalState.update { it.copy(isBusy = false) }
        }
    }

    private companion object {
        const val PICKER_OPEN = "subtitle_panel_picker_open"
        const val PENDING_SAVE = "subtitle_panel_pending_save"
    }
}

data class SubtitlePanelState(
    val isBusy: Boolean = false,
    val directoryStatus: SubtitleDirectoryStatus? = null,
    val conflictingSubtitle: String? = null,
    val removedSubtitle: RemovedSubtitle? = null,
)

data class RemovedSubtitle(
    val mediaId: String,
    val subtitleId: String,
)
