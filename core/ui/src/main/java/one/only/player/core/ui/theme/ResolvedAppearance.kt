package one.only.player.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import one.only.player.core.model.AppPaletteStyle
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.ColorSource
import one.only.player.core.model.CouiColorMode
import one.only.player.core.model.CouiMaterialStyle
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.Material3NavigationBarStyle
import one.only.player.core.model.Material3TopBarStyle
import one.only.player.core.model.MiuixColorMode

// 主题层的统一输入，深浅、取色来源与色板样式只解析一次
@Immutable
data class ResolvedAppearance(
    val isDark: Boolean,
    val colorSource: ColorSource = ColorSource.SYSTEM,
    val seedColor: Color = Color(ApplicationPreferences.DEFAULT_SEED_COLOR),
    val paletteStyle: AppPaletteStyle = AppPaletteStyle.TONAL_SPOT,
    val designSystem: DesignSystem = DesignSystem.MIUIX,
    val couiColorMode: CouiColorMode = CouiColorMode.NATIVE,
    val couiMaterialStyle: CouiMaterialStyle = CouiMaterialStyle.BLUR,
    val miuixColorMode: MiuixColorMode = MiuixColorMode.MONET,
    val material3TopBarStyle: Material3TopBarStyle = Material3TopBarStyle.SMALL,
    val material3NavigationBarStyle: Material3NavigationBarStyle = Material3NavigationBarStyle.STANDARD,
)
