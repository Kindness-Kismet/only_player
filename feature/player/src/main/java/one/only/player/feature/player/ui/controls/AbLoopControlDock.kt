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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.extensions.formatAbLoopDurationShort
import one.only.player.feature.player.extensions.formatAbLoopTimestamp
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.state.AbLoopEndpoint
import one.only.player.feature.player.state.AbLoopFeedback
import one.only.player.feature.player.state.AbLoopState
import one.only.player.feature.player.ui.panel.PlayerPanelTokens
import one.only.player.feature.player.ui.panel.playerFrostedPanelSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CloseAccentColor = Color(0xFFFB7185)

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
        if (isPortrait) {
            AbLoopPortraitDock(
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

@Composable
private fun AbLoopLandscapePill(
    state: AbLoopState,
    durationMs: Long,
    tokens: PlayerPanelTokens,
    onInteraction: () -> Unit,
) {
    val limitText = abLoopLimitText(state.loopLimit)
    val setNowText = stringResource(
        if (state.activeEnd == AbLoopEndpoint.START) {
            R.string.ab_loop_set_start_short
        } else {
            R.string.ab_loop_set_end_short
        },
    )

    Row(
        modifier = Modifier
            .playerFrostedPanelSurface(tokens = tokens, shape = CircleShape)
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

        // 中段：微调与此刻落点
        AbLoopPillButton(
            text = "-0.5s",
            tokens = tokens,
            testTag = "ab_loop_minus",
            onClick = {
                onInteraction()
                state.nudgeActiveEndpoint(-AbLoopState.NUDGE_STEP_MS, durationMs)
            },
        )
        AbLoopPillButton(
            text = setNowText,
            tokens = tokens,
            isPrimary = true,
            testTag = "ab_loop_set_now",
            onClick = {
                onInteraction()
                state.markActiveEndpointAtCurrentPosition(durationMs)
            },
        )
        AbLoopPillButton(
            text = "+0.5s",
            tokens = tokens,
            testTag = "ab_loop_plus",
            onClick = {
                onInteraction()
                state.nudgeActiveEndpoint(AbLoopState.NUDGE_STEP_MS, durationMs)
            },
        )

        PillVerticalDivider(tokens)

        // 右段：循环次数与关闭
        AbLoopPillButton(
            text = limitText,
            tokens = tokens,
            testTag = "ab_loop_cycle_count",
            onClick = {
                onInteraction()
                state.cycleLoopLimit()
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
private fun AbLoopPortraitDock(
    state: AbLoopState,
    durationMs: Long,
    tokens: PlayerPanelTokens,
    onInteraction: () -> Unit,
) {
    AnimatedContent(
        targetState = state.isPortraitCollapsed,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "ab_loop_portrait_mode",
    ) { isCollapsed ->
        if (isCollapsed) {
            AbLoopPortraitCollapsedBar(
                state = state,
                tokens = tokens,
                onInteraction = onInteraction,
            )
        } else {
            AbLoopPortraitExpandedCard(
                state = state,
                durationMs = durationMs,
                tokens = tokens,
                onInteraction = onInteraction,
            )
        }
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
    val durationLabel = state.segmentDurationMs.formatAbLoopDurationShort()
    val iterationBadge = if (state.loopLimit > 0) {
        stringResource(R.string.ab_loop_iteration_limited, durationLabel, state.currentIteration, state.loopLimit)
    } else {
        stringResource(R.string.ab_loop_iteration_infinite, durationLabel, state.currentIteration)
    }
    val setNowText = stringResource(
        if (state.activeEnd == AbLoopEndpoint.START) {
            R.string.ab_loop_set_start_now
        } else {
            R.string.ab_loop_set_end_now
        },
    )
    val limitText = abLoopLimitText(state.loopLimit)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .playerFrostedPanelSurface(tokens = tokens, shape = cardShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 顶栏：标题、时长轮次徽章与收起/退出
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
                        text = iterationBadge,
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
                    icon = AppIcons.ExpandMore,
                    contentDescription = stringResource(R.string.ab_loop_collapse),
                    tint = tokens.contentColor,
                    tokens = tokens,
                    sizeDp = 28,
                    testTag = "ab_loop_collapse",
                    onClick = {
                        onInteraction()
                        state.updatePortraitCollapsed(true)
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

        // 第 2 行：4 格对齐操作行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val actionShape = RoundedCornerShape(13.dp)
            AbLoopActionCell(
                modifier = Modifier.width(54.dp),
                text = "-0.5s",
                shape = actionShape,
                tokens = tokens,
                testTag = "ab_loop_minus",
                onClick = {
                    onInteraction()
                    state.nudgeActiveEndpoint(-AbLoopState.NUDGE_STEP_MS, durationMs)
                },
            )
            AbLoopActionCell(
                modifier = Modifier.weight(1f),
                text = setNowText,
                shape = actionShape,
                tokens = tokens,
                isPrimary = true,
                testTag = "ab_loop_set_now",
                onClick = {
                    onInteraction()
                    state.markActiveEndpointAtCurrentPosition(durationMs)
                },
            )
            AbLoopActionCell(
                modifier = Modifier.width(54.dp),
                text = "+0.5s",
                shape = actionShape,
                tokens = tokens,
                testTag = "ab_loop_plus",
                onClick = {
                    onInteraction()
                    state.nudgeActiveEndpoint(AbLoopState.NUDGE_STEP_MS, durationMs)
                },
            )
            AbLoopActionCell(
                modifier = Modifier.width(58.dp),
                text = limitText,
                shape = actionShape,
                tokens = tokens,
                testTag = "ab_loop_cycle_count",
                onClick = {
                    onInteraction()
                    state.cycleLoopLimit()
                },
            )
        }
    }
}

@Composable
private fun AbLoopPortraitCollapsedBar(
    state: AbLoopState,
    tokens: PlayerPanelTokens,
    onInteraction: () -> Unit,
) {
    val summaryText = "A ${state.startMs.milliseconds.formatted()} — B ${state.endMs.milliseconds.formatted()} · ${state.segmentDurationMs.formatAbLoopDurationShort()}"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .playerFrostedPanelSurface(tokens = tokens, shape = CircleShape)
            .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
            .testTag("ab_loop_collapsed_bar"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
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
                    state.updatePortraitCollapsed(false)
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
    isPrimary: Boolean = false,
    heightDp: Int = 30,
) {
    val bgColor = if (isPrimary) tokens.accentColor else tokens.itemColor
    val contentColor = if (isPrimary) tokens.onAccentColor else tokens.contentColor
    Box(
        modifier = Modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .height(heightDp.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (isPrimary) Modifier else Modifier.border(1.dp, tokens.itemBorderColor, CircleShape),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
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
    isPrimary: Boolean = false,
) {
    val bgColor = if (isPrimary) tokens.accentColor else tokens.itemColor
    val contentColor = if (isPrimary) tokens.onAccentColor else tokens.contentColor
    Box(
        modifier = modifier
            .testTag(testTag)
            .semantics { contentDescription = testTag }
            .height(36.dp)
            .clip(shape)
            .background(bgColor)
            .then(
                if (isPrimary) Modifier else Modifier.border(1.dp, tokens.itemBorderColor, shape),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AbLoopIconCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    tokens: PlayerPanelTokens,
    testTag: String,
    onClick: () -> Unit,
    sizeDp: Int = 30,
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription }
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(tokens.itemColor)
            .border(1.dp, tokens.itemBorderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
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
        is AbLoopFeedback.Completed -> stringResource(R.string.ab_loop_completed, feedback.totalIterations)
        is AbLoopFeedback.EndpointUpdated -> when (feedback.endpoint) {
            AbLoopEndpoint.START -> stringResource(R.string.ab_loop_updated_start, feedback.positionMs.formatAbLoopTimestamp())
            AbLoopEndpoint.END -> stringResource(R.string.ab_loop_updated_end, feedback.positionMs.formatAbLoopTimestamp())
        }
    }
    Row(
        modifier = modifier
            .testTag("ab_loop_feedback")
            .playerFrostedPanelSurface(tokens = tokens, shape = CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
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
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun abLoopLimitText(loopLimit: Int): String = if (loopLimit > 0) {
    stringResource(R.string.ab_loop_limit_times, loopLimit)
} else {
    stringResource(R.string.ab_loop_limit_infinite)
}
