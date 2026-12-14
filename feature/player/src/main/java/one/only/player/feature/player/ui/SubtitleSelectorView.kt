package one.only.player.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlin.math.roundToLong
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.designsystem.components.AppTextField
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.feature.player.extensions.externalSubtitleId
import one.only.player.feature.player.extensions.externalSubtitleIds
import one.only.player.feature.player.extensions.getName
import one.only.player.feature.player.extensions.subtitleKey
import one.only.player.feature.player.state.TracksState
import one.only.player.feature.player.state.rememberSubtitleOptionsState
import one.only.player.feature.player.ui.panel.PanelActionButton
import one.only.player.feature.player.ui.panel.PanelOptionList
import one.only.player.feature.player.ui.panel.PanelOptionRow

@OptIn(UnstableApi::class)
@Composable
fun SubtitleSelectorContent(
    player: Player,
    subtitleTracksState: TracksState,
    onShowAddSubtitle: () -> Unit,
    onShowSync: () -> Unit,
    onShowDirectory: () -> Unit,
    onShowLoadingSettings: () -> Unit,
    onShowSubtitleDetails: (String) -> Unit,
    preferences: PlayerPreferences,
    canUndoRemoval: Boolean,
    onUndoRemoval: () -> Unit,
    onDismiss: () -> Unit,
) {
    val subtitleOptionsState = rememberSubtitleOptionsState(player)

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
            .padding(horizontal = 16.dp),
    ) {
        if (canUndoRemoval) {
            PanelActionButton(
                modifier = Modifier.padding(bottom = 8.dp).testTag("btn_undo_subtitle_remove"),
                text = stringResource(R.string.subtitle_undo_remove),
                onClick = onUndoRemoval,
            )
        }
        PanelOptionList(modifier = Modifier.selectableGroup()) {
            subtitleTracksState.tracks.forEachIndexed { index, track ->
                val subtitleId = track.externalSubtitleId(subtitleTracksState.addedSubtitleIds)
                PanelOptionRow(
                    isSelected = track.isSelected,
                    text = track.mediaTrackGroup.getName(C.TRACK_TYPE_TEXT, index),
                    maxTextLines = 3,
                    testTag = "item_subtitle_$index",
                    onClick = {
                        subtitleTracksState.switchTrack(index)
                        onDismiss()
                    },
                    trailingContent = { contentColor ->
                        val canManage = subtitleId != null && subtitleId in subtitleTracksState.addedSubtitleIds
                        AppIconButton(
                            modifier = Modifier.testTag("btn_subtitle_details_$index"),
                            onClick = { onShowSubtitleDetails(track.subtitleKey(player.externalSubtitleIds(), index)) },
                        ) {
                            AppIcon(
                                imageVector = if (canManage) AppIcons.MoreVert else AppIcons.Info,
                                contentDescription = stringResource(if (canManage) R.string.more_actions else R.string.subtitle_details),
                                tint = contentColor,
                            )
                        }
                    },
                )
            }
            PanelOptionRow(
                isSelected = subtitleTracksState.tracks.none { it.isSelected },
                text = stringResource(R.string.disable),
                testTag = "item_subtitle_disable",
                onClick = {
                    subtitleTracksState.switchTrack(-1)
                    onDismiss()
                },
            )
        }
        Spacer(modifier = Modifier.size(16.dp))
        PanelActionButton(
            modifier = Modifier.testTag("btn_add_subtitle"),
            text = stringResource(R.string.subtitle_add),
            onClick = onShowAddSubtitle,
        )
        Spacer(modifier = Modifier.size(16.dp))
        PreferenceGroup {
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_subtitle_sync"),
                title = stringResource(R.string.subtitle_sync),
                description = if (subtitleTracksState.tracks.any { it.isSelected }) {
                    stringResource(R.string.subtitle_sync_summary, "%.1f".format(subtitleOptionsState.delayMilliseconds / 1000f), "%.2f".format(subtitleOptionsState.speedMultiplier))
                } else {
                    stringResource(R.string.subtitle_select_before_sync)
                },
                isEnabled = subtitleTracksState.tracks.any { it.isSelected },
                icon = AppIcons.Timer,
                onClick = onShowSync,
            )
        }
        Spacer(modifier = Modifier.size(16.dp))
        PreferenceGroup {
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_subtitle_directory"),
                title = stringResource(R.string.subtitle_directory),
                description = preferences.subtitleDirectory.name.ifBlank { stringResource(R.string.subtitle_directory_not_set) },
                icon = AppIcons.Folder,
                onClick = onShowDirectory,
            )
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_subtitle_loading"),
                title = stringResource(R.string.subtitle_loading_settings),
                icon = AppIcons.Settings,
                onClick = onShowLoadingSettings,
            )
        }
    }
}

