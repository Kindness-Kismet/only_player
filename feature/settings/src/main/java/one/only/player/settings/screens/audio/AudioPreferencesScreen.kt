package one.only.player.settings.screens.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton as MiuixIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.AudioEqualizerControls
import one.only.player.core.ui.components.AudioEqualizerPresetPickerDialog
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.OptionsDialogEmptyState
import one.only.player.core.ui.components.OptionsDialogSearchField
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceSlider
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.components.RadioTextButton
import one.only.player.core.ui.components.ResetIconButton
import one.only.player.core.ui.components.SavePresetNameDialog
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.components.matchesOptionSearch
import one.only.player.core.ui.components.shouldShowOptionsSearch
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.settings.composables.OptionsDialog
import one.only.player.settings.composables.SettingsSectionTitle
import one.only.player.settings.utils.LocalesHelper
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AudioPreferencesScreen(
    onNavigateUp: () -> Unit,
    isEqualizerOnly: Boolean = false,
    viewModel: AudioPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AudioPreferencesContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        isEqualizerOnly = isEqualizerOnly,
        onNavigateUp = onNavigateUp,
    )
}

@Composable
private fun AudioPreferencesContent(
    uiState: AudioPreferencesUiState,
    onEvent: (AudioPreferencesUiEvent) -> Unit,
    onNavigateUp: () -> Unit,
    isEqualizerOnly: Boolean = false,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(if (isEqualizerOnly) R.string.audio_equalizer else R.string.audio),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    MiuixIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("button_audio_back"),
                    ) {
                        MiuixIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                            tint = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val contentPadding = innerPadding.withBottomFallback()
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(state = scrollState)
                    .padding(contentPadding)
                    .padding(top = PageContentTopPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                if (!isEqualizerOnly) AudioPlaybackSettings(uiState, onEvent)
                AudioEqualizerSettings(preferences = uiState.preferences, onEvent = onEvent)
            }
            AppVerticalScrollbar(state = scrollState, contentPadding = contentPadding)
        }
        AudioDialogs(uiState, onEvent)
    }
}

