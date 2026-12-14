package one.only.player.core.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.material3.CouiMaterial3Style
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.CouiTypography
import com.itos.coui.theme.LocalCouiDarkTheme
import one.only.player.core.model.CouiColorMode
import one.only.player.core.model.CouiMaterialStyle
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.designsystem.LocalCouiMaterialStyle
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.palette.ResolvedPalette
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

// COUI 外观分支，颜色来自共享色板
@Composable
internal fun CouiAppTheme(
    appearance: ResolvedAppearance,
    palette: ResolvedPalette,
    content: @Composable () -> Unit,
) {
    when (appearance.couiColorMode) {
        CouiColorMode.NATIVE -> CouiNativeTheme(appearance, palette, content)
        CouiColorMode.MONET -> CouiMonetTheme(appearance, content)
    }
}

// NATIVE：COUI 中性面 + 共享强调色
@Composable
private fun CouiNativeTheme(
    appearance: ResolvedAppearance,
    palette: ResolvedPalette,
    content: @Composable () -> Unit,
) {
    CouiTheme(
        darkTheme = appearance.isDark,
        colorScheme = palette.couiNativeScheme,
        typography = CouiTypography(),
        materialTint = Color.Transparent,
    ) {
        CouiAppearanceContext(appearance, content)
    }
}

// MONET：COUI 跟随 Material3 色板（由外层 MaterialTheme 提供）
@Composable
private fun CouiMonetTheme(
    appearance: ResolvedAppearance,
    content: @Composable () -> Unit,
) {
    val material3Style = remember { CouiMaterial3Style(useHctColors = true) }
    val couiDefaults = material3Style.themeDefaults(appearance.isDark)
    // 浅色 MONET 下原生 card 与背景同色，卡片边缘会消失，改用深一阶容器色拉开层次
    val monetScheme = if (appearance.isDark) {
        couiDefaults.colorScheme
    } else {
        couiDefaults.colorScheme.copy(card = MaterialTheme.colorScheme.surfaceContainer)
    }
    CouiTheme(
        darkTheme = appearance.isDark,
        colorScheme = monetScheme,
        typography = couiDefaults.typography,
        materialTint = if (appearance.couiMaterialStyle == CouiMaterialStyle.SOLID) {
            Color.Transparent
        } else {
            couiDefaults.materialTint
        },
    ) {
        CouiAppearanceContext(appearance, content)
    }
}

@Composable
private fun CouiAppearanceContext(
    appearance: ResolvedAppearance,
    content: @Composable () -> Unit,
) {
    // 轮廓光需要运行时着色器，低版本设备退回普通材质
    val canRenderGlass = appearance.couiMaterialStyle == CouiMaterialStyle.GLASS && isRuntimeShaderSupported()
    CompositionLocalProvider(
        LocalCouiDarkTheme provides appearance.isDark,
        LocalDesignSystem provides DesignSystem.COUI,
        LocalCouiMaterialStyle provides appearance.couiMaterialStyle,
        LocalCouiContourGlowEnabled provides canRenderGlass,
    ) {
        CouiMaterialPageRoot(
            usesBackdrop = appearance.couiMaterialStyle != CouiMaterialStyle.SOLID,
            content = content,
        )
    }
}

// BLUR/GLASS 需要窗口背景源，SOLID 保持无采样
@Composable
private fun CouiMaterialPageRoot(
    usesBackdrop: Boolean,
    content: @Composable () -> Unit,
) {
    if (!usesBackdrop) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
        return
    }
    ProvideCouiMenuBackdrop { backdropModifier ->
        Box(modifier = Modifier.fillMaxSize().then(backdropModifier)) { content() }
    }
}
