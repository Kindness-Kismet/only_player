package one.only.player.settings.screens.decoder

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.round
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.DecoderPriority
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.VideoFilterPreset
import one.only.player.core.model.toVideoFilterPreset
import one.only.player.core.model.withVideoColorTemperature
import one.only.player.core.model.withVideoDeband
import one.only.player.core.model.withVideoDenoise
import one.only.player.core.model.withVideoFilterAdjustment
import one.only.player.core.model.withVideoFilterPresetApplied
import one.only.player.core.model.withVideoFilterPresetDeleted
import one.only.player.core.model.withVideoFilterPresetSaved
import one.only.player.core.model.withVideoLineArt
import one.only.player.core.model.withVideoSharpening

@HiltViewModel
class DecoderPreferencesViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private companion object {
        const val TAG = "DecoderPreferencesViewModel"
    }

    private val uiStateInternal = MutableStateFlow(
        DecoderPreferencesUiState(
            preferences = preferencesRepository.playerPreferences.value,
        ),
    )
    val uiState = uiStateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.playerPreferences.collect { preferences ->
                uiStateInternal.update { currentState ->
                    currentState.copy(preferences = preferences)
                }
            }
        }
    }

    fun onEvent(event: DecoderPreferencesUiEvent) {
        when (event) {
            is DecoderPreferencesUiEvent.ShowDialog -> showDialog(event.value)
            is DecoderPreferencesUiEvent.UpdateDecoderPriority -> updateDecoderPriority(event.value)
            DecoderPreferencesUiEvent.ToggleVideoFilters -> toggleVideoFilters()
            is DecoderPreferencesUiEvent.UpdateVideoBrightness -> updateVideoBrightness(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoContrast -> updateVideoContrast(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoSaturation -> updateVideoSaturation(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoHue -> updateVideoHue(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoGamma -> updateVideoGamma(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoSharpening -> updateVideoSharpening(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoLineArt -> updateVideoLineArt(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoDeband -> updateVideoDeband(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoDenoise -> updateVideoDenoise(event.value)
            is DecoderPreferencesUiEvent.UpdateVideoColorTemperature -> updateVideoColorTemperature(event.value)
            DecoderPreferencesUiEvent.ToggleSpline36Scaler -> toggleSpline36Scaler()
            is DecoderPreferencesUiEvent.ApplyVideoFilterPreset -> applyVideoFilterPreset(event.preset)
            is DecoderPreferencesUiEvent.SaveVideoFilterPreset -> saveVideoFilterPreset(event.name)
            is DecoderPreferencesUiEvent.DeleteVideoFilterPreset -> deleteVideoFilterPreset(event.preset)
        }
    }

    private fun showDialog(value: DecoderPreferenceDialog?) {
        uiStateInternal.update {
            it.copy(showDialog = value)
        }
    }

    private fun updateDecoderPriority(value: DecoderPriority) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(decoderPriority = value)
            }
        }
    }

    private fun toggleVideoFilters() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldApplyVideoFilters = !it.shouldApplyVideoFilters)
            }
        }
    }

    private fun applyVideoFilterPreset(preset: VideoFilterPreset) {
        Logger.debug(TAG, "Apply video filter preset from settings: name=${preset.name}")
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.withVideoFilterPresetApplied(preset)
            }
        }
    }

    private fun saveVideoFilterPreset(name: String) {
        Logger.debug(TAG, "Save video filter preset from settings: name=$name")
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.withVideoFilterPresetSaved(it.toVideoFilterPreset(name, System.currentTimeMillis()))
            }
        }
    }

    private fun deleteVideoFilterPreset(preset: VideoFilterPreset) {
        Logger.debug(TAG, "Delete video filter preset from settings: name=${preset.name}")
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.withVideoFilterPresetDeleted(preset)
            }
        }
    }

    private fun updateVideoBrightness(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.MIN_VIDEO_BRIGHTNESS, PlayerPreferences.MAX_VIDEO_BRIGHTNESS).round(2)
        updateVideoFilter("brightness=$normalizedValue") { it.copy(videoBrightness = normalizedValue) }
    }

    private fun updateVideoContrast(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.MIN_VIDEO_CONTRAST, PlayerPreferences.MAX_VIDEO_CONTRAST).round(2)
        updateVideoFilter("contrast=$normalizedValue") { it.copy(videoContrast = normalizedValue) }
    }

    private fun updateVideoSaturation(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.MIN_VIDEO_SATURATION, PlayerPreferences.MAX_VIDEO_SATURATION).round(0)
        updateVideoFilter("saturation=$normalizedValue") { it.copy(videoSaturation = normalizedValue) }
    }

    private fun updateVideoHue(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.MIN_VIDEO_HUE, PlayerPreferences.MAX_VIDEO_HUE).round(0)
        updateVideoFilter("hue=$normalizedValue") { it.copy(videoHue = normalizedValue) }
    }

    private fun updateVideoGamma(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.MIN_VIDEO_GAMMA, PlayerPreferences.MAX_VIDEO_GAMMA).round(2)
        updateVideoFilter("gamma=$normalizedValue") { it.copy(videoGamma = normalizedValue) }
    }

    private fun updateVideoSharpening(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.DEFAULT_VIDEO_SHARPENING, PlayerPreferences.MAX_VIDEO_SHARPENING).round(2)
        updateVideoFilter("sharpening=$normalizedValue") { it.withVideoSharpening(normalizedValue) }
    }

    private fun updateVideoLineArt(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.DEFAULT_VIDEO_LINE_ART, PlayerPreferences.MAX_VIDEO_LINE_ART).round(2)
        updateVideoFilter("lineArt=$normalizedValue") { it.withVideoLineArt(normalizedValue) }
    }

    private fun updateVideoDeband(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.DEFAULT_VIDEO_DEBAND, PlayerPreferences.MAX_VIDEO_DEBAND).round(2)
        updateVideoFilter("deband=$normalizedValue") { it.withVideoDeband(normalizedValue) }
    }

    private fun updateVideoDenoise(value: Float) {
        val normalizedValue = value.coerceIn(PlayerPreferences.DEFAULT_VIDEO_DENOISE, PlayerPreferences.MAX_VIDEO_DENOISE).round(2)
        updateVideoFilter("denoise=$normalizedValue") { it.withVideoDenoise(normalizedValue) }
    }

    private fun updateVideoColorTemperature(value: Float) {
        val normalizedValue = value.coerceIn(
            PlayerPreferences.DEFAULT_VIDEO_COLOR_TEMPERATURE,
            PlayerPreferences.MAX_VIDEO_COLOR_TEMPERATURE,
        ).round(2)
        updateVideoFilter("colorTemperature=$normalizedValue") { it.withVideoColorTemperature(normalizedValue) }
    }

    private fun toggleSpline36Scaler() {
        updateVideoFilter("toggleSpline36") {
            it.copy(shouldUseSpline36Scaler = !it.shouldUseSpline36Scaler)
        }
    }

    private fun updateVideoFilter(
        debugValue: String,
        transform: (PlayerPreferences) -> PlayerPreferences,
    ) {
        Logger.debug(TAG, "Update video filter from settings: $debugValue")
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { preferences ->
                preferences.withVideoFilterAdjustment(transform)
            }
        }
    }
}

