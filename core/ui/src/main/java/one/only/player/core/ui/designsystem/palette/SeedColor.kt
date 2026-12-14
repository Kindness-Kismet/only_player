package one.only.player.core.ui.designsystem.palette

import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import one.only.player.core.model.ColorSource
import one.only.player.core.ui.theme.ResolvedAppearance
import one.only.player.core.ui.theme.primaryDark
import one.only.player.core.ui.theme.primaryLight

// 跟随系统壁纸或使用自定义种子色
@Composable
internal fun rememberSeedColor(appearance: ResolvedAppearance): Color {
    val context = LocalContext.current
    return remember(context, appearance.isDark, appearance.colorSource, appearance.seedColor) {
        when (appearance.colorSource) {
            ColorSource.SYSTEM -> {
                // 系统动态色不可用时回退基线种子色，避免取色边界抛错中断主题
                runCatching {
                    val scheme = if (appearance.isDark) {
                        dynamicDarkColorScheme(context)
                    } else {
                        dynamicLightColorScheme(context)
                    }
                    scheme.primary
                }.getOrElse { if (appearance.isDark) primaryDark else primaryLight }
            }

            ColorSource.CUSTOM -> appearance.seedColor
        }
    }
}
