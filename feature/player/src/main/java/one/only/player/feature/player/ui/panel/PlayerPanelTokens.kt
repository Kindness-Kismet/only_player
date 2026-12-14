package one.only.player.feature.player.ui.panel

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 播放器面板统一使用半透明深浅底：亮色主题浅底，暗色主题深底。
@Stable
data class PlayerPanelTokens(
    val containerColor: Color,
    val containerCornerRadius: Dp,
    val containerBorderColor: Color,
    val contentColor: Color,
    val secondaryContentColor: Color,
    val accentColor: Color,
    val onAccentColor: Color,
    val itemCornerRadius: Dp,
    val itemSpacing: Dp,
    val itemVerticalPadding: Dp,
    val itemColor: Color,
    val itemSelectedColor: Color,
    val itemContentColor: Color,
    val itemSelectedContentColor: Color,
    val tileCornerRadius: Dp,
)

// 独立卡片列表：每个条目使用统一的完整圆角。
val PlayerPanelTokens.optionShape: RoundedCornerShape
    get() = RoundedCornerShape(itemCornerRadius)

@Composable
fun rememberPlayerPanelTokens(): PlayerPanelTokens {
    val colorScheme = rememberAppColors()
    val designSystem = LocalDesignSystem.current
    val isDarkTheme = colorScheme.background.luminance() < 0.5f
    val primary = colorScheme.primary
    val onPrimary = colorScheme.onPrimary
    // 面板圆角按设计系统区分：M3 与 MIUIX(上游原版) 大圆角、COUI 条目胶囊
    val containerCornerRadius = when (designSystem) {
        DesignSystem.MATERIAL3 -> 28.dp
        DesignSystem.MIUIX -> 28.dp
        DesignSystem.COUI -> 24.dp
    }
    val itemCornerRadius = when (designSystem) {
        DesignSystem.MATERIAL3 -> 20.dp
        DesignSystem.MIUIX -> 20.dp
        DesignSystem.COUI -> 999.dp
    }
    val tileCornerRadius = when (designSystem) {
        DesignSystem.MATERIAL3 -> 18.dp
        DesignSystem.MIUIX -> 18.dp
        DesignSystem.COUI -> 20.dp
    }
    return remember(isDarkTheme, primary, onPrimary, designSystem) {
        if (isDarkTheme) {
            PlayerPanelTokens(
                containerColor = Color(0xE61E1E22),
                containerCornerRadius = containerCornerRadius,
                containerBorderColor = Color.White.copy(alpha = 0.1f),
                contentColor = Color(0xFFF2F2F7),
                secondaryContentColor = Color(0x99F2F2F7),
                accentColor = primary,
                onAccentColor = onPrimary,
                itemCornerRadius = itemCornerRadius,
                itemSpacing = 8.dp,
                itemVerticalPadding = 14.dp,
                itemColor = Color.White.copy(alpha = 0.1f),
                itemSelectedColor = primary,
                itemContentColor = Color(0xFFF2F2F7),
                itemSelectedContentColor = onPrimary,
                tileCornerRadius = tileCornerRadius,
            )
        } else {
            PlayerPanelTokens(
                containerColor = Color(0xE6F2F2F7),
                containerCornerRadius = containerCornerRadius,
                containerBorderColor = Color.White.copy(alpha = 0.5f),
                contentColor = Color(0xFF1C1C1E),
                secondaryContentColor = Color(0x991C1C1E),
                accentColor = primary,
                onAccentColor = onPrimary,
                itemCornerRadius = itemCornerRadius,
                itemSpacing = 8.dp,
                itemVerticalPadding = 14.dp,
                itemColor = Color.White.copy(alpha = 0.72f),
                itemSelectedColor = primary,
                itemContentColor = Color(0xFF1C1C1E),
                itemSelectedContentColor = onPrimary,
                tileCornerRadius = tileCornerRadius,
            )
        }
    }
}

// Panel-local Miuix colors for Preference rows, buttons and switches inside the panel.
@Composable
fun PlayerPanelTokens.rememberPanelMiuixColors(): MiuixColors {
    val baseColors = MiuixTheme.colorScheme
    return remember(this, baseColors) {
        baseColors.copy(
            primary = accentColor,
            onPrimary = onAccentColor,
            primaryVariant = accentColor,
            onPrimaryVariant = onAccentColor,
            primaryContainer = itemSelectedColor,
            onPrimaryContainer = itemSelectedContentColor,
            disabledPrimary = accentColor.copy(alpha = 0.4f),
            disabledOnPrimary = onAccentColor.copy(alpha = 0.6f),
            disabledPrimaryButton = accentColor.copy(alpha = 0.4f),
            disabledOnPrimaryButton = onAccentColor.copy(alpha = 0.6f),
            disabledPrimarySlider = accentColor.copy(alpha = 0.5f),
            secondaryVariant = itemColor,
            onSecondaryVariant = itemContentColor,
            disabledSecondaryVariant = itemColor.copy(alpha = itemColor.alpha * 0.5f),
            disabledOnSecondaryVariant = itemContentColor.copy(alpha = 0.35f),
            background = containerColor,
            onBackground = contentColor,
            onBackgroundVariant = secondaryContentColor,
            surface = containerColor,
            onSurface = contentColor,
            surfaceVariant = itemColor,
            onSurfaceSecondary = secondaryContentColor,
            onSurfaceVariantSummary = secondaryContentColor,
            onSurfaceVariantActions = secondaryContentColor,
            disabledOnSurface = contentColor.copy(alpha = 0.35f),
            surfaceContainer = itemColor,
            onSurfaceContainer = itemContentColor,
            onSurfaceContainerVariant = secondaryContentColor,
            surfaceContainerHigh = itemColor,
            onSurfaceContainerHigh = itemContentColor,
            surfaceContainerHighest = itemColor,
            onSurfaceContainerHighest = itemContentColor,
            outline = contentColor.copy(alpha = 0.2f),
            dividerLine = contentColor.copy(alpha = 0.12f),
            sliderBackground = contentColor.copy(alpha = 0.14f),
        )
    }
}

// Panel-local Material color scheme for Material components inside the panel.
@Composable
fun PlayerPanelTokens.rememberPanelMaterialColorScheme(): ColorScheme {
    val baseScheme = MaterialTheme.colorScheme
    return remember(this, baseScheme) {
        baseScheme.copy(
            primary = accentColor,
            onPrimary = onAccentColor,
            primaryContainer = itemSelectedColor,
            onPrimaryContainer = itemSelectedContentColor,
            secondaryContainer = itemColor,
            onSecondaryContainer = itemContentColor,
            surface = containerColor,
            onSurface = contentColor,
            surfaceVariant = itemSelectedColor,
            onSurfaceVariant = secondaryContentColor,
            surfaceContainer = itemColor,
            surfaceContainerHigh = itemColor,
            surfaceContainerHighest = itemColor,
            outline = contentColor.copy(alpha = 0.3f),
        )
    }
}
