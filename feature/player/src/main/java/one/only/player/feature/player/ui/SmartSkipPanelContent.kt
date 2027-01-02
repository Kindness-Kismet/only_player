package one.only.player.feature.player.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.model.SmartSkipSegment
import one.only.player.core.model.SmartSkipSegmentSource
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceItem
import one.only.player.core.ui.components.PreferenceSlider
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.components.ResetIconButton
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.state.SmartSkipState
import one.only.player.feature.player.ui.panel.PanelChip
import one.only.player.feature.player.ui.panel.PlayerPanelTokens
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

// 与滤镜、均衡器和字幕详情子面板对齐：统一使用 PreferenceGroup / Switch / Slider / Item 原生组件。
@Composable
internal fun SmartSkipPanelContent(
    state: SmartSkipState,
    currentPositionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    val scrollState = rememberScrollState()
    val introDurationMs = state.currentIntroDurationForEdit()
    val outroDurationMs = state.currentOutroDurationForEdit()
    val maxManualMs = state.maxManualRuleDurationMs(durationMs)
    val maxManualSeconds = (maxManualMs / 1000L).toInt().coerceAtLeast(0)
    val sliderEnabled = state.isEnabled && maxManualSeconds > 0
    val sliderMax = maxManualSeconds.coerceAtLeast(1).toFloat()
    val folderName = state.currentFolderPath?.name?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.smart_skip_folder_unknown)
    val introSourceText = sourceLabel(state.resolvedIntro)
    val outroSourceText = sourceLabel(state.resolvedOutro)
    val hasFolderRule = state.hasFolderRule
    val hasSessionOverride = state.hasSessionOverride
    val folderScopeText = stringResource(R.string.smart_skip_folder_scope, folderName)
    val statusSummaryText = stringResource(R.string.smart_skip_status_summary, introSourceText, outroSourceText)
    val cardBorderModifier = Modifier.panelCardBorder(tokens)

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .testTag("panel_smart_skip"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PreferenceGroup(modifier = cardBorderModifier) {
                PreferenceSwitch(
                    modifier = Modifier.testTag("switch_smart_skip"),
                    title = stringResource(R.string.smart_skip_session_enable),
                    description = "$folderScopeText · $statusSummaryText",
                    icon = AppIcons.SkipNext,
                    isChecked = state.isEnabled,
                    onClick = { state.setSessionEnabled(!state.isEnabled) },
                )
            }

            if (state.hasEmbeddedChapter) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PanelChip(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.smart_skip_mode_chapter),
                        isSelected = state.sessionPreferChapter,
                        testTag = "btn_smart_skip_mode_chapter",
                        onClick = { state.selectSessionPreferChapter(true) },
                    )
                    PanelChip(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.smart_skip_mode_custom),
                        isSelected = !state.sessionPreferChapter,
                        testTag = "btn_smart_skip_mode_custom",
                        onClick = { state.selectSessionPreferChapter(false) },
                    )
                }
            }

            PreferenceGroup(modifier = cardBorderModifier) {
                SmartSkipDurationSliderRow(
                    title = stringResource(R.string.smart_skip_intro_label),
                    description = "${introDurationMs.milliseconds.formatted()} · $introSourceText",
                    icon = AppIcons.SkipNext,
                    durationMs = introDurationMs,
                    sliderMax = sliderMax,
                    isEnabled = sliderEnabled,
                    isSetCurrentEnabled = state.isEnabled,
                    sliderTestTag = "slider_smart_skip_intro",
                    setCurrentTestTag = "btn_smart_skip_intro_set_current",
                    resetTestTag = "btn_smart_skip_intro_reset",
                    onDurationChange = { newMs ->
                        state.updateSessionCustomDurations(
                            introDurationMs = newMs,
                            outroDurationMs = state.currentOutroDurationForEdit(),
                        )
                    },
                    onSetCurrent = {
                        val safePos = currentPositionMs.coerceAtLeast(0L)
                        state.updateSessionCustomDurations(
                            introDurationMs = safePos.coerceIn(0L, maxManualMs),
                            outroDurationMs = state.currentOutroDurationForEdit(),
                        )
                    },
                    onReset = {
                        state.updateSessionCustomDurations(
                            introDurationMs = 0L,
                            outroDurationMs = state.currentOutroDurationForEdit(),
                        )
                    },
                )
                SmartSkipDurationSliderRow(
                    title = stringResource(R.string.smart_skip_outro_label),
                    description = "${outroDurationMs.milliseconds.formatted()} · $outroSourceText",
                    icon = AppIcons.SkipPrevious,
                    durationMs = outroDurationMs,
                    sliderMax = sliderMax,
                    isEnabled = sliderEnabled,
                    isSetCurrentEnabled = state.isEnabled,
                    sliderTestTag = "slider_smart_skip_outro",
                    setCurrentTestTag = "btn_smart_skip_outro_set_current",
                    resetTestTag = "btn_smart_skip_outro_reset",
                    onDurationChange = { newMs ->
                        state.updateSessionCustomDurations(
                            introDurationMs = state.currentIntroDurationForEdit(),
                            outroDurationMs = newMs,
                        )
                    },
                    onSetCurrent = {
                        val safePos = currentPositionMs.coerceAtLeast(0L)
                        val safeDuration = durationMs.coerceAtLeast(safePos)
                        val outroMs = (safeDuration - safePos).coerceIn(0L, maxManualMs)
                        state.updateSessionCustomDurations(
                            introDurationMs = state.currentIntroDurationForEdit(),
                            outroDurationMs = outroMs,
                        )
                    },
                    onReset = {
                        state.updateSessionCustomDurations(
                            introDurationMs = state.currentIntroDurationForEdit(),
                            outroDurationMs = 0L,
                        )
                    },
                )
            }

            PreferenceGroup(modifier = cardBorderModifier) {
                PreferenceItem(
                    modifier = Modifier.testTag("btn_smart_skip_apply_folder"),
                    title = stringResource(R.string.smart_skip_apply_folder),
                    description = folderScopeText,
                    icon = AppIcons.Folder,
                    isEnabled = state.currentFolderPath != null,
                    onClick = state::applyCurrentToFolder,
                )
                PreferenceItem(
                    modifier = Modifier.testTag(
                        if (hasFolderRule) "btn_smart_skip_clear_folder" else "btn_smart_skip_reset_default",
                    ),
                    title = stringResource(
                        if (hasFolderRule) R.string.smart_skip_clear_folder else R.string.smart_skip_reset_default,
                    ),
                    icon = if (hasFolderRule) AppIcons.Delete else AppIcons.History,
                    isEnabled = hasFolderRule || hasSessionOverride,
                    onClick = {
                        if (hasFolderRule) {
                            state.clearFolderRule()
                        } else {
                            state.resetSessionOverride()
                        }
                    },
                )
            }
        }
        AppVerticalScrollbar(
            state = scrollState,
            contentPadding = PaddingValues(bottom = 20.dp),
        )
    }
}

