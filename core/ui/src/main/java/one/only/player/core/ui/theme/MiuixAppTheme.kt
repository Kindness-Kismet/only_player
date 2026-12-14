package one.only.player.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.MiuixColorMode
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.LocalMaterial3NavigationBarStyle
import one.only.player.core.ui.designsystem.LocalMaterial3TopBarStyle
import one.only.player.core.ui.designsystem.componentsOf
import one.only.player.core.ui.designsystem.palette.ResolvedPalette
import one.only.player.core.ui.designsystem.palette.rememberResolvedPalette
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

// 应用主题入口，按设计系统分发
@Composable
fun OnlyPlayerTheme(
    appearance: ResolvedAppearance = ResolvedAppearance(
        isDark = isSystemInDarkTheme(),
    ),
    content: @Composable () -> Unit,
) {
    // 共享色板只生成一次，三种设计系统共用同一份结果
    val palette = rememberResolvedPalette(appearance)
    // 组件集合是设计系统的唯一映射，页面只通过门面取用
    CompositionLocalProvider(
        LocalAppComponents provides componentsOf(appearance.designSystem),
        LocalDesignSystem provides appearance.designSystem,
        LocalMaterial3TopBarStyle provides appearance.material3TopBarStyle,
        LocalMaterial3NavigationBarStyle provides appearance.material3NavigationBarStyle,
    ) {
        // 三套主题各自独立：MATERIAL3 只提供 MaterialTheme，COUI 的宿主 MaterialTheme 由其自身契约要求
        when (appearance.designSystem) {
            DesignSystem.MATERIAL3 -> MaterialTheme(
                colorScheme = palette.materialScheme,
                typography = Typography,
                content = content,
            )

            DesignSystem.MIUIX -> MiuixAppShellTheme(
                appearance = appearance,
                palette = palette,
                content = content,
            )

            DesignSystem.COUI -> MaterialTheme(
                colorScheme = palette.materialScheme,
                typography = Typography,
            ) {
                CouiAppTheme(appearance = appearance, palette = palette, content = content)
            }
        }
    }
}

// MIUIX 主题，MONET 用共享色板，NATIVE 用原生色板
@Composable
private fun MiuixAppShellTheme(
    appearance: ResolvedAppearance,
    palette: ResolvedPalette,
    content: @Composable () -> Unit,
) {
    val miuixController = remember(appearance.isDark, appearance.miuixColorMode, palette.miuixColors) {
        // MONET 用共享色板驱动，NATIVE 用 Miuix 原生色板
        val lightColors = when (appearance.miuixColorMode) {
            MiuixColorMode.NATIVE -> miuixLightColorScheme()
            MiuixColorMode.MONET -> if (appearance.isDark) miuixLightColorScheme() else palette.miuixColors
        }
        val darkColors = when (appearance.miuixColorMode) {
            MiuixColorMode.NATIVE -> miuixDarkColorScheme()
            MiuixColorMode.MONET -> if (appearance.isDark) palette.miuixColors else miuixDarkColorScheme()
        }
        ThemeController(
            // 传入自定义色板时必须使用 Light/Dark 模式，Monet 模式会忽略它们
            colorSchemeMode = if (appearance.isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light,
            lightColors = lightColors,
            darkColors = darkColors,
            isDark = appearance.isDark,
        )
    }

    MiuixTheme(controller = miuixController) {
        MaterialTheme(
            colorScheme = palette.materialScheme,
            typography = Typography,
            content = content,
        )
    }
}
