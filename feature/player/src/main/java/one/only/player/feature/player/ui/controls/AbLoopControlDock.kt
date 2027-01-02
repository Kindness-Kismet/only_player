package one.only.player.feature.player.ui.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.extensions.formatAbLoopDurationShort
import one.only.player.feature.player.extensions.formatAbLoopTimestamp
import one.only.player.feature.player.state.AbLoopEndpoint
import one.only.player.feature.player.state.AbLoopFeedback
import one.only.player.feature.player.state.AbLoopState
import one.only.player.feature.player.ui.GestureIndicatorMetrics
import one.only.player.feature.player.ui.panel.PlayerPanelTokens
import one.only.player.feature.player.ui.panel.playerSolidPanelSurface
import one.only.player.feature.player.ui.panel.playerTranslucentIndicatorSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CloseAccentColor = Color(0xFFFB7185)

private data class AbLoopNudgeOption(
    val label: String,
    val deltaMs: Long,
    val testTag: String,
    val isFine: Boolean,
)

private val AbLoopNudgeOptions = listOf(
    AbLoopNudgeOption(
        label = "-0.5s",
        deltaMs = -AbLoopState.COARSE_NUDGE_STEP_MS,
        testTag = "ab_loop_minus_500",
        isFine = false,
    ),
    AbLoopNudgeOption(
        label = "-0.01s",
        deltaMs = -AbLoopState.FINE_NUDGE_STEP_MS,
        testTag = "ab_loop_minus_10",
        isFine = true,
    ),
    AbLoopNudgeOption(
        label = "+0.01s",
        deltaMs = AbLoopState.FINE_NUDGE_STEP_MS,
        testTag = "ab_loop_plus_10",
        isFine = true,
    ),
    AbLoopNudgeOption(
        label = "+0.5s",
        deltaMs = AbLoopState.COARSE_NUDGE_STEP_MS,
        testTag = "ab_loop_plus_500",
        isFine = false,
    ),
)

@Composable
internal fun AbLoopControlDock(
    state: AbLoopState,
    durationMs: Long,
    isPortrait: Boolean,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ab_loop_dock"),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = state.isCollapsed,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ab_loop_dock_mode",
        ) { isCollapsed ->
            if (isCollapsed) {
                AbLoopCollapsedBar(
                    state = state,
                    tokens = tokens,
                    isPortrait = isPortrait,
                    onInteraction = onInteraction,
                )
            } else if (isPortrait) {
                AbLoopPortraitExpandedCard(
                    state = state,
                    durationMs = durationMs,
                    tokens = tokens,
                    onInteraction = onInteraction,
                )
            } else {
                AbLoopLandscapePill(
                    state = state,
                    durationMs = durationMs,
                    tokens = tokens,
                    onInteraction = onInteraction,
                )
            }
        }
    }
}

@Composable
private fun AbLoopLandscapePill(
    state: AbLoopState,
    durationMs: Long,
    tokens: PlayerPanelTokens,
    onInteraction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 7.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左段：A/B 端点分段切换
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(tokens.itemColor)
                .border(1.dp, tokens.itemBorderColor, CircleShape)
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LandscapeEndpointTab(
                badge = "A",
                timestamp = state.startMs.formatAbLoopTimestamp(),
                isSelected = state.activeEnd == AbLoopEndpoint.START,
                tokens = tokens,
                testTag = "ab_loop_select_a",
                onClick = {
                    onInteraction()
                    state.selectEndpoint(AbLoopEndpoint.START)
                },
            )
            LandscapeEndpointTab(
                badge = "B",
                timestamp = state.endMs.formatAbLoopTimestamp(),
                isSelected = state.activeEnd == AbLoopEndpoint.END,
                tokens = tokens,
                testTag = "ab_loop_select_b",
                onClick = {
                    onInteraction()
                    state.selectEndpoint(AbLoopEndpoint.END)
                },
            )
        }

        PillVerticalDivider(tokens)

        // 中段：四档对称微调
        AbLoopNudgeOptions.forEach { option ->
            AbLoopPillButton(
                text = option.label,
                tokens = tokens,
                isFine = option.isFine,
                testTag = option.testTag,
                onClick = {
                    onInteraction()
                    state.nudgeActiveEndpoint(option.deltaMs, durationMs)
                },
            )
        }

        PillVerticalDivider(tokens)

        // 右段：勾号确认收起与退出
        AbLoopIconCircleButton(
            icon = AppIcons.Check,
            contentDescription = stringResource(R.string.ab_loop_confirm),
            tint = tokens.onAccentColor,
            tokens = tokens,
            isPrimary = true,
            testTag = "ab_loop_confirm",
            onClick = {
                onInteraction()
                state.confirm()
            },
        )
        AbLoopIconCircleButton(
            icon = AppIcons.Close,
            contentDescription = stringResource(R.string.ab_loop_close),
            tint = CloseAccentColor,
            tokens = tokens,
            testTag = "ab_loop_close",
            onClick = {
                onInteraction()
                state.deactivate()
            },
        )
    }
}