@Composable
private fun SmartSkipDurationSliderRow(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    durationMs: Long,
    sliderMax: Float,
    isEnabled: Boolean,
    isSetCurrentEnabled: Boolean,
    sliderTestTag: String,
    setCurrentTestTag: String,
    resetTestTag: String,
    onDurationChange: (Long) -> Unit,
    onSetCurrent: () -> Unit,
    onReset: () -> Unit,
) {
    val currentSeconds = (durationMs / 1000L).toInt()
    PreferenceSlider(
        modifier = Modifier.testTag(sliderTestTag),
        title = title,
        description = description,
        icon = icon,
        isEnabled = isEnabled,
        value = currentSeconds.toFloat().coerceIn(0f, sliderMax),
        valueRange = 0f..sliderMax,
        onValueChange = { raw ->
            val newSeconds = raw.roundToInt()
            if (newSeconds != currentSeconds) {
                onDurationChange(newSeconds * 1000L)
            }
        },
        trailingContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelChip(
                    modifier = Modifier.alpha(if (isSetCurrentEnabled) 1f else 0.4f),
                    text = stringResource(R.string.smart_skip_set_current),
                    isSelected = false,
                    testTag = setCurrentTestTag,
                    onClick = {
                        if (isSetCurrentEnabled) onSetCurrent()
                    },
                )
                ResetIconButton(
                    modifier = Modifier.testTag(resetTestTag),
                    enabled = isSetCurrentEnabled && durationMs > 0L,
                    onClick = onReset,
                    contentDescription = stringResource(R.string.smart_skip_reset_default),
                )
            }
        },
    )
}

@Composable
private fun sourceLabel(segment: SmartSkipSegment?): String = when (segment?.source) {
    SmartSkipSegmentSource.SESSION_CUSTOM -> stringResource(R.string.smart_skip_source_session)
    SmartSkipSegmentSource.FOLDER_RULE -> stringResource(R.string.smart_skip_source_folder)
    SmartSkipSegmentSource.CHAPTER -> stringResource(R.string.smart_skip_source_chapter)
    SmartSkipSegmentSource.GLOBAL_DEFAULT -> stringResource(R.string.smart_skip_source_global)
    null -> stringResource(R.string.smart_skip_source_none)
}

private fun Modifier.panelCardBorder(tokens: PlayerPanelTokens): Modifier = if (tokens.itemBorderColor != Color.Transparent) {
    border(0.8.dp, tokens.itemBorderColor, RoundedCornerShape(16.dp))
} else {
    this
}
