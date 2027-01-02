package one.only.player.settings.screens.player

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.only.player.core.common.extensions.round
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.CenteredBottomTimeStyle
import one.only.player.core.model.CenteredBufferingStyle
import one.only.player.core.model.ControllerAutoHidePreset
import one.only.player.core.model.CustomPictureInPictureStyle
import one.only.player.core.model.PictureInPictureMode
import one.only.player.core.model.PlayerControl
import one.only.player.core.model.PlayerControlSlot
import one.only.player.core.model.PlayerControlsArrangement
import one.only.player.core.model.PlayerControlsLayout
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Resume
import one.only.player.core.model.ScreenOrientation
import one.only.player.core.model.VideoLandscapeOrientation
import one.only.player.core.model.VolumeBrightnessBarStyle
import one.only.player.core.model.withControlMoved
import one.only.player.core.model.withControlShifted

@HiltViewModel
class PlayerPreferencesViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val uiStateInternal = MutableStateFlow(
        PlayerPreferencesUiState(
            preferences = preferencesRepository.playerPreferences.value,
        ),
    )
    val uiState = uiStateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.playerPreferences.collect { preferences ->
                uiStateInternal.update { it.copy(preferences = preferences) }
            }
        }
    }

    fun onEvent(event: PlayerPreferencesUiEvent) {
        when (event) {
            is PlayerPreferencesUiEvent.ShowDialog -> showDialog(event.value)
            PlayerPreferencesUiEvent.TogglePlaybackResume -> togglePlaybackResume()
            PlayerPreferencesUiEvent.ToggleAutoplay -> toggleAutoplay()
            PlayerPreferencesUiEvent.ToggleSmartSkip -> toggleSmartSkip()
            is PlayerPreferencesUiEvent.UpdateDefaultSmartSkipIntroMs -> updateDefaultSmartSkipIntroMs(event.value)
            is PlayerPreferencesUiEvent.UpdateDefaultSmartSkipOutroMs -> updateDefaultSmartSkipOutroMs(event.value)
            PlayerPreferencesUiEvent.TogglePauseAtEndOfQueue -> togglePauseAtEndOfQueue()
            PlayerPreferencesUiEvent.ToggleAutoPip -> toggleAutoPip()
            is PlayerPreferencesUiEvent.UpdatePictureInPictureMode -> updatePictureInPictureMode(event.value)
            is PlayerPreferencesUiEvent.UpdateCustomPictureInPictureStyle -> updateCustomPictureInPictureStyle(event.value)
            PlayerPreferencesUiEvent.ToggleAutoBackgroundPlay -> toggleAutoBackgroundPlay()
            PlayerPreferencesUiEvent.ToggleRememberBrightnessLevel -> toggleRememberBrightnessLevel()
            PlayerPreferencesUiEvent.ToggleRememberPlayerScreenOrientation -> toggleRememberPlayerScreenOrientation()
            is PlayerPreferencesUiEvent.UpdatePreferredPlayerOrientation -> updatePreferredPlayerOrientation(event.value)
            is PlayerPreferencesUiEvent.UpdateVideoLandscapeOrientation -> updateVideoLandscapeOrientation(event.value)
            is PlayerPreferencesUiEvent.UpdateDefaultPlaybackSpeed -> updateDefaultPlaybackSpeed(event.value)
            is PlayerPreferencesUiEvent.UpdateControlAutoHidePreset -> updateControlAutoHidePreset(event.value)
            is PlayerPreferencesUiEvent.UpdateControlAutoHideTimeout -> updateControlAutoHideTimeout(event.value)
            is PlayerPreferencesUiEvent.UpdateControlsLayout -> updateControlsLayout(event.value)
            is PlayerPreferencesUiEvent.UpdateCenteredBottomTimeStyle -> updateCenteredBottomTimeStyle(event.value)
            is PlayerPreferencesUiEvent.UpdateCenteredBufferingStyle -> updateCenteredBufferingStyle(event.value)
            PlayerPreferencesUiEvent.ToggleHideSingleVideoSkipControls -> toggleHideSingleVideoSkipControls()
            is PlayerPreferencesUiEvent.UpdateVolumeBrightnessBarStyle -> updateVolumeBrightnessBarStyle(event.value)
            is PlayerPreferencesUiEvent.UpdateIndicatorBackgroundAlpha -> updateIndicatorBackgroundAlpha(event.value)
            is PlayerPreferencesUiEvent.MoveControl -> moveControl(event.control, event.slot)
            is PlayerPreferencesUiEvent.ShiftControl -> shiftControl(event.control, event.offset)
            PlayerPreferencesUiEvent.ResetControlsArrangement -> resetControlsArrangement()
        }
    }

    private fun showDialog(value: PlayerPreferenceDialog?) {
        uiStateInternal.update {
            it.copy(showDialog = value)
        }
    }

    private fun togglePlaybackResume() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(
                    resume = when (it.resume) {
                        Resume.YES -> Resume.NO
                        Resume.NO -> Resume.YES
                    },
                )
            }
        }
    }

    private fun toggleAutoplay() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldAutoPlay = !it.shouldAutoPlay)
            }
        }
    }

    private fun toggleSmartSkip() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(isSmartSkipEnabled = !it.isSmartSkipEnabled)
            }
        }
    }

    private fun togglePauseAtEndOfQueue() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldPauseAtEndOfQueue = !it.shouldPauseAtEndOfQueue)
            }
        }
    }

    private fun toggleAutoPip() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldAutoEnterPip = !it.shouldAutoEnterPip)
            }
        }
    }

    private fun updatePictureInPictureMode(value: PictureInPictureMode) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(pictureInPictureMode = value)
            }
        }
    }

    private fun updateCustomPictureInPictureStyle(value: CustomPictureInPictureStyle) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(customPictureInPictureStyle = value)
            }
        }
    }

    private fun toggleAutoBackgroundPlay() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldAutoPlayInBackground = !it.shouldAutoPlayInBackground)
            }
        }
    }

    private fun toggleRememberBrightnessLevel() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldRememberPlayerBrightness = !it.shouldRememberPlayerBrightness)
            }
        }
    }

    private fun updatePreferredPlayerOrientation(value: ScreenOrientation) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(
                    playerScreenOrientation = value,
                    lastPlayerScreenOrientation = null,
                )
            }
        }
    }

    private fun updateVideoLandscapeOrientation(value: VideoLandscapeOrientation) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(videoLandscapeOrientation = value) }
        }
    }

    private fun toggleRememberPlayerScreenOrientation() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                val shouldRememberPlayerScreenOrientation = !it.shouldRememberPlayerScreenOrientation
                it.copy(
                    shouldRememberPlayerScreenOrientation = shouldRememberPlayerScreenOrientation,
                    lastPlayerScreenOrientation = null,
                )
            }
        }
    }

    private fun updateDefaultPlaybackSpeed(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(defaultPlaybackSpeed = value.round(2))
            }
        }
    }

    private fun updateControlAutoHideTimeout(value: Int) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(
                    controllerAutoHidePreset = ControllerAutoHidePreset.CUSTOM,
                    controllerAutoHideTimeout = value.coerceAtLeast(1),
                )
            }
        }
    }

    private fun updateControlAutoHidePreset(value: ControllerAutoHidePreset) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(controllerAutoHidePreset = value)
            }
        }
    }

    private fun moveControl(
        control: PlayerControl,
        slot: PlayerControlSlot,
    ) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.withControlMoved(control, slot)
            }
        }
    }

    private fun shiftControl(
        control: PlayerControl,
        offset: Int,
    ) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.withControlShifted(control, offset)
            }
        }
    }

    private fun resetControlsArrangement() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(controlsArrangement = PlayerControlsArrangement())
            }
        }
    }

    private fun updateControlsLayout(value: PlayerControlsLayout) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(controlsLayout = value)
            }
        }
    }

    private fun updateCenteredBottomTimeStyle(value: CenteredBottomTimeStyle) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(centeredBottomTimeStyle = value)
            }
        }
    }

    private fun updateCenteredBufferingStyle(value: CenteredBufferingStyle) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(centeredBufferingStyle = value)
            }
        }
    }

    private fun toggleHideSingleVideoSkipControls() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(shouldHideSingleVideoSkipControls = !it.shouldHideSingleVideoSkipControls)
            }
        }
    }

    private fun updateVolumeBrightnessBarStyle(value: VolumeBrightnessBarStyle) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(volumeBrightnessBarStyle = value)
            }
        }
    }

    private fun updateIndicatorBackgroundAlpha(value: Float) {
        val clamped = value.coerceIn(
            PlayerPreferences.MIN_INDICATOR_BACKGROUND_ALPHA,
            PlayerPreferences.MAX_INDICATOR_BACKGROUND_ALPHA,
        )
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(indicatorBackgroundAlpha = clamped)
            }
        }
    }

    private fun updateDefaultSmartSkipIntroMs(value: Long) {
        val clamped = value.coerceIn(0L, PlayerPreferences.MAX_DEFAULT_SMART_SKIP_MS)
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(defaultSmartSkipIntroMs = clamped)
            }
        }
    }

    private fun updateDefaultSmartSkipOutroMs(value: Long) {
        val clamped = value.coerceIn(0L, PlayerPreferences.MAX_DEFAULT_SMART_SKIP_MS)
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(defaultSmartSkipOutroMs = clamped)
            }
        }
    }
}