@Composable
private fun AbLoopPortraitExpandedCard(
    state: AbLoopState,
    durationMs: Long,
    tokens: PlayerPanelTokens,
    onInteraction: () -> Unit,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val durationBadge = stringResource(
        R.string.ab_loop_duration_infinite,
        state.segmentDurationMs.formatAbLoopDurationShort(),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .playerSolidPanelSurface(tokens = tokens, shape = cardShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 顶栏：标题、无限循环时长徽章与勾号确认/退出
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixIcon(
                    imageVector = AppIcons.Loop,
                    contentDescription = null,
                    tint = tokens.accentColor,
                    modifier = Modifier.size(15.dp),
                )
                MiuixText(
                    text = stringResource(R.string.ab_loop),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.contentColor,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    MiuixText(
                        text = durationBadge,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accentColor,
                        maxLines = 1,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AbLoopIconCircleButton(
                    icon = AppIcons.Check,
                    contentDescription = stringResource(R.string.ab_loop_confirm),
                    tint = tokens.onAccentColor,
                    tokens = tokens,
                    sizeDp = 28,
                    isPrimary = true,
                    testTag = "ab_loop_confirm",
                    onClick = {
                        onInteraction()
                        state.confirm()
                    },
                )
                AbLoopIconCircleButton(
                    icon = AppIcons.Close,
                    contentDescription = stringResource(R.string.ab_loop_close),
                    tint = CloseAccentColor,
                    tokens = tokens,
                    sizeDp = 28,
                    testTag = "ab_loop_close",
                    onClick = {
                        onInteraction()
                        state.deactivate()
                    },
                )
            }
        }

        // 第 1 行：双列对称 50/50 端点卡
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PortraitEndpointCard(
                modifier = Modifier.weight(1f),
                badge = "A",
                label = stringResource(R.string.ab_loop_start_label),
                timestamp = state.startMs.formatAbLoopTimestamp(),
                isSelected = state.activeEnd == AbLoopEndpoint.START,
                tokens = tokens,
                testTag = "ab_loop_select_a",
                onClick = {
                    onInteraction()
                    state.selectEndpoint(AbLoopEndpoint.START)
                },
            )
            PortraitEndpointCard(
                modifier = Modifier.weight(1f),
                badge = "B",
                label = stringResource(R.string.ab_loop_end_label),
                timestamp = state.endMs.formatAbLoopTimestamp(),
                isSelected = state.activeEnd == AbLoopEndpoint.END,
                tokens = tokens,
                testTag = "ab_loop_select_b",
                onClick = {
                    onInteraction()
                    state.selectEndpoint(AbLoopEndpoint.END)
                },
            )
        }

        // 第 2 行：4 格等宽对称微调行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val actionShape = RoundedCornerShape(13.dp)
            AbLoopNudgeOptions.forEach { option ->
                AbLoopActionCell(
                    modifier = Modifier.weight(1f),
                    text = option.label,
                    shape = actionShape,
                    tokens = tokens,
                    isFine = option.isFine,
                    testTag = option.testTag,
                    onClick = {
                        onInteraction()
                        state.nudgeActiveEndpoint(option.deltaMs, durationMs)
                    },
                )
            }
        }
    }
}

