package one.only.player.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.model.SmartSkipSegment
import one.only.player.core.model.SmartSkipSegmentSource
import one.only.player.core.ui.R
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.state.SmartSkipKind
import one.only.player.feature.player.state.SmartSkipState
import one.only.player.feature.player.ui.panel.PanelActionButton
import one.only.player.feature.player.ui.panel.PanelSwitchRow
import one.only.player.feature.player.ui.panel.PlayerPanelTokens
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val STEP_COARSE_MS = 15_000L
private const val STEP_FINE_MS = 5_000L

// 质感 3 无界纯色面板：仅保留内嵌章节与自定义值，默认仅作用于本片会话并支持一键应用到本目录。
@Composable
internal fun SmartSkipPanelContent(
    state: SmartSkipState,
    currentPositionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    var selectedTarget by remember { mutableStateOf(SmartSkipKind.INTRO) }
    val introDurationMs = state.currentIntroDurationForEdit()
    val outroDurationMs = state.currentOutroDurationForEdit()
    val maxManualMs = state.maxManualRuleDurationMs(durationMs)
    val folderName = state.currentFolderPath?.name?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.smart_skip_folder_unknown)
    val introSourceText = sourceLabel(state.resolvedIntro)
    val outroSourceText = sourceLabel(state.resolvedOutro)
    val hasFolderRule = state.hasFolderRule
    val hasSessionOverride = state.hasSessionOverride
    val controlsAlpha = if (state.isEnabled) 1f else 0.55f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 14.dp)
            .testTag("panel_smart_skip"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PanelSwitchRow(
            text = stringResource(R.string.smart_skip_session_enable),
            isChecked = state.isEnabled,
            onCheckedChange = state::setSessionEnabled,
            testTag = "switch_smart_skip",
        )

        if (state.hasEmbeddedChapter) {
            SmartSkipModeSwitchRow(
                isPreferChapter = state.sessionPreferChapter,
                tokens = tokens,
                onSelectChapter = { state.selectSessionPreferChapter(true) },
                onSelectCustom = { state.selectSessionPreferChapter(false) },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.itemColor)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            MiuixText(
                text = stringResource(R.string.smart_skip_folder_scope, folderName),
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = tokens.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MiuixText(
                text = stringResource(R.string.smart_skip_status_summary, introSourceText, outroSourceText),
                style = MiuixTheme.textStyles.footnote2,
                color = tokens.secondaryContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("text_smart_skip_sources"),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(controlsAlpha),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmartSkipDurationCard(
                modifier = Modifier.weight(1f),
                badge = "OP",
                label = stringResource(R.string.smart_skip_intro_label),
                durationText = introDurationMs.milliseconds.formatted(),
                isSelected = selectedTarget == SmartSkipKind.INTRO,
                tokens = tokens,
                testTag = "card_smart_skip_intro",
                onClick = { selectedTarget = SmartSkipKind.INTRO },
            )
            SmartSkipDurationCard(
                modifier = Modifier.weight(1f),
                badge = "ED",
                label = stringResource(R.string.smart_skip_outro_label),
                durationText = outroDurationMs.milliseconds.formatted(),
                isSelected = selectedTarget == SmartSkipKind.OUTRO,
                tokens = tokens,
                testTag = "card_smart_skip_outro",
                onClick = { selectedTarget = SmartSkipKind.OUTRO },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(controlsAlpha),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "-15s",
                tokens = tokens,
                isFine = false,
                testTag = "btn_smart_skip_minus_15",
                onClick = { applyDelta(state, selectedTarget, -STEP_COARSE_MS, maxManualMs) },
            )
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "-5s",
                tokens = tokens,
                isFine = true,
                testTag = "btn_smart_skip_minus_5",
                onClick = { applyDelta(state, selectedTarget, -STEP_FINE_MS, maxManualMs) },
            )
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "+5s",
                tokens = tokens,
                isFine = true,
                testTag = "btn_smart_skip_plus_5",
                onClick = { applyDelta(state, selectedTarget, STEP_FINE_MS, maxManualMs) },
            )
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "+15s",
                tokens = tokens,
                isFine = false,
                testTag = "btn_smart_skip_plus_15",
                onClick = { applyDelta(state, selectedTarget, STEP_COARSE_MS, maxManualMs) },
            )
            StepPillButton(
                modifier = Modifier.weight(1.25f),
                text = stringResource(R.string.smart_skip_set_current),
                tokens = tokens,
                isPrimary = true,
                testTag = "btn_smart_skip_set_current",
                onClick = {
                    val safePos = currentPositionMs.coerceAtLeast(0L)
                    if (selectedTarget == SmartSkipKind.INTRO) {
                        state.updateSessionCustomDurations(
                            introDurationMs = safePos.coerceIn(0L, maxManualMs),
                            outroDurationMs = state.currentOutroDurationForEdit(),
                        )
                    } else {
                        val safeDuration = durationMs.coerceAtLeast(safePos)
                        val outroMs = (safeDuration - safePos).coerceIn(0L, maxManualMs)
                        state.updateSessionCustomDurations(
                            introDurationMs = state.currentIntroDurationForEdit(),
                            outroDurationMs = outroMs,
                        )
                    }
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanelActionButton(
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("btn_smart_skip_apply_folder"),
                text = stringResource(R.string.smart_skip_apply_folder),
                isProminent = true,
                isEnabled = state.currentFolderPath != null,
                onClick = state::applyCurrentToFolder,
            )
            PanelActionButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag(if (hasFolderRule) "btn_smart_skip_clear_folder" else "btn_smart_skip_reset_default"),
                text = stringResource(
                    if (hasFolderRule) R.string.smart_skip_clear_folder else R.string.smart_skip_reset_default,
                ),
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
}

private fun applyDelta(
    state: SmartSkipState,
    target: SmartSkipKind,
    deltaMs: Long,
    maxManualMs: Long,
) {
    val currentIntro = state.currentIntroDurationForEdit()
    val currentOutro = state.currentOutroDurationForEdit()
    if (target == SmartSkipKind.INTRO) {
        state.updateSessionCustomDurations(
            introDurationMs = (currentIntro + deltaMs).coerceIn(0L, maxManualMs),
            outroDurationMs = currentOutro,
        )
    } else {
        state.updateSessionCustomDurations(
            introDurationMs = currentIntro,
            outroDurationMs = (currentOutro + deltaMs).coerceIn(0L, maxManualMs),
        )
    }
}

@Composable
private fun sourceLabel(segment: SmartSkipSegment?): String = when (segment?.source) {
    SmartSkipSegmentSource.SESSION_CUSTOM -> stringResource(R.string.smart_skip_source_session)
    SmartSkipSegmentSource.FOLDER_RULE -> stringResource(R.string.smart_skip_source_folder)
    SmartSkipSegmentSource.CHAPTER -> stringResource(R.string.smart_skip_source_chapter)
    SmartSkipSegmentSource.GLOBAL_DEFAULT -> stringResource(R.string.smart_skip_source_global)
    null -> stringResource(R.string.smart_skip_source_none)
}

@Composable
private fun SmartSkipModeSwitchRow(
    isPreferChapter: Boolean,
    tokens: PlayerPanelTokens,
    onSelectChapter: () -> Unit,
    onSelectCustom: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(tokens.itemColor)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ModeSegmentButton(
            modifier = Modifier.weight(1f),
            text = stringResource(R.string.smart_skip_mode_chapter),
            isSelected = isPreferChapter,
            tokens = tokens,
            testTag = "btn_smart_skip_mode_chapter",
            onClick = onSelectChapter,
        )
        ModeSegmentButton(
            modifier = Modifier.weight(1f),
            text = stringResource(R.string.smart_skip_mode_custom),
            isSelected = !isPreferChapter,
            tokens = tokens,
            testTag = "btn_smart_skip_mode_custom",
            onClick = onSelectCustom,
        )
    }
}

@Composable
private fun ModeSegmentButton(
    text: String,
    isSelected: Boolean,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = text }
            .height(32.dp)
            .clip(CircleShape)
            .background(if (isSelected) tokens.accentColor else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
            color = if (isSelected) tokens.onAccentColor else tokens.secondaryContentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun SmartSkipDurationCard(
    badge: String,
    label: String,
    durationText: String,
    isSelected: Boolean,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val bgColor = if (isSelected) tokens.accentColor.copy(alpha = 0.16f) else tokens.itemColor
    val badgeBg = if (isSelected) tokens.accentColor else tokens.containerColor
    val badgeText = if (isSelected) tokens.onAccentColor else tokens.contentColor

    Column(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = "$label $durationText" }
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                MiuixText(
                    text = badge,
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.Bold,
                    color = badgeText,
                    maxLines = 1,
                )
            }
            MiuixText(
                text = label,
                style = MiuixTheme.textStyles.footnote2,
                color = tokens.secondaryContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MiuixText(
            text = durationText,
            style = MiuixTheme.textStyles.title3.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = tokens.contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun StepPillButton(
    text: String,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFine: Boolean = false,
    isPrimary: Boolean = false,
) {
    val bgColor = when {
        isPrimary -> tokens.accentColor
        isFine -> tokens.accentColor.copy(alpha = 0.14f)
        else -> tokens.itemColor
    }
    val textColor = when {
        isPrimary -> tokens.onAccentColor
        isFine -> tokens.accentColor
        else -> tokens.contentColor
    }

    Box(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .height(32.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
