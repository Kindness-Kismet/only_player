package one.only.player.settings.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import one.only.player.core.common.extensions.isPipFeatureSupported
import one.only.player.core.common.extensions.round
import one.only.player.core.model.CenteredBottomTimeStyle
import one.only.player.core.model.CenteredBufferingStyle
import one.only.player.core.model.ControllerAutoHidePreset
import one.only.player.core.model.CustomPictureInPictureStyle
import one.only.player.core.model.PictureInPictureMode
import one.only.player.core.model.PlayerControlsLayout
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.ScreenOrientation
import one.only.player.core.model.VideoLandscapeOrientation
import one.only.player.core.model.VolumeBrightnessBarStyle
import one.only.player.core.model.isCentered
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogDefaults
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton as MiuixIconButton
import one.only.player.core.ui.components.AppPopupMenuItem
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.CancelButton
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.DoneButton
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PopupMenuPreferenceItem
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceSlider
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.components.RadioTextButton
import one.only.player.core.ui.components.ResetIconButton
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.components.TvInitialFocusColumn
import one.only.player.core.ui.components.VolumeBrightnessIndicator
import one.only.player.core.ui.components.VolumeBrightnessIndicatorKind
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.core.ui.preview.DayNightPreview
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.settings.composables.SettingsSectionTitle
import one.only.player.settings.extensions.isEnabled
import one.only.player.settings.extensions.name
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PlayerPreferencesScreen(
    onNavigateUp: () -> Unit,
    onCustomizeControlsClick: () -> Unit,
    viewModel: PlayerPreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PlayerPreferencesContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateUp = onNavigateUp,
        onCustomizeControlsClick = onCustomizeControlsClick,
    )
}