@Composable
fun AddSubtitleContent(
    onSelectSubtitleClick: () -> Unit,
    onAddOnlineSubtitleClick: (String) -> Unit,
    onShowSubtitleSearch: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isOnlineSubtitleDialogVisible by remember { mutableStateOf(false) }
    val onlineSubtitleUrl = rememberTextFieldState()
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PanelActionButton(
            modifier = Modifier.testTag("btn_open_subtitle_picker"),
            text = stringResource(R.string.open_subtitle),
            onClick = {
                onSelectSubtitleClick()
                onDismiss()
            },
        )
        PanelActionButton(
            modifier = Modifier.testTag("btn_add_online_subtitle"),
            text = stringResource(R.string.add_online_subtitle),
            onClick = { isOnlineSubtitleDialogVisible = true },
        )
        PanelActionButton(
            modifier = Modifier.testTag("btn_search_online_subtitle"),
            text = stringResource(R.string.online_subtitle_search),
            onClick = onShowSubtitleSearch,
        )
    }

    if (isOnlineSubtitleDialogVisible) {
        AppDialog(
            modifier = Modifier.testTag("dialog_online_subtitle"),
            onDismissRequest = { isOnlineSubtitleDialogVisible = false },
            title = stringResource(R.string.add_online_subtitle),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        state = onlineSubtitleUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_online_subtitle_url"),
                        singleLine = true,
                        label = stringResource(R.string.online_subtitle_url),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                        ),
                    )
                    AppText(
                        text = stringResource(R.string.online_subtitle_url_example),
                        color = rememberAppColors().onSurfaceVariant,
                        role = AppTextRole.FOOTNOTE1,
                    )
                }
            },
            confirmButton = {
                AppTextButton(
                    modifier = Modifier.testTag("btn_confirm_online_subtitle"),
                    isEnabled = onlineSubtitleUrl.text.isNotBlank(),
                    text = stringResource(R.string.online_subtitle_add),
                    isPrimary = true,
                    onClick = {
                        onAddOnlineSubtitleClick(onlineSubtitleUrl.text.toString().trim())
                        onlineSubtitleUrl.setTextAndPlaceCursorAtEnd("")
                        isOnlineSubtitleDialogVisible = false
                        onDismiss()
                    },
                )
            },
            dismissButton = {
                AppTextButton(
                    modifier = Modifier.testTag("btn_cancel_online_subtitle"),
                    text = stringResource(R.string.cancel),
                    onClick = { isOnlineSubtitleDialogVisible = false },
                )
            },
        )
    }
}

@Composable
fun SubtitleSyncContent(
    player: Player,
    tracksState: TracksState,
    onUnavailable: () -> Unit,
) {
    val options = rememberSubtitleOptionsState(player)
    val selected = tracksState.tracks.withIndex().firstOrNull { it.value.isSelected }
    LaunchedEffect(selected) {
        if (selected == null) onUnavailable()
    }
    if (selected == null) return
    Column(
        modifier = Modifier.testTag("panel_subtitle_sync").verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppText(selected.value.mediaTrackGroup.getName(C.TRACK_TYPE_TEXT, selected.index))
        AppText(stringResource(R.string.subtitle_sync_scope), role = AppTextRole.FOOTNOTE1)
        DelayInput(options.delayMilliseconds, options::setDelay)
        SpeedInput(options.speedMultiplier, options::setSpeed)
        PanelActionButton(
            modifier = Modifier.testTag("btn_reset_subtitle_calibration"),
            text = stringResource(R.string.subtitle_calibration_reset),
            onClick = options::reset,
        )
    }
}