@Composable
private fun AudioPlaybackSettings(
    uiState: AudioPreferencesUiState,
    onEvent: (AudioPreferencesUiEvent) -> Unit,
) {
    val initialVolumeLimitRange = PlayerPreferences.MIN_INITIAL_PLAYER_VOLUME_PERCENTAGE.toFloat().rangeTo(
        PlayerPreferences.MAX_INITIAL_PLAYER_VOLUME_PERCENTAGE.toFloat(),
    )
    SettingsSectionTitle(stringResource(R.string.audio_track_settings))
    PreferenceGroup {
        ClickablePreferenceItem(
            modifier = Modifier.testTag("item_settings_audio_language"),
            title = stringResource(id = R.string.preferred_audio_lang),
            value = LocalesHelper.getLocaleDisplayLanguage(uiState.preferences.preferredAudioLanguage)
                .ifBlank { stringResource(R.string.none) },
            icon = AppIcons.Language,
            onClick = { onEvent(AudioPreferencesUiEvent.ShowDialog(AudioPreferenceDialog.AudioLanguageDialog)) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_remember_track"),
            title = stringResource(id = R.string.remember_audio_track),
            icon = AppIcons.Audio,
            isChecked = uiState.preferences.shouldRememberAudioTrack,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleRememberAudioTrack) },
        )
    }

    SettingsSectionTitle(stringResource(R.string.settings_section_audio_interruptions))
    PreferenceGroup {
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_require_focus"),
            title = stringResource(R.string.require_audio_focus),
            description = stringResource(R.string.require_audio_focus_desc),
            icon = AppIcons.Focus,
            isChecked = uiState.preferences.shouldRequireAudioFocus,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleRequireAudioFocus) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_pause_on_headset_disconnect"),
            title = stringResource(id = R.string.pause_on_headset_disconnect),
            description = stringResource(id = R.string.pause_on_headset_disconnect_desc),
            icon = AppIcons.HeadsetOff,
            isChecked = uiState.preferences.shouldPauseOnHeadsetDisconnect,
            onClick = { onEvent(AudioPreferencesUiEvent.TogglePauseOnHeadsetDisconnect) },
        )
    }

    SettingsSectionTitle(stringResource(R.string.settings_section_volume))
    PreferenceGroup {
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_system_volume_panel"),
            title = stringResource(id = R.string.system_volume_panel),
            description = stringResource(id = R.string.system_volume_panel_desc),
            icon = AppIcons.VolumePanel,
            isChecked = uiState.preferences.shouldShowSystemVolumePanel,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleShowSystemVolumePanel) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_remember_volume"),
            title = stringResource(id = R.string.remember_volume_level),
            description = stringResource(id = R.string.remember_volume_level_description),
            icon = AppIcons.Bookmark,
            isChecked = uiState.preferences.shouldRememberPlayerVolume,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleRememberPlayerVolume) },
        )
        PreferenceSlider(
            modifier = Modifier.testTag("item_settings_audio_initial_volume_limit"),
            title = stringResource(id = R.string.initial_volume_limit),
            description = stringResource(id = R.string.percent, uiState.preferences.maxInitialPlayerVolumePercentage),
            icon = AppIcons.VolumeLimit,
            isEnabled = uiState.preferences.shouldRememberPlayerVolume,
            value = uiState.preferences.maxInitialPlayerVolumePercentage.toFloat(),
            valueRange = initialVolumeLimitRange,
            onValueChange = { onEvent(AudioPreferencesUiEvent.UpdateMaxInitialPlayerVolume(it.toInt())) },
            trailingContent = {
                ResetIconButton(
                    modifier = Modifier.testTag("btn_reset_settings_audio_initial_volume_limit"),
                    enabled = uiState.preferences.shouldRememberPlayerVolume,
                    contentDescription = stringResource(id = R.string.reset_initial_volume_limit),
                    onClick = {
                        onEvent(
                            AudioPreferencesUiEvent.UpdateMaxInitialPlayerVolume(
                                PlayerPreferences.DEFAULT_MAX_INITIAL_PLAYER_VOLUME_PERCENTAGE,
                            ),
                        )
                    },
                )
            },
        )
    }

    SettingsSectionTitle(stringResource(R.string.settings_section_audio_effects))
    PreferenceGroup {
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_spatial"),
            title = stringResource(id = R.string.spatial_audio),
            icon = AppIcons.SurroundSound,
            isChecked = uiState.preferences.isSpatialAudioEnabled,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleSpatialAudio) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_normalization"),
            title = stringResource(id = R.string.volume_normalization),
            description = stringResource(id = R.string.volume_normalization_desc),
            icon = AppIcons.Equalizer,
            isChecked = uiState.preferences.isVolumeNormalizationEnabled,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleVolumeNormalization) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_audio_boost"),
            title = stringResource(id = R.string.volume_boost),
            description = stringResource(id = R.string.volume_boost_desc),
            icon = AppIcons.VolumeUp,
            isChecked = uiState.preferences.isVolumeBoostEnabled,
            onClick = { onEvent(AudioPreferencesUiEvent.ToggleVolumeBoost) },
        )
    }

    SettingsSectionTitle(stringResource(R.string.audio_equalizer))
}