@Composable
private fun PlayerPreferencesContent(
    uiState: PlayerPreferencesUiState,
    onEvent: (PlayerPreferencesUiEvent) -> Unit,
    onNavigateUp: () -> Unit = {},
    onCustomizeControlsClick: () -> Unit = {},
) {
    val isPipFeatureSupported = LocalContext.current.isPipFeatureSupported

    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(id = R.string.player_name),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    MiuixIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("button_player_back"),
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
            TvInitialFocusColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(state = scrollState)
                    .padding(contentPadding)
                    .padding(top = PageContentTopPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                SettingsSectionTitle(stringResource(R.string.settings_section_player_controls))
                PreferenceGroup {
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_controller_timeout"),
                        title = stringResource(R.string.controller_timeout),
                        value = uiState.preferences.controllerAutoHideDescription(),
                        icon = AppIcons.Timer,
                        onClick = {
                            onEvent(PlayerPreferencesUiEvent.ShowDialog(PlayerPreferenceDialog.ControllerAutoHideDialog))
                        },
                    )
                    PopupMenuPreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_controls_layout"),
                        title = stringResource(id = R.string.player_controls_layout),
                        value = uiState.preferences.controlsLayout.displayName(),
                        icon = AppIcons.DashBoard,
                        menuItems = PlayerControlsLayout.entries.map { layout ->
                            AppPopupMenuItem(
                                text = layout.displayName(),
                                testTag = "option_settings_player_controls_layout_${layout.name.lowercase()}",
                                isSelected = layout == uiState.preferences.controlsLayout,
                                onClick = { onEvent(PlayerPreferencesUiEvent.UpdateControlsLayout(layout)) },
                            )
                        },
                    )
                    if (uiState.preferences.controlsLayout.isCentered) {
                        PopupMenuPreferenceItem(
                            modifier = Modifier.testTag("item_settings_player_centered_bottom_time_style"),
                            title = stringResource(id = R.string.player_centered_bottom_time_style),
                            value = uiState.preferences.centeredBottomTimeStyle.displayName(),
                            icon = AppIcons.ClockStyle,
                            menuItems = CenteredBottomTimeStyle.entries.map { timeStyle ->
                                AppPopupMenuItem(
                                    text = timeStyle.displayName(),
                                    testTag = "option_settings_player_centered_bottom_time_style_${timeStyle.name.lowercase()}",
                                    isSelected = timeStyle == uiState.preferences.centeredBottomTimeStyle,
                                    onClick = { onEvent(PlayerPreferencesUiEvent.UpdateCenteredBottomTimeStyle(timeStyle)) },
                                )
                            },
                        )
                        PopupMenuPreferenceItem(
                            modifier = Modifier.testTag("item_settings_player_centered_buffering_style"),
                            title = stringResource(id = R.string.player_centered_buffering_style),
                            value = uiState.preferences.centeredBufferingStyle.displayName(),
                            icon = AppIcons.BufferingStyle,
                            menuItems = CenteredBufferingStyle.entries.map { bufferingStyle ->
                                AppPopupMenuItem(
                                    text = bufferingStyle.displayName(),
                                    testTag = "option_settings_player_centered_buffering_style_${bufferingStyle.name.lowercase()}",
                                    isSelected = bufferingStyle == uiState.preferences.centeredBufferingStyle,
                                    onClick = { onEvent(PlayerPreferencesUiEvent.UpdateCenteredBufferingStyle(bufferingStyle)) },
                                )
                            },
                        )
                        PreferenceSwitch(
                            modifier = Modifier.testTag("switch_settings_player_hide_single_video_skip_controls"),
                            title = stringResource(id = R.string.player_hide_single_video_skip_controls),
                            description = stringResource(id = R.string.player_hide_single_video_skip_controls_description),
                            icon = AppIcons.SkipNext,
                            isChecked = uiState.preferences.shouldHideSingleVideoSkipControls,
                            onClick = { onEvent(PlayerPreferencesUiEvent.ToggleHideSingleVideoSkipControls) },
                        )
                    }
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_customize_controls"),
                        title = stringResource(id = R.string.customize_player_controls),
                        description = stringResource(id = R.string.customize_player_controls_description),
                        icon = AppIcons.Edit,
                        onClick = onCustomizeControlsClick,
                    )
                    PopupMenuPreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_volume_brightness_bar_style"),
                        title = stringResource(id = R.string.volume_brightness_bar_style),
                        value = uiState.preferences.volumeBrightnessBarStyle.displayName(),
                        icon = AppIcons.Style,
                        menuItems = VolumeBrightnessBarStyle.entries.map { style ->
                            AppPopupMenuItem(
                                text = style.displayName(),
                                testTag = "option_settings_player_bar_style_dialog_${style.name.lowercase()}",
                                isSelected = style == uiState.preferences.volumeBrightnessBarStyle,
                                onClick = { onEvent(PlayerPreferencesUiEvent.UpdateVolumeBrightnessBarStyle(style)) },
                            )
                        },
                    )
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_indicator_opacity"),
                        title = stringResource(id = R.string.indicator_background_opacity),
                        description = stringResource(
                            id = R.string.indicator_background_opacity_description,
                        ) + " (${(uiState.preferences.indicatorBackgroundAlpha * 100f).roundToInt()}%)",
                        icon = AppIcons.Drop,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ShowDialog(PlayerPreferenceDialog.IndicatorBackgroundOpacityDialog)) },
                    )
                }

                SettingsSectionTitle(stringResource(R.string.settings_section_screen))
                PreferenceGroup {
                    PopupMenuPreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_screen_orientation"),
                        title = stringResource(id = R.string.player_screen_orientation),
                        value = uiState.preferences.playerScreenOrientation.name(),
                        icon = AppIcons.Rotation,
                        menuItems = ScreenOrientation.entries.map { orientation ->
                            AppPopupMenuItem(
                                text = orientation.name(),
                                testTag = "option_settings_player_screen_orientation_${orientation.name.lowercase()}",
                                isSelected = orientation == uiState.preferences.playerScreenOrientation,
                                onClick = { onEvent(PlayerPreferencesUiEvent.UpdatePreferredPlayerOrientation(orientation)) },
                            )
                        },
                    )
                    if (uiState.preferences.playerScreenOrientation == ScreenOrientation.VIDEO_ORIENTATION) {
                        PopupMenuPreferenceItem(
                            modifier = Modifier.testTag("item_settings_player_video_landscape_orientation"),
                            title = stringResource(R.string.video_landscape_orientation),
                            value = uiState.preferences.videoLandscapeOrientation.displayName(),
                            icon = AppIcons.LandscapeOrientation,
                            menuItems = VideoLandscapeOrientation.entries.map { orientation ->
                                AppPopupMenuItem(
                                    text = orientation.displayName(),
                                    testTag = "option_settings_player_video_landscape_orientation_${orientation.name.lowercase()}",
                                    isSelected = orientation == uiState.preferences.videoLandscapeOrientation,
                                    onClick = { onEvent(PlayerPreferencesUiEvent.UpdateVideoLandscapeOrientation(orientation)) },
                                )
                            },
                        )
                    }
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_remember_orientation"),
                        title = stringResource(id = R.string.remember_player_screen_orientation),
                        description = stringResource(id = R.string.remember_player_screen_orientation_description),
                        icon = AppIcons.PinRemember,
                        isChecked = uiState.preferences.shouldRememberPlayerScreenOrientation,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ToggleRememberPlayerScreenOrientation) },
                    )
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_remember_brightness"),
                        title = stringResource(id = R.string.remember_brightness_level),
                        description = stringResource(
                            id = R.string.remember_brightness_level_description,
                        ),
                        icon = AppIcons.Brightness,
                        isChecked = uiState.preferences.shouldRememberPlayerBrightness,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ToggleRememberBrightnessLevel) },
                    )
                }

                SettingsSectionTitle(stringResource(R.string.settings_section_playback))
                PreferenceGroup {
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_resume"),
                        title = stringResource(id = R.string.resume),
                        description = stringResource(id = R.string.resume_description),
                        icon = AppIcons.Resume,
                        isChecked = uiState.preferences.resume.isEnabled,
                        onClick = { onEvent(PlayerPreferencesUiEvent.TogglePlaybackResume) },
                    )
                    PreferenceSlider(
                        modifier = Modifier.testTag("item_settings_player_default_speed"),
                        title = stringResource(id = R.string.default_playback_speed),
                        description = uiState.preferences.defaultPlaybackSpeed.toString(),
                        icon = AppIcons.Speed,
                        value = uiState.preferences.defaultPlaybackSpeed,
                        valueRange = 0.2f..4.0f,
                        onValueChange = { onEvent(PlayerPreferencesUiEvent.UpdateDefaultPlaybackSpeed(it.round(2))) },
                        trailingContent = {
                            ResetIconButton(
                                modifier = Modifier.testTag("btn_reset_settings_player_default_speed"),
                                onClick = { onEvent(PlayerPreferencesUiEvent.UpdateDefaultPlaybackSpeed(1f)) },
                                contentDescription = stringResource(id = R.string.reset_default_playback_speed),
                            )
                        },
                    )
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_autoplay"),
                        title = stringResource(id = R.string.autoplay_settings),
                        description = stringResource(
                            id = R.string.autoplay_settings_description,
                        ),
                        icon = AppIcons.Player,
                        isChecked = uiState.preferences.shouldAutoPlay,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ToggleAutoplay) },
                    )
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_smart_skip"),
                        title = stringResource(id = R.string.smart_skip),
                        description = stringResource(id = R.string.smart_skip_enable_description),
                        icon = AppIcons.Magic,
                        isChecked = uiState.preferences.isSmartSkipEnabled,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ToggleSmartSkip) },
                    )
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_smart_skip_intro"),
                        title = stringResource(id = R.string.smart_skip_default_intro),
                        value = uiState.preferences.defaultSmartSkipIntroMs.formatSmartSkipSettingValue(),
                        icon = AppIcons.SkipNext,
                        isEnabled = uiState.preferences.isSmartSkipEnabled,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ShowDialog(PlayerPreferenceDialog.DefaultSmartSkipIntroDialog)) },
                    )
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("item_settings_player_smart_skip_outro"),
                        title = stringResource(id = R.string.smart_skip_default_outro),
                        value = uiState.preferences.defaultSmartSkipOutroMs.formatSmartSkipSettingValue(),
                        icon = AppIcons.SkipPrevious,
                        isEnabled = uiState.preferences.isSmartSkipEnabled,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ShowDialog(PlayerPreferenceDialog.DefaultSmartSkipOutroDialog)) },
                    )
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_pause_at_end_of_queue"),
                        title = stringResource(id = R.string.pause_at_end_of_queue),
                        description = stringResource(id = R.string.pause_at_end_of_queue_description),
                        icon = AppIcons.Pause,
                        isChecked = uiState.preferences.shouldPauseAtEndOfQueue,
                        onClick = { onEvent(PlayerPreferencesUiEvent.TogglePauseAtEndOfQueue) },
                    )
                }

                SettingsSectionTitle(stringResource(if (isPipFeatureSupported) R.string.settings_section_pip_background else R.string.background_play))
                PreferenceGroup {
                    if (isPipFeatureSupported) {
                        PopupMenuPreferenceItem(
                            modifier = Modifier.testTag("item_settings_player_pip_mode"),
                            title = stringResource(id = R.string.pip_mode),
                            value = uiState.preferences.pictureInPictureMode.displayName(),
                            icon = AppIcons.Pip,
                            menuItems = PictureInPictureMode.entries.map { mode ->
                                AppPopupMenuItem(
                                    text = mode.displayName(),
                                    testTag = "option_settings_player_pip_mode_${mode.name.lowercase()}",
                                    isSelected = mode == uiState.preferences.pictureInPictureMode,
                                    onClick = { onEvent(PlayerPreferencesUiEvent.UpdatePictureInPictureMode(mode)) },
                                )
                            },
                        )
                        if (uiState.preferences.pictureInPictureMode == PictureInPictureMode.CUSTOM) {
                            PopupMenuPreferenceItem(
                                modifier = Modifier.testTag("item_settings_player_custom_pip_style"),
                                title = stringResource(id = R.string.custom_pip_style),
                                value = uiState.preferences.customPictureInPictureStyle.displayName(),
                                icon = AppIcons.FloatingWindowStyle,
                                menuItems = CustomPictureInPictureStyle.entries.map { style ->
                                    AppPopupMenuItem(
                                        text = style.displayName(),
                                        testTag = "option_settings_player_custom_pip_style_${style.name.lowercase()}",
                                        isSelected = style == uiState.preferences.customPictureInPictureStyle,
                                        onClick = { onEvent(PlayerPreferencesUiEvent.UpdateCustomPictureInPictureStyle(style)) },
                                    )
                                },
                            )
                        }
                        PreferenceSwitch(
                            modifier = Modifier.testTag("switch_settings_player_auto_pip"),
                            title = stringResource(id = R.string.pip_auto_enter),
                            description = stringResource(
                                id = R.string.pip_auto_enter_description,
                            ),
                            icon = AppIcons.AutoPip,
                            isChecked = uiState.preferences.shouldAutoEnterPip,
                            onClick = { onEvent(PlayerPreferencesUiEvent.ToggleAutoPip) },
                        )
                    }
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_settings_player_background_play"),
                        title = stringResource(id = R.string.background_play),
                        description = stringResource(
                            id = R.string.background_play_description,
                        ),
                        icon = AppIcons.Headset,
                        isChecked = uiState.preferences.shouldAutoPlayInBackground,
                        onClick = { onEvent(PlayerPreferencesUiEvent.ToggleAutoBackgroundPlay) },
                    )
                }
            }
            AppVerticalScrollbar(
                state = scrollState,
                contentPadding = contentPadding,
            )
        }

        AppDialogHost(dialog = uiState.showDialog) { showDialog ->
            when (showDialog) {
                PlayerPreferenceDialog.ControllerAutoHideDialog -> {
                    ControllerAutoHideDialog(
                        preferences = uiState.preferences,
                        onDismiss = { onEvent(PlayerPreferencesUiEvent.ShowDialog(null)) },
                        onPresetSelected = {
                            onEvent(PlayerPreferencesUiEvent.UpdateControlAutoHidePreset(it))
                            onEvent(PlayerPreferencesUiEvent.ShowDialog(null))
                        },
                        onCustomConfirm = {
                            onEvent(PlayerPreferencesUiEvent.UpdateControlAutoHideTimeout(it))
                            onEvent(PlayerPreferencesUiEvent.ShowDialog(null))
                        },
                    )
                }

                PlayerPreferenceDialog.IndicatorBackgroundOpacityDialog -> {
                    IndicatorBackgroundOpacityDialog(
                        style = uiState.preferences.volumeBrightnessBarStyle,
                        initialAlpha = uiState.preferences.indicatorBackgroundAlpha,
                        onDismiss = { onEvent(PlayerPreferencesUiEvent.ShowDialog(null)) },
                        onConfirm = { alpha ->
                            onEvent(PlayerPreferencesUiEvent.UpdateIndicatorBackgroundAlpha(alpha))
                            onEvent(PlayerPreferencesUiEvent.ShowDialog(null))
                        },
                    )
                }

                PlayerPreferenceDialog.DefaultSmartSkipIntroDialog -> {
                    SmartSkipDefaultDurationDialog(
                        title = stringResource(id = R.string.smart_skip_default_intro),
                        initialDurationMs = uiState.preferences.defaultSmartSkipIntroMs,
                        onDismiss = { onEvent(PlayerPreferencesUiEvent.ShowDialog(null)) },
                        onConfirm = { durationMs ->
                            onEvent(PlayerPreferencesUiEvent.UpdateDefaultSmartSkipIntroMs(durationMs))
                            onEvent(PlayerPreferencesUiEvent.ShowDialog(null))
                        },
                    )
                }

                PlayerPreferenceDialog.DefaultSmartSkipOutroDialog -> {
                    SmartSkipDefaultDurationDialog(
                        title = stringResource(id = R.string.smart_skip_default_outro),
                        initialDurationMs = uiState.preferences.defaultSmartSkipOutroMs,
                        onDismiss = { onEvent(PlayerPreferencesUiEvent.ShowDialog(null)) },
                        onConfirm = { durationMs ->
                            onEvent(PlayerPreferencesUiEvent.UpdateDefaultSmartSkipOutroMs(durationMs))
                            onEvent(PlayerPreferencesUiEvent.ShowDialog(null))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun VolumeBrightnessBarStyle.displayName(): String = when (this) {
    VolumeBrightnessBarStyle.DEFAULT -> stringResource(R.string.volume_brightness_bar_style_default)
    VolumeBrightnessBarStyle.MD3_EXPRESSIVE -> stringResource(R.string.volume_brightness_bar_style_md3_expressive)
    VolumeBrightnessBarStyle.MECHANICAL_DIAL -> stringResource(R.string.volume_brightness_bar_style_mechanical_dial)
}

@Composable
private fun VideoLandscapeOrientation.displayName(): String = when (this) {
    VideoLandscapeOrientation.SENSOR -> stringResource(R.string.video_landscape_sensor)
    VideoLandscapeOrientation.LANDSCAPE -> stringResource(R.string.video_landscape_top_left)
    VideoLandscapeOrientation.REVERSE_LANDSCAPE -> stringResource(R.string.video_landscape_top_right)
}

@Composable
private fun PictureInPictureMode.displayName(): String = when (this) {
    PictureInPictureMode.NATIVE -> stringResource(R.string.pip_mode_native)
    PictureInPictureMode.CUSTOM -> stringResource(R.string.pip_mode_custom)
}

@Composable
private fun CustomPictureInPictureStyle.displayName(): String = when (this) {
    CustomPictureInPictureStyle.DOCK_MORPH -> stringResource(R.string.custom_pip_style_dock_morph)
    CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> stringResource(R.string.custom_pip_style_micro_expand_hud)
    CustomPictureInPictureStyle.DETACHED_ISLAND -> stringResource(R.string.custom_pip_style_detached_island)
    CustomPictureInPictureStyle.SPLIT_SHUTTER -> stringResource(R.string.custom_pip_style_split_shutter)
}

@Composable
private fun PlayerControlsLayout.displayName(): String = when (this) {
    PlayerControlsLayout.CLASSIC -> stringResource(R.string.player_controls_layout_classic)
    PlayerControlsLayout.CENTERED_MINIMAL -> stringResource(R.string.player_controls_layout_centered_minimal)
}

@Composable
private fun CenteredBottomTimeStyle.displayName(): String = when (this) {
    CenteredBottomTimeStyle.STACKED -> stringResource(R.string.player_centered_bottom_time_stacked)
    CenteredBottomTimeStyle.INLINE -> stringResource(R.string.player_centered_bottom_time_inline)
    CenteredBottomTimeStyle.SEEKBAR_SIDES -> stringResource(R.string.player_centered_bottom_time_seekbar_sides)
}

@Composable
private fun CenteredBufferingStyle.displayName(): String = when (this) {
    CenteredBufferingStyle.OUTER_RING -> stringResource(R.string.player_centered_buffering_outer_ring)
    CenteredBufferingStyle.REPLACE_ICON -> stringResource(R.string.player_centered_buffering_replace_icon)
}

@Composable
private fun ControllerAutoHideDialog(
    preferences: PlayerPreferences,
    onDismiss: () -> Unit,
    onPresetSelected: (ControllerAutoHidePreset) -> Unit,
    onCustomConfirm: (Int) -> Unit,
) {
    var isCustomSelected by rememberSaveable {
        mutableStateOf(preferences.controllerAutoHidePreset == ControllerAutoHidePreset.CUSTOM)
    }
    var value by rememberSaveable {
        mutableStateOf(preferences.controllerAutoHideTimeout.coerceAtLeast(1).toString())
    }
    val seconds = value.toIntOrNull()?.coerceAtLeast(1)
    val confirm: () -> Unit = { seconds?.let(onCustomConfirm) }

    AppDialog(
        onDismissRequest = onDismiss,
        title = stringResource(id = R.string.controller_timeout_select),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = AppDialogDefaults.contentMaxHeight).selectableGroup(),
                    ) {
                        items(ControllerAutoHidePreset.entries.toTypedArray()) {
                            RadioTextButton(
                                modifier = Modifier.testTag("option_settings_player_controller_timeout_${it.name.lowercase()}"),
                                text = it.description(preferences),
                                isSelected = when (it) {
                                    ControllerAutoHidePreset.CUSTOM -> isCustomSelected
                                    else -> !isCustomSelected && it == preferences.controllerAutoHidePreset
                                },
                                onClick = {
                                    if (it == ControllerAutoHidePreset.CUSTOM) {
                                        isCustomSelected = true
                                    } else {
                                        onPresetSelected(it)
                                    }
                                },
                            )
                        }
                    }
                }
                if (isCustomSelected) {
                    TextField(
                        value = value,
                        onValueChange = { input -> value = input.filter(Char::isDigit) },
                        modifier = Modifier.fillMaxWidth().testTag("input_settings_player_controller_timeout_custom"),
                        singleLine = true,
                        label = stringResource(R.string.enter_seconds),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { confirm() }),
                    )
                }
            }
        },
        confirmButton = {
            if (isCustomSelected) {
                TextButton(
                    text = stringResource(R.string.done),
                    modifier = Modifier.testTag("btn_settings_player_controller_timeout_custom_confirm"),
                    enabled = seconds != null,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = confirm,
                )
            } else {
                DoneButton(onClick = onDismiss)
            }
        },
        dismissButton = if (isCustomSelected) ({ CancelButton(onClick = onDismiss) }) else null,
    )
}