@Composable
private fun DelayInput(
    value: Long,
    onValueChange: (Long) -> Unit,
) {
    val state = rememberTextFieldState(if (value == 0L) "0" else "%.2f".format(value / 1000.0))

    LaunchedEffect(value) {
        val target = if (value == 0L) "0" else "%.2f".format(value / 1000.0)
        val current = state.text.toString().toDoubleOrNull() ?: 0.0
        if (current == (value / 1000.0)) return@LaunchedEffect
        state.setTextAndPlaceCursorAtEnd(target)
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { newValue ->
            val cleanedValue = newValue.trimStart()
            if (cleanedValue == "-" || cleanedValue == ".") return@collect
            val decimalPattern = "^-?\\d*\\.?\\d{0,2}$".toRegex()
            if (!cleanedValue.matches(decimalPattern)) return@collect
            runCatching {
                val doubleValue = cleanedValue.toDoubleOrNull() ?: 0.0
                onValueChange((doubleValue * 1000).roundToLong())
            }
        }
    }

    NumberChooserInput(
        title = stringResource(R.string.subtitle_delay_seconds),
        state = state,
        textFieldTestTag = "input_subtitle_delay",
        decrementButtonTestTag = "btn_subtitle_delay_decrement",
        incrementButtonTestTag = "btn_subtitle_delay_increment",
        onIncrement = { onValueChange(value + 100) },
        onDecrement = { onValueChange(value - 100) },
    )
}

@Composable
private fun SpeedInput(
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    val state = rememberTextFieldState(if (value == 1f) "1" else "%.2f".format(value))

    LaunchedEffect(value) {
        val target = if (value == 1f) "1" else "%.2f".format(value)
        val current = state.text.toString().toFloatOrNull() ?: 0f
        if (current == value) return@LaunchedEffect
        state.setTextAndPlaceCursorAtEnd(target)
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { newValue ->
            val cleanedValue = newValue.trimStart()
            if (cleanedValue == ".") return@collect
            val decimalPattern = "^\\d*\\.?\\d{0,2}$".toRegex()
            if (!cleanedValue.matches(decimalPattern)) return@collect
            runCatching {
                val floatValue = cleanedValue.toFloatOrNull() ?: 1f
                onValueChange(floatValue)
            }
        }
    }

    NumberChooserInput(
        title = stringResource(R.string.subtitle_speed_multiplier),
        state = state,
        textFieldTestTag = "input_subtitle_speed",
        decrementButtonTestTag = "btn_subtitle_speed_decrement",
        incrementButtonTestTag = "btn_subtitle_speed_increment",
        onIncrement = { onValueChange(value + 0.1f) },
        onDecrement = { onValueChange(value - 0.1f) },
    )
}

@Composable
private fun NumberChooserInput(
    modifier: Modifier = Modifier,
    title: String,
    state: TextFieldState,
    textFieldTestTag: String? = null,
    decrementButtonTestTag: String? = null,
    incrementButtonTestTag: String? = null,
    onIncrement: () -> Unit = {},
    onDecrement: () -> Unit = {},
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppIconButton(
            onClick = { },
            modifier = Modifier
                .then(decrementButtonTestTag?.let(Modifier::testTag) ?: Modifier)
                .repeatingClickable(onClick = onDecrement),
        ) {
            AppIcon(
                painter = painterResource(R.drawable.ic_remove),
                contentDescription = null,
            )
        }
        AppTextField(
            state = state,
            modifier = Modifier
                .weight(1f)
                .then(textFieldTestTag?.let(Modifier::testTag) ?: Modifier),
            singleLine = true,
            label = title,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
            ),
        )
        AppIconButton(
            onClick = { },
            modifier = Modifier
                .then(incrementButtonTestTag?.let(Modifier::testTag) ?: Modifier)
                .repeatingClickable(onClick = onIncrement),
        ) {
            AppIcon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
            )
        }
    }
}

private fun Modifier.repeatingClickable(
    isEnabled: Boolean = true,
    maxDelayMillis: Long = 200,
    minDelayMillis: Long = 5,
    delayDecayFactor: Float = .20f,
    onClick: () -> Unit,
): Modifier = composed {
    val updatedOnClick by rememberUpdatedState(onClick)

    this.pointerInput(isEnabled) {
        coroutineScope {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val heldButtonJob = launch {
                    var currentDelayMillis = maxDelayMillis
                    while (isEnabled && down.pressed) {
                        updatedOnClick()
                        delay(currentDelayMillis)
                        val nextMillis = currentDelayMillis - (currentDelayMillis * delayDecayFactor)
                        currentDelayMillis = nextMillis.toLong().coerceAtLeast(minDelayMillis)
                    }
                }
                waitForUpOrCancellation()
                heldButtonJob.cancel()
            }
        }
    }
}