@Stable
data class PlayerPreferencesUiState(
    val showDialog: PlayerPreferenceDialog? = null,
    val preferences: PlayerPreferences = PlayerPreferences(),
)

sealed interface PlayerPreferenceDialog {
    data object ControllerAutoHideDialog : PlayerPreferenceDialog
    data object IndicatorBackgroundOpacityDialog : PlayerPreferenceDialog
    data object DefaultSmartSkipIntroDialog : PlayerPreferenceDialog
    data object DefaultSmartSkipOutroDialog : PlayerPreferenceDialog
}

sealed interface PlayerPreferencesUiEvent {
    data class ShowDialog(val value: PlayerPreferenceDialog?) : PlayerPreferencesUiEvent
    data object TogglePlaybackResume : PlayerPreferencesUiEvent
    data object ToggleAutoplay : PlayerPreferencesUiEvent
    data object ToggleSmartSkip : PlayerPreferencesUiEvent
    data class UpdateDefaultSmartSkipIntroMs(val value: Long) : PlayerPreferencesUiEvent
    data class UpdateDefaultSmartSkipOutroMs(val value: Long) : PlayerPreferencesUiEvent
    data object TogglePauseAtEndOfQueue : PlayerPreferencesUiEvent
    data object ToggleAutoPip : PlayerPreferencesUiEvent
    data class UpdatePictureInPictureMode(val value: PictureInPictureMode) : PlayerPreferencesUiEvent
    data class UpdateCustomPictureInPictureStyle(val value: CustomPictureInPictureStyle) : PlayerPreferencesUiEvent
    data object ToggleAutoBackgroundPlay : PlayerPreferencesUiEvent
    data object ToggleRememberBrightnessLevel : PlayerPreferencesUiEvent
    data object ToggleRememberPlayerScreenOrientation : PlayerPreferencesUiEvent
    data class UpdatePreferredPlayerOrientation(val value: ScreenOrientation) : PlayerPreferencesUiEvent
    data class UpdateVideoLandscapeOrientation(val value: VideoLandscapeOrientation) : PlayerPreferencesUiEvent
    data class UpdateDefaultPlaybackSpeed(val value: Float) : PlayerPreferencesUiEvent
    data class UpdateControlAutoHidePreset(val value: ControllerAutoHidePreset) : PlayerPreferencesUiEvent
    data class UpdateControlAutoHideTimeout(val value: Int) : PlayerPreferencesUiEvent
    data class UpdateControlsLayout(val value: PlayerControlsLayout) : PlayerPreferencesUiEvent
    data class UpdateCenteredBottomTimeStyle(val value: CenteredBottomTimeStyle) : PlayerPreferencesUiEvent
    data class UpdateCenteredBufferingStyle(val value: CenteredBufferingStyle) : PlayerPreferencesUiEvent
    data object ToggleHideSingleVideoSkipControls : PlayerPreferencesUiEvent
    data class UpdateVolumeBrightnessBarStyle(val value: VolumeBrightnessBarStyle) : PlayerPreferencesUiEvent
    data class UpdateIndicatorBackgroundAlpha(val value: Float) : PlayerPreferencesUiEvent
    data class MoveControl(val control: PlayerControl, val slot: PlayerControlSlot) : PlayerPreferencesUiEvent

    // offset 为 -1 上移、1 下移
    data class ShiftControl(val control: PlayerControl, val offset: Int) : PlayerPreferencesUiEvent
    data object ResetControlsArrangement : PlayerPreferencesUiEvent
}