@Composable
private fun PlayerPreferences.controllerAutoHideDescription(): String = controllerAutoHidePreset.description(this)

@Composable
private fun ControllerAutoHidePreset.description(preferences: PlayerPreferences): String = when (this) {
    ControllerAutoHidePreset.DISABLED -> stringResource(R.string.controller_timeout_disabled)
    ControllerAutoHidePreset.FIFTEEN_SECONDS -> stringResource(R.string.controller_timeout_15_seconds)
    ControllerAutoHidePreset.ONE_MINUTE -> stringResource(R.string.controller_timeout_1_minute)
    ControllerAutoHidePreset.CUSTOM -> stringResource(R.string.controller_timeout_custom_value, preferences.controllerAutoHideTimeout)
}

@Composable
private fun IndicatorBackgroundOpacityDialog(
    style: VolumeBrightnessBarStyle,
    initialAlpha: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    var draftAlpha by rememberSaveable {
        mutableFloatStateOf(
            initialAlpha.coerceIn(
                PlayerPreferences.MIN_INDICATOR_BACKGROUND_ALPHA,
                PlayerPreferences.MAX_INDICATOR_BACKGROUND_ALPHA,
            ),
        )
    }
    val percent = (draftAlpha * 100f).roundToInt()

    AppDialog(
        onDismissRequest = onDismiss,
        title = stringResource(id = R.string.indicator_background_opacity),
        titleAction = {
            ResetIconButton(
                modifier = Modifier.testTag("btn_indicator_opacity_reset"),
                onClick = { draftAlpha = PlayerPreferences.DEFAULT_INDICATOR_BACKGROUND_ALPHA },
                contentDescription = stringResource(id = R.string.smart_skip_reset_default),
            )
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // 使用明亮渐变模拟高亮画面，便于直观判断不同透明度下的可读性。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E293B), Color(0xFF6366F1), Color(0xFFF59E0B)),
                            ),
                        )
                        .testTag("preview_indicator_opacity"),
                    contentAlignment = Alignment.Center,
                ) {
                    VolumeBrightnessIndicator(
                        style = style,
                        kind = VolumeBrightnessIndicatorKind.VOLUME,
                        value = 70,
                        maxValue = 100,
                        backgroundAlpha = draftAlpha,
                        isLightTheme = false,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixText(
                        text = stringResource(id = R.string.indicator_background_opacity_description),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    MiuixText(
                        text = "$percent%",
                        style = MiuixTheme.textStyles.body1.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("text_indicator_opacity_value"),
                    )
                }
                MiuixSlider(
                    value = draftAlpha,
                    onValueChange = { raw ->
                        draftAlpha = (raw * 100f).roundToInt() / 100f
                    },
                    valueRange = PlayerPreferences.MIN_INDICATOR_BACKGROUND_ALPHA..PlayerPreferences.MAX_INDICATOR_BACKGROUND_ALPHA,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_indicator_opacity"),
                )
            }
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
        confirmButton = {
            TextButton(
                text = stringResource(R.string.done),
                modifier = Modifier.testTag("btn_indicator_opacity_confirm"),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { onConfirm(draftAlpha) },
            )
        },
    )
}