@Stable
data class DecoderPreferencesUiState(
    val showDialog: DecoderPreferenceDialog? = null,
    val preferences: PlayerPreferences = PlayerPreferences(),
)

sealed interface DecoderPreferenceDialog {
    data object DecoderPriorityDialog : DecoderPreferenceDialog
    data object VideoFilterPresets : DecoderPreferenceDialog
    data object SaveVideoFilterPreset : DecoderPreferenceDialog
}

sealed interface DecoderPreferencesUiEvent {
    data class ShowDialog(val value: DecoderPreferenceDialog?) : DecoderPreferencesUiEvent
    data class UpdateDecoderPriority(val value: DecoderPriority) : DecoderPreferencesUiEvent
    data object ToggleVideoFilters : DecoderPreferencesUiEvent
    data class UpdateVideoBrightness(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoContrast(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoSaturation(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoHue(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoGamma(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoSharpening(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoLineArt(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoDeband(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoDenoise(val value: Float) : DecoderPreferencesUiEvent
    data class UpdateVideoColorTemperature(val value: Float) : DecoderPreferencesUiEvent
    data object ToggleSpline36Scaler : DecoderPreferencesUiEvent
    data class ApplyVideoFilterPreset(val preset: VideoFilterPreset) : DecoderPreferencesUiEvent
    data class SaveVideoFilterPreset(val name: String) : DecoderPreferencesUiEvent
    data class DeleteVideoFilterPreset(val preset: VideoFilterPreset) : DecoderPreferencesUiEvent
}
