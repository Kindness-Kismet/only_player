package one.only.player.core.ui.designsystem.palette

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.itos.coui.theme.CouiColorScheme
import com.materialkolor.material3.dynamicColorScheme
import one.only.player.core.ui.theme.BaselineDarkColorScheme
import one.only.player.core.ui.theme.BaselineLightColorScheme
import one.only.player.core.ui.theme.ResolvedAppearance
import top.yukonga.miuix.kmp.theme.Colors

// 三种设计系统共享的取色结果，派生色板按需懒算，未用到的设计系统不付生成成本
@Immutable
class ResolvedPalette(
    val materialScheme: ColorScheme,
    miuixColorsProvider: () -> Colors,
    couiNativeSchemeProvider: () -> CouiColorScheme,
) {
    val miuixColors: Colors by lazy(miuixColorsProvider)
    val couiNativeScheme: CouiColorScheme by lazy(couiNativeSchemeProvider)
}

@Composable
fun rememberResolvedPalette(appearance: ResolvedAppearance): ResolvedPalette {
    val seedColor = rememberSeedColor(appearance)
    val materialScheme = remember(seedColor, appearance.isDark, appearance.paletteStyle) {
        // 色板生成失败时回退静态基线方案，保证主题恒定可用
        runCatching {
            dynamicColorScheme(
                seedColor = seedColor,
                isDark = appearance.isDark,
                style = appearance.paletteStyle.toPaletteStyle(),
            )
        }.getOrElse { if (appearance.isDark) BaselineDarkColorScheme else BaselineLightColorScheme }
    }
    val isDark = appearance.isDark
    return remember(materialScheme, isDark) {
        ResolvedPalette(
            materialScheme = materialScheme,
            miuixColorsProvider = { materialScheme.toMiuixColors(isDark) },
            couiNativeSchemeProvider = { materialScheme.toCouiNativeScheme(isDark) },
        )
    }
}
