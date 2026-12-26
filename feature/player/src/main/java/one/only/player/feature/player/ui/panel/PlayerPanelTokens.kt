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

// 播放器面板复用底栏同款 surfaceBlur 模糊与 surface 80% 混色算法，配四边等宽 1dp 边框。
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
    val hasFrostedBackdrop = LocalPlayerBackdrop.current != null
    val surface = colorScheme.surface
    val primary = colorScheme.primary
    val onPrimary = colorScheme.onPrimary
    return remember(isDarkTheme, hasFrostedBackdrop, surface, primary, onPrimary) {
        if (isDarkTheme) {
            // HDR 与杜比视界走 SurfaceView 无法实时模糊，退回不透明高对比底面以阻隔高亮视频透光。
            val opaqueFallbackSurface = lerp(surface, Color.White, 0.04f).copy(alpha = 1f)
            PlayerPanelTokens(
                isDarkTheme = true,
                containerColor = if (hasFrostedBackdrop) surface.copy(alpha = 0.8f) else opaqueFallbackSurface,
                containerFallbackColor = opaqueFallbackSurface,
                containerCornerRadius = 28.dp,
                containerBorderColor = Color.White.copy(alpha = if (hasFrostedBackdrop) 0.16f else 0.24f),
                contentColor = if (hasFrostedBackdrop) Color(0xFFF4F6FF) else Color.White,
                secondaryContentColor = if (hasFrostedBackdrop) Color(0xA6F4F6FF) else Color.White.copy(alpha = 0.78f),
                accentColor = primary,
                onAccentColor = onPrimary,
                itemCornerRadius = 20.dp,
                itemSpacing = 8.dp,
                itemVerticalPadding = 14.dp,
                itemColor = Color.White.copy(alpha = if (hasFrostedBackdrop) 0.10f else 0.14f),
                itemBorderColor = Color.White.copy(alpha = if (hasFrostedBackdrop) 0.08f else 0.12f),
                itemSelectedColor = primary,
                itemContentColor = if (hasFrostedBackdrop) Color(0xFFF4F6FF) else Color.White,
                itemSelectedContentColor = onPrimary,
                tileCornerRadius = 18.dp,
            )
        } else {
            val opaqueFallbackSurface = surface.copy(alpha = 1f)
            PlayerPanelTokens(
                isDarkTheme = false,
                containerColor = if (hasFrostedBackdrop) surface.copy(alpha = 0.8f) else opaqueFallbackSurface,
                containerFallbackColor = opaqueFallbackSurface,
                containerCornerRadius = 28.dp,
                containerBorderColor = if (hasFrostedBackdrop) {
                    Color.White.copy(alpha = 0.72f)
                } else {
                    Color(0xFF14171F).copy(alpha = 0.14f)
                },
                contentColor = if (hasFrostedBackdrop) Color(0xFF14171F) else Color(0xFF111318),
                secondaryContentColor = if (hasFrostedBackdrop) Color(0x9E14171F) else Color(0xC214171F),
                accentColor = primary,
                onAccentColor = onPrimary,
                itemCornerRadius = 20.dp,
                itemSpacing = 8.dp,
                itemVerticalPadding = 14.dp,
                itemColor = if (hasFrostedBackdrop) Color.White.copy(alpha = 0.62f) else Color.White,
                itemBorderColor = if (hasFrostedBackdrop) {
                    Color.White.copy(alpha = 0.65f)
                } else {
                    Color(0xFF14171F).copy(alpha = 0.08f)
                },
                itemSelectedColor = primary,
                itemContentColor = if (hasFrostedBackdrop) Color(0xFF14171F) else Color(0xFF111318),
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
