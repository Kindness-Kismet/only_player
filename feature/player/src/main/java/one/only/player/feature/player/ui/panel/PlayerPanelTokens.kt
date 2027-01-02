package one.only.player.feature.player.ui.panel

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 播放器菜单面板采用质感 1 原生层级：100% 不透明 Miuix 色阶 + 0.8 dp 柔和细描边，区分面板与卡片边界。
@Stable
data class PlayerPanelTokens(
    val isDarkTheme: Boolean,
    val containerColor: Color,
    val containerFallbackColor: Color,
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
    val itemBorderColor: Color,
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
    val colorScheme = MiuixTheme.colorScheme
    val isDarkTheme = colorScheme.background.luminance() < 0.5f
    val background = colorScheme.background
    val surface = colorScheme.surface
    val surfaceContainer = colorScheme.surfaceContainer
    val onSurface = colorScheme.onSurface
    val onSurfaceSecondary = colorScheme.onSurfaceSecondary
    val outline = colorScheme.outline
    val primary = colorScheme.primary
    val onPrimary = colorScheme.onPrimary
    return remember(
        isDarkTheme,
        background,
        surface,
        surfaceContainer,
        onSurface,
        onSurfaceSecondary,
        outline,
        primary,
        onPrimary,
    ) {
        if (isDarkTheme) {
            val panelSurface = lerp(background, surfaceContainer, 0.35f).copy(alpha = 1f)
            val cardSurface = lerp(panelSurface, Color.White, 0.11f).copy(alpha = 1f)
            PlayerPanelTokens(
                isDarkTheme = true,
                containerColor = panelSurface,
                containerFallbackColor = panelSurface,
                containerCornerRadius = 26.dp,
                containerBorderColor = Color.White.copy(alpha = 0.12f),
                contentColor = onSurface,
                secondaryContentColor = onSurfaceSecondary,
                accentColor = primary,
                onAccentColor = onPrimary,
                itemCornerRadius = 18.dp,
                itemSpacing = 8.dp,
                itemVerticalPadding = 14.dp,
                itemColor = cardSurface,
                itemBorderColor = Color.White.copy(alpha = 0.08f),
                itemSelectedColor = primary,
                itemContentColor = onSurface,
                itemSelectedContentColor = onPrimary,
                tileCornerRadius = 18.dp,
            )
        } else {
            val panelSurface = lerp(background, onSurface, 0.055f).copy(alpha = 1f)
            val cardSurface = if (surface.luminance() > panelSurface.luminance() + 0.02f) {
                surface.copy(alpha = 1f)
            } else {
                Color.White
            }
            PlayerPanelTokens(
                isDarkTheme = false,
                containerColor = panelSurface,
                containerFallbackColor = panelSurface,
                containerCornerRadius = 26.dp,
                containerBorderColor = onSurface.copy(alpha = 0.11f),
                contentColor = onSurface,
                secondaryContentColor = onSurfaceSecondary,
                accentColor = primary,
                onAccentColor = onPrimary,
                itemCornerRadius = 18.dp,
                itemSpacing = 8.dp,
                itemVerticalPadding = 14.dp,
                itemColor = cardSurface,
                itemBorderColor = onSurface.copy(alpha = 0.08f),
                itemSelectedColor = primary,
                itemContentColor = onSurface,
                itemSelectedContentColor = onPrimary,
                tileCornerRadius = 18.dp,
            )
        }
    }
}

// 面板内 miuix 组件（Preference 系列、按钮、开关等）跟随面板风格换色。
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

// 面板内沿用 Material 组件的内容跟随面板风格换色，逐个组件的手工适配可以省去。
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
