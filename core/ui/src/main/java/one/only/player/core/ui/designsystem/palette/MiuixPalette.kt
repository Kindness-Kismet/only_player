package one.only.player.core.ui.designsystem.palette

import androidx.compose.material3.ColorScheme
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

// 把共享的 Material3 色板映射为 Miuix 色板，未覆盖的角色沿用 Miuix 基础值
internal fun ColorScheme.toMiuixColors(isDark: Boolean): Colors {
    val base = if (isDark) miuixDarkColorScheme() else miuixLightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryVariant = primaryContainer,
        onPrimaryVariant = onPrimaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        disabledPrimary = primary.copy(alpha = 0.4f),
        disabledOnPrimary = onPrimary.copy(alpha = 0.6f),
        disabledPrimaryButton = primary.copy(alpha = 0.4f),
        disabledOnPrimaryButton = onPrimary.copy(alpha = 0.6f),
        disabledPrimarySlider = primary.copy(alpha = 0.5f),
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryVariant = secondaryContainer,
        onSecondaryVariant = onSecondaryContainer,
        disabledSecondary = secondary.copy(alpha = 0.4f),
        disabledOnSecondary = onSecondary.copy(alpha = 0.6f),
        disabledSecondaryVariant = secondaryContainer.copy(alpha = 0.4f),
        disabledOnSecondaryVariant = onSecondaryContainer.copy(alpha = 0.6f),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        secondaryContainerVariant = secondaryContainer,
        onSecondaryContainerVariant = onSecondaryContainer,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        tertiaryContainerVariant = tertiaryContainer,
        background = background,
        onBackground = onBackground,
        onBackgroundVariant = onBackground.copy(alpha = 0.6f),
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceSecondary = onSurfaceVariant,
        onSurfaceVariantSummary = onSurfaceVariant,
        onSurfaceVariantActions = onSurfaceVariant,
        disabledOnSurface = onSurface.copy(alpha = 0.35f),
        surfaceContainer = surfaceContainer,
        onSurfaceContainer = onSurface,
        onSurfaceContainerVariant = onSurfaceVariant,
        surfaceContainerHigh = surfaceContainerHigh,
        onSurfaceContainerHigh = onSurface,
        surfaceContainerHighest = surfaceContainerHighest,
        onSurfaceContainerHighest = onSurface,
        outline = outline,
        dividerLine = outlineVariant,
        windowDimming = scrim.copy(alpha = 0.32f),
        sliderKeyPoint = primary,
        sliderKeyPointForeground = onPrimary,
        sliderBackground = surfaceVariant,
    )
}
