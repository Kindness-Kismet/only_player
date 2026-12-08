package one.only.player.settings.screens.subtitle

import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.data.repository.SubtitleDirectoryRepository
import one.only.player.core.data.repository.SubtitleFontRepository
import one.only.player.core.model.CustomSubtitleSource
import one.only.player.core.model.Font
import one.only.player.core.model.OnlineSubtitleLanguageFilter
import one.only.player.core.model.OnlineSubtitleProvider
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleDirectoryStatus
import one.only.player.core.model.SubtitleFontLibrary
import one.only.player.core.model.withSubtitleLoadingFrom
import one.only.player.core.model.withSubtitleStyleFrom
import one.only.player.core.ui.R

@HiltViewModel
class SubtitlePreferencesViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val subtitleFontRepository: SubtitleFontRepository,
    private val subtitleDirectoryRepository: SubtitleDirectoryRepository,
) : ViewModel() {
    private val internalState = MutableStateFlow(SubtitlePreferencesUiState(preferencesRepository.playerPreferences.value))
    val uiState = internalState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.playerPreferences.collect { preferences ->
                internalState.update { it.copy(preferences = preferences) }
            }
        }
        viewModelScope.launch {
            subtitleFontRepository.library.collect { library -> internalState.update { it.copy(fontLibrary = library) } }
        }
        viewModelScope.launch {
            subtitleFontRepository.source.collect { source -> internalState.update { it.copy(typeface = source?.typeface) } }
        }
        refreshDirectory()
    }

    fun updateStyle(preferences: PlayerPreferences) {
        viewModelScope.launch { preferencesRepository.updatePlayerPreferences { it.withSubtitleStyleFrom(preferences) } }
    }

    fun updateLoading(preferences: PlayerPreferences) {
        viewModelScope.launch { preferencesRepository.updatePlayerPreferences { it.withSubtitleLoadingFrom(preferences) } }
    }

    fun selectFont(
        font: Font?,
        id: String?,
    ) = runOperation(R.string.subtitle_font_update_failed) {
        subtitleFontRepository.selectFont(id)
        if (font != null) preferencesRepository.updatePlayerPreferences { it.copy(subtitleFont = font) }
    }

    fun importFonts(uris: List<Uri>) {
        if (uris.isEmpty()) return
        runOperation(R.string.external_subtitle_font_import_failed, R.string.external_subtitle_font_import_success) {
            subtitleFontRepository.importFonts(uris)
        }
    }

    fun importFontDirectory(uri: Uri?) {
        if (uri == null) return
        runOperation(R.string.external_subtitle_font_import_failed, R.string.external_subtitle_font_import_success) {
            subtitleFontRepository.importDirectory(uri)
        }
    }

    fun removeFont(id: String) = runOperation(R.string.subtitle_font_update_failed) {
        val wasSelected = subtitleFontRepository.library.value.selectedId == id
        subtitleFontRepository.removeFont(id)
        if (wasSelected) preferencesRepository.updatePlayerPreferences { it.copy(subtitleFont = Font.DEFAULT) }
    }

    fun resetStyle() = runOperation(R.string.subtitle_font_update_failed) {
        subtitleFontRepository.selectFont(null)
        preferencesRepository.updatePlayerPreferences { it.withSubtitleStyleFrom(PlayerPreferences()) }
    }

    fun selectDirectory(uri: Uri?) {
        if (uri == null) return
        runOperation(R.string.subtitle_directory_failed) {
            subtitleDirectoryRepository.selectDirectory(uri)
            refreshDirectory()
        }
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
            val status = subtitleDirectoryRepository.status()
            internalState.update { it.copy(directoryStatus = status) }
        }
    }

    fun updateSearchLanguage(language: OnlineSubtitleLanguageFilter) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(onlineSubtitleSearchPreferences = it.onlineSubtitleSearchPreferences.copy(languageFilter = language))
            }
        }
    }

    fun toggleProvider(provider: OnlineSubtitleProvider) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(onlineSubtitleSearchPreferences = it.onlineSubtitleSearchPreferences.withProviderToggled(provider))
            }
        }
    }

    fun clearMessage() {
        internalState.update { it.copy(message = null) }
    }

    private fun runOperation(
        failureMessage: Int,
        successMessage: Int? = null,
        action: suspend () -> Unit,
    ) {
        if (internalState.value.isBusy) return
        internalState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                action()
                internalState.update { it.copy(message = successMessage) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                internalState.update { it.copy(message = failureMessage) }
            } finally {
                internalState.update { it.copy(isBusy = false) }
            }
        }
    }
}

@Stable
data class SubtitlePreferencesUiState(
    val preferences: PlayerPreferences = PlayerPreferences(),
    val fontLibrary: SubtitleFontLibrary = SubtitleFontLibrary(),
    val typeface: Typeface? = null,
    val directoryStatus: SubtitleDirectoryStatus? = null,
    val isBusy: Boolean = false,
    val message: Int? = null,
)
