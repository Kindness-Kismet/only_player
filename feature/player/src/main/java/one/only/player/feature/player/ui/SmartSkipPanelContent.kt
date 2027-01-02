package one.only.player.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

// 融合已有 PanelSwitchRow/PanelActionButton 与方案 C 对称 50/50 双列时间卡美学。
@Composable
internal fun SmartSkipPanelContent(
    state: SmartSkipState,
    currentPositionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    var selectedTarget by remember { mutableStateOf(SmartSkipKind.INTRO) }
    val introDurationMs = state.resolvedIntro?.durationMs ?: state.currentFolderRuleIntroMs
    val outroDurationMs = state.resolvedOutro?.durationMs ?: state.currentFolderRuleOutroMs
    val maxManualMs = state.maxManualRuleDurationMs(durationMs)
    val folderName = state.currentFolderPath?.name?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.smart_skip_folder_unknown)
    val introSourceText = sourceLabel(state.resolvedIntro, state.isDetectingAudio)
    val outroSourceText = sourceLabel(state.resolvedOutro, state.isDetectingAudio)
    val hasFolderRule = state.currentFolderRuleIntroMs > 0L || state.currentFolderRuleOutroMs > 0L
    val controlsAlpha = if (state.isEnabled) 1f else 0.55f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
            .testTag("panel_smart_skip"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PanelSwitchRow(
            text = stringResource(R.string.smart_skip_enable),
            isChecked = state.isEnabled,
            onCheckedChange = state::setSmartSkipEnabled,
            testTag = "switch_smart_skip",
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.itemColor)
                .border(1.dp, tokens.itemBorderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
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

        // 50/50 对称双列时间卡（沿用 AbLoopPortraitExpandedCard 交互语言）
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

        // 单行快捷步进胶囊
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
                onClick = {
                    applyDelta(state, selectedTarget, -STEP_COARSE_MS, maxManualMs)
                },
            )
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "-5s",
                tokens = tokens,
                isFine = true,
                testTag = "btn_smart_skip_minus_5",
                onClick = {
                    applyDelta(state, selectedTarget, -STEP_FINE_MS, maxManualMs)
                },
            )
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "+5s",
                tokens = tokens,
                isFine = true,
                testTag = "btn_smart_skip_plus_5",
                onClick = {
                    applyDelta(state, selectedTarget, STEP_FINE_MS, maxManualMs)
                },
            )
            StepPillButton(
                modifier = Modifier.weight(1f),
                text = "+15s",
                tokens = tokens,
                isFine = false,
                testTag = "btn_smart_skip_plus_15",
                onClick = {
                    applyDelta(state, selectedTarget, STEP_COARSE_MS, maxManualMs)
                },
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
                        state.updateFolderRule(
                            introDurationMs = safePos.coerceIn(0L, maxManualMs),
                            outroDurationMs = state.currentFolderRuleOutroMs,
                        )
                    } else {
                        val safeDuration = durationMs.coerceAtLeast(safePos)
                        val outroMs = (safeDuration - safePos).coerceIn(0L, maxManualMs)
                        state.updateFolderRule(
                            introDurationMs = state.currentFolderRuleIntroMs,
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
                    .weight(1f)
                    .testTag("btn_smart_skip_redetect"),
                text = stringResource(R.string.smart_skip_redetect),
                isEnabled = state.isEnabled && !state.isDetectingAudio,
                onClick = state::redetectAudio,
            )
            PanelActionButton(
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_smart_skip_clear_folder"),
                text = stringResource(R.string.smart_skip_clear_folder),
                isEnabled = hasFolderRule,
                onClick = state::clearFolderRule,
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
    if (target == SmartSkipKind.INTRO) {
        val base = state.currentFolderRuleIntroMs.takeIf { it > 0L } ?: (state.resolvedIntro?.durationMs ?: 0L)
        state.updateFolderRule(
            introDurationMs = (base + deltaMs).coerceIn(0L, maxManualMs),
            outroDurationMs = state.currentFolderRuleOutroMs,
        )
    } else {
        val base = state.currentFolderRuleOutroMs.takeIf { it > 0L } ?: (state.resolvedOutro?.durationMs ?: 0L)
        state.updateFolderRule(
            introDurationMs = state.currentFolderRuleIntroMs,
            outroDurationMs = (base + deltaMs).coerceIn(0L, maxManualMs),
        )
    }
}

@Composable
private fun sourceLabel(
    segment: SmartSkipSegment?,
    isDetecting: Boolean,
): String = when (segment?.source) {
    SmartSkipSegmentSource.FOLDER_RULE -> stringResource(R.string.smart_skip_source_folder)
    SmartSkipSegmentSource.CHAPTER -> stringResource(R.string.smart_skip_source_chapter)
    SmartSkipSegmentSource.AUDIO_MATCH -> stringResource(R.string.smart_skip_source_audio)
    null -> if (isDetecting) {
        stringResource(R.string.smart_skip_source_detecting)
    } else {
        stringResource(R.string.smart_skip_source_none)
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
    val bgColor = if (isSelected) tokens.accentColor.copy(alpha = 0.18f) else tokens.itemColor
    val borderColor = if (isSelected) tokens.accentColor.copy(alpha = 0.72f) else tokens.itemBorderColor
    val badgeBg = if (isSelected) tokens.accentColor else tokens.itemColor
    val badgeText = if (isSelected) tokens.onAccentColor else tokens.contentColor

    Column(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = "$label $durationText" }
            .clip(shape)
            .background(bgColor)
            .border(1.5.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
    val borderColor = when {
        isPrimary -> tokens.accentColor
        isFine -> tokens.accentColor.copy(alpha = 0.42f)
        else -> tokens.itemBorderColor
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
            .height(34.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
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