@Composable
private fun AbLoopCollapsedBar(
    state: AbLoopState,
    tokens: PlayerPanelTokens,
    isPortrait: Boolean,
    onInteraction: () -> Unit,
) {
    val summaryText = "A ${state.startMs.formatAbLoopTimestamp()} — B ${state.endMs.formatAbLoopTimestamp()} · ${state.segmentDurationMs.formatAbLoopDurationShort()}"
    val barModifier = if (isPortrait) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    } else {
        Modifier.widthIn(min = 340.dp, max = 540.dp)
    }
    Row(
        modifier = barModifier
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
            .testTag("ab_loop_collapsed_bar"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = if (isPortrait) Modifier.weight(1f) else Modifier.weight(1f, fill = false),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixIcon(
                imageVector = AppIcons.Loop,
                contentDescription = null,
                tint = tokens.accentColor,
                modifier = Modifier.size(14.dp),
            )
            MiuixText(
                text = summaryText,
                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = tokens.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AbLoopPillButton(
                text = stringResource(R.string.ab_loop_expand),
                tokens = tokens,
                heightDp = 28,
                testTag = "ab_loop_expand",
                onClick = {
                    onInteraction()
                    state.updateCollapsed(false)
                },
            )
            AbLoopIconCircleButton(
                icon = AppIcons.Close,
                contentDescription = stringResource(R.string.ab_loop_close),
                tint = CloseAccentColor,
                tokens = tokens,
                sizeDp = 28,
                testTag = "ab_loop_close",
                onClick = {
                    onInteraction()
                    state.deactivate()
                },
            )
        }
    }
}

@Composable
private fun LandscapeEndpointTab(
    badge: String,
    timestamp: String,
    isSelected: Boolean,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
) {
    val bgColor = if (isSelected) tokens.accentColor else Color.Transparent
    val textColor = if (isSelected) tokens.onAccentColor else tokens.contentColor
    val badgeBg = if (isSelected) Color.White.copy(alpha = 0.24f) else tokens.itemColor
    Row(
        modifier = Modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .height(28.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            MiuixText(
                text = badge,
                style = MiuixTheme.textStyles.footnote2,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
            )
        }
        MiuixText(
            text = timestamp,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun PortraitEndpointCard(
    badge: String,
    label: String,
    timestamp: String,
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

    Row(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .clip(shape)
            .background(bgColor)
            .border(1.5.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            MiuixText(
                text = badge,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Bold,
                color = badgeText,
                maxLines = 1,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            MiuixText(
                text = label,
                style = MiuixTheme.textStyles.footnote2,
                color = tokens.secondaryContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MiuixText(
                text = timestamp,
                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = tokens.contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AbLoopPillButton(
    text: String,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    isFine: Boolean = false,
    heightDp: Int = 30,
) {
    val bgColor = if (isFine) tokens.accentColor.copy(alpha = 0.14f) else tokens.itemColor
    val borderColor = if (isFine) tokens.accentColor.copy(alpha = 0.42f) else tokens.itemBorderColor
    Box(
        modifier = Modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .height(heightDp.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun AbLoopActionCell(
    text: String,
    shape: Shape,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFine: Boolean = false,
) {
    val bgColor = if (isFine) tokens.accentColor.copy(alpha = 0.14f) else tokens.itemColor
    val borderColor = if (isFine) tokens.accentColor.copy(alpha = 0.42f) else tokens.itemBorderColor
    Box(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .height(36.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AbLoopIconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    sizeDp: Int = 30,
    isPrimary: Boolean = false,
) {
    val bgColor = if (isPrimary) tokens.accentColor else tokens.itemColor
    val borderColor = if (isPrimary) Color.White.copy(alpha = 0.28f) else tokens.itemBorderColor
    Box(
        modifier = Modifier
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription }
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (isPrimary) 16.dp else 15.dp),
        )
    }
}

@Composable
private fun PillVerticalDivider(tokens: PlayerPanelTokens) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(18.dp)
            .background(tokens.itemBorderColor),
    )
}

@Composable
internal fun AbLoopFeedbackIndicator(
    feedback: AbLoopFeedback,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    val text = when (feedback) {
        is AbLoopFeedback.BouncedToStart -> stringResource(R.string.ab_loop_bounced, feedback.startMs.formatAbLoopTimestamp())
        is AbLoopFeedback.EndpointUpdated -> when (feedback.endpoint) {
            AbLoopEndpoint.START -> stringResource(R.string.ab_loop_updated_start, feedback.positionMs.formatAbLoopTimestamp())
            AbLoopEndpoint.END -> stringResource(R.string.ab_loop_updated_end, feedback.positionMs.formatAbLoopTimestamp())
        }
    }
    Row(
        modifier = modifier
            .testTag("ab_loop_feedback")
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .padding(GestureIndicatorMetrics.TextPillPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(
            imageVector = AppIcons.Loop,
            contentDescription = null,
            tint = tokens.contentColor,
            modifier = Modifier.size(GestureIndicatorMetrics.StaticIconSize),
        )
        MiuixText(
            text = text,
            style = GestureIndicatorMetrics.primaryTextStyle,
            color = tokens.contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
