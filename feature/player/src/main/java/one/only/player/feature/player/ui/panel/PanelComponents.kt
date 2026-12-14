package one.only.player.feature.player.ui.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.components.AppSwitch
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppSlider
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.designsystem.components.AppTextRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.toImageVector

@Composable
fun PanelOptionList(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(tokens.itemSpacing),
        content = content,
    )
}

@Composable
fun PanelOptionRow(
    isSelected: Boolean,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    isEnabled: Boolean = true,
    description: String? = null,
    maxTextLines: Int = if (description == null) 2 else 1,
    trailingContent: (@Composable (Color) -> Unit)? = null,
) {
    val tokens = rememberPlayerPanelTokens()
    val designSystem = LocalDesignSystem.current
    val shape = tokens.optionShape
    // 选中呈现按设计系统：M3 与 MIUIX(上游原版) 填充强调色，COUI 高亮底（accent 12%）与主色字
    val containerColor = when {
        !isSelected -> tokens.itemColor
        designSystem == DesignSystem.COUI -> tokens.accentColor.copy(alpha = 0.12f)
        else -> tokens.itemSelectedColor
    }
    val contentColor = when {
        !isSelected -> tokens.itemContentColor
        designSystem == DesignSystem.COUI -> tokens.accentColor
        else -> tokens.itemSelectedContentColor
    }
    val checkTint = if (isSelected && designSystem != DesignSystem.COUI) {
        tokens.onAccentColor
    } else {
        tokens.accentColor
    }
    Row(
        modifier = modifier
            .then(
                if (testTag != null) {
                    Modifier
                        .testTag(testTag)
                        .semantics { contentDescription = testTag }
                } else {
                    Modifier
                },
            )
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .selectable(
                selected = isSelected,
                enabled = isEnabled,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = tokens.itemVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = text,
                    color = contentColor,
                    role = AppTextRole.BODY1,
                    maxLines = maxTextLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (description != null) {
                    AppText(
                        text = description,
                        color = contentColor.copy(alpha = 0.7f),
                        role = AppTextRole.BODY2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isSelected) {
                // MIUIX 复刻上游勾选符号, 其余模式用通用对勾
                val checkVector = if (designSystem == DesignSystem.MIUIX) {
                    remember { MiuixIcons.Symbol.Ok.toImageVector() }
                } else {
                    AppIcons.Check
                }
                AppIcon(
                    imageVector = checkVector,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (trailingContent != null) {
            Row(modifier = Modifier.padding(end = 4.dp)) {
                trailingContent(contentColor)
            }
        }
    }
}

@Composable
fun PanelActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isProminent: Boolean = false,
    isEnabled: Boolean = true,
) {
    AppTextButton(
        text = text,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        isEnabled = isEnabled,
        isPrimary = isProminent,
    )
}

@Composable
fun PanelSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val tokens = rememberPlayerPanelTokens()
    AppSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        foregroundColor = tokens.accentColor,
        backgroundColor = tokens.contentColor.copy(alpha = 0.14f),
    )
}

@Composable
fun PanelSwitchRow(
    text: String,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val tokens = rememberPlayerPanelTokens()
    val shape = tokens.optionShape
    Row(
        modifier = modifier
            .then(
                if (testTag != null) {
                    Modifier
                        .testTag(testTag)
                        .semantics { contentDescription = testTag }
                } else {
                    Modifier
                },
            )
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.itemColor)
            .toggleable(
                value = isChecked,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = tokens.itemVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppText(
            text = text,
            color = tokens.itemContentColor,
            role = AppTextRole.BODY1,
            modifier = Modifier.weight(1f),
        )
        AppSwitch(
            isChecked = isChecked,
            onCheckedChange = null,
        )
    }
}

@Composable
fun PanelChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val tokens = rememberPlayerPanelTokens()
    val designSystem = LocalDesignSystem.current
    // 选中筹码呈现与选项行一致：M3 与 MIUIX(上游原版) 填充强调色，COUI 高亮底与主色字
    val containerColor = when {
        !isSelected -> tokens.itemColor
        designSystem == DesignSystem.COUI -> tokens.accentColor.copy(alpha = 0.12f)
        else -> tokens.accentColor
    }
    val contentColor = when {
        !isSelected -> tokens.itemContentColor
        designSystem == DesignSystem.COUI -> tokens.accentColor
        else -> tokens.onAccentColor
    }
    Row(
        modifier = modifier
            .then(
                if (testTag != null) {
                    Modifier
                        .testTag(testTag)
                        .semantics { contentDescription = testTag }
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .background(containerColor)
            .selectable(
                selected = isSelected,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = text,
            color = contentColor,
            role = AppTextRole.BODY2,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}