@Composable
private fun AudioDialogs(
    uiState: AudioPreferencesUiState,
    onEvent: (AudioPreferencesUiEvent) -> Unit,
) {
    AppDialogHost(dialog = uiState.showDialog) { showDialog ->
        when (showDialog) {
            AudioPreferenceDialog.AudioLanguageDialog -> AudioLanguageDialog(uiState, onEvent)

            AudioPreferenceDialog.AudioEqualizerPresets -> {
                AudioEqualizerPresetPickerDialog(
                    preferences = uiState.preferences,
                    onApplyBuiltInPreset = {
                        onEvent(AudioPreferencesUiEvent.ApplyAudioEqualizerBuiltInPreset(it))
                        onEvent(AudioPreferencesUiEvent.ShowDialog(null))
                    },
                    onApplyPreset = {
                        onEvent(AudioPreferencesUiEvent.ApplyAudioEqualizerPreset(it))
                        onEvent(AudioPreferencesUiEvent.ShowDialog(null))
                    },
                    onDeletePreset = { onEvent(AudioPreferencesUiEvent.DeleteAudioEqualizerPreset(it)) },
                    onDismissRequest = { onEvent(AudioPreferencesUiEvent.ShowDialog(null)) },
                )
            }

            AudioPreferenceDialog.SaveAudioEqualizerPreset -> {
                SavePresetNameDialog(
                    title = stringResource(R.string.save_current_as_audio_equalizer_preset),
                    presetNameLabel = stringResource(R.string.audio_equalizer_preset_name),
                    dialogTestTag = "dialog_save_audio_equalizer_preset",
                    inputTestTag = "input_equalizer_preset_name",
                    confirmTestTag = "btn_save_equalizer_preset",
                    onDismissRequest = { onEvent(AudioPreferencesUiEvent.ShowDialog(null)) },
                    onSavePreset = {
                        onEvent(AudioPreferencesUiEvent.SaveAudioEqualizerPreset(it))
                        onEvent(AudioPreferencesUiEvent.ShowDialog(null))
                    },
                )
            }
        }
    }
}

@Composable
private fun AudioLanguageDialog(
    uiState: AudioPreferencesUiState,
    onEvent: (AudioPreferencesUiEvent) -> Unit,
) {
    val none = stringResource(R.string.none)
    val languages = remember(none) { listOf(none to "") + LocalesHelper.getAvailableLocales() }
    val showSearch = shouldShowOptionsSearch(languages.size)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredLanguages = remember(languages, searchQuery, showSearch) {
        if (!showSearch) {
            languages
        } else {
            languages.filter { (label, code) -> matchesOptionSearch(searchQuery, label, code) }
        }
    }
    OptionsDialog(
        text = stringResource(R.string.preferred_audio_lang),
        onDismissClick = { onEvent(AudioPreferencesUiEvent.ShowDialog(null)) },
        headerContent = if (showSearch) {
            {
                OptionsDialogSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    matchCount = filteredLanguages.size,
                )
            }
        } else {
            null
        },
    ) {
        if (filteredLanguages.isEmpty()) {
            item { OptionsDialogEmptyState(onClearSearch = { searchQuery = "" }) }
        } else {
            items(filteredLanguages) { (label, code) ->
                RadioTextButton(
                    modifier = Modifier.testTag("option_settings_audio_language_${code.ifBlank { "none" }}"),
                    text = label,
                    isSelected = code == uiState.preferences.preferredAudioLanguage,
                    onClick = {
                        onEvent(AudioPreferencesUiEvent.UpdateAudioLanguage(code))
                        onEvent(AudioPreferencesUiEvent.ShowDialog(null))
                    },
                )
            }
        }
    }
}

@Composable
private fun AudioEqualizerSettings(
    preferences: PlayerPreferences,
    onEvent: (AudioPreferencesUiEvent) -> Unit,
) {
    AudioEqualizerControls(
        preferences = preferences,
        onEnabledChange = { onEvent(AudioPreferencesUiEvent.ToggleAudioEqualizer) },
        onBandLevelChange = { band, levelDb ->
            onEvent(AudioPreferencesUiEvent.UpdateAudioEqualizerBand(band, levelDb))
        },
        onShowPresets = { onEvent(AudioPreferencesUiEvent.ShowDialog(AudioPreferenceDialog.AudioEqualizerPresets)) },
        onSavePreset = { onEvent(AudioPreferencesUiEvent.ShowDialog(AudioPreferenceDialog.SaveAudioEqualizerPreset)) },
        testTagPrefix = "settings_audio_equalizer",
    )
}

@PreviewLightDark
@Composable
private fun AudioPreferencesScreenPreview() {
    OnlyPlayerTheme {
        AudioPreferencesContent(
            uiState = AudioPreferencesUiState(),
            onNavigateUp = {},
            onEvent = {},
        )
    }
}