@Composable
private fun Long.formatSmartSkipSettingValue(): String {
    if (this <= 0L) return stringResource(R.string.smart_skip_default_disabled)
    val totalSec = (this / 1_000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

@Composable
private fun SmartSkipDefaultDurationDialog(
    title: String,
    initialDurationMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var draftMs by rememberSaveable {
        mutableLongStateOf(initialDurationMs.coerceIn(0L, PlayerPreferences.MAX_DEFAULT_SMART_SKIP_MS))
    }
    val maxSec = (PlayerPreferences.MAX_DEFAULT_SMART_SKIP_MS / 1_000L).toFloat()

    AppDialog(
        onDismissRequest = onDismiss,
        title = title,
        titleAction = {
            ResetIconButton(
                modifier = Modifier.testTag("btn_smart_skip_default_reset"),
                onClick = { draftMs = 0L },
                contentDescription = stringResource(id = R.string.smart_skip_reset_default),
            )
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixText(
                    text = draftMs.formatSmartSkipSettingValue(),
                    style = MiuixTheme.textStyles.title2.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.testTag("text_smart_skip_default_value"),
                )
                MiuixSlider(
                    value = (draftMs / 1_000L).toFloat(),
                    onValueChange = { rawSec ->
                        val snappedSec = ((rawSec / 5f).roundToInt() * 5).coerceIn(0, maxSec.toInt())
                        draftMs = snappedSec * 1_000L
                    },
                    valueRange = 0f..maxSec,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_smart_skip_default"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(-15_000L to "-15s", -5_000L to "-5s", 5_000L to "+5s", 15_000L to "+15s").forEach { (delta, label) ->
                        TextButton(
                            text = label,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_smart_skip_default_step_${delta / 1_000L}"),
                            onClick = {
                                draftMs = (draftMs + delta).coerceIn(0L, PlayerPreferences.MAX_DEFAULT_SMART_SKIP_MS)
                            },
                        )
                    }
                }
            }
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
        confirmButton = {
            TextButton(
                text = stringResource(R.string.done),
                modifier = Modifier.testTag("btn_smart_skip_default_confirm"),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { onConfirm(draftMs) },
            )
        },
    )
}

@DayNightPreview
@Composable
private fun PlayerPreferencesScreenPreview() {
    OnlyPlayerTheme {
        PlayerPreferencesContent(
            uiState = PlayerPreferencesUiState(),
            onEvent = {},
        )
    }
}
