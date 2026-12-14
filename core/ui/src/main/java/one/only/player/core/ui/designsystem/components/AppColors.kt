package one.only.player.core.ui.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.itos.coui.theme.CouiTheme
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 跨设计系统的语义颜色，页面不再直接读 Miuix 或 COUI 色板
@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val onSurfaceVariantActions: Color,
    val onSurfaceContainerVariant: Color,
    val surfaceVariant: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val outline: Color,
    val dividerLine: Color,
    val windowDimming: Color,
    val error: Color,
    val onError: Color,
)

// 语义颜色契约
interface AppColorComponents {
    @Composable
    fun colors(): AppColors
}

internal object MiuixColorComponents : AppColorComponents {
    @Composable
    override fun colors(): AppColors = with(MiuixTheme.colorScheme) {
        AppColors(
            background = background,
            surface = surface,
            onBackground = onBackground,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariantSummary,
            onSurfaceVariantActions = onSurfaceVariantActions,
            onSurfaceContainerVariant = onSurfaceContainerVariant,
            surfaceVariant = surfaceVariant,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            outline = outline,
            dividerLine = dividerLine,
            windowDimming = windowDimming,
            error = error,
            onError = onError,
        )
    }
}

internal object Material3ColorComponents : AppColorComponents {
    @Composable
    override fun colors(): AppColors = with(MaterialTheme.colorScheme) {
        AppColors(
            background = background,
            surface = surface,
            onBackground = onBackground,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariant,
            onSurfaceVariantActions = onSurfaceVariant,
            onSurfaceContainerVariant = onSurfaceVariant,
            surfaceVariant = surfaceVariant,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            outline = outline,
            dividerLine = outlineVariant,
            windowDimming = scrim.copy(alpha = 0.32f),
            error = error,
            onError = onError,
        )
    }
}

internal object CouiColorComponents : AppColorComponents {
    @Composable
    override fun colors(): AppColors = with(CouiTheme.colorScheme) {
        AppColors(
            background = background,
            surface = surface,
            onBackground = onSurface,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariant,
            onSurfaceVariantActions = onSurfaceVariant,
            onSurfaceContainerVariant = onSurfaceVariant,
            surfaceVariant = container,
            surfaceContainer = container,
            // MONET 浅色下 container 与背景同色，空状态与缩略图占位会消失，改用已分离的 card 色
            surfaceContainerHigh = card,
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = container,
            onPrimaryContainer = onSurface,
            secondaryContainer = container,
            onSecondaryContainer = onSurfaceVariant,
            outline = outlineVariant,
            dividerLine = outlineVariant,
            windowDimming = Color.Black.copy(alpha = 0.32f),
            error = MaterialTheme.colorScheme.error,
            onError = MaterialTheme.colorScheme.onError,
        )
    }
}

@Composable
fun rememberAppColors(): AppColors = LocalAppComponents.current.colors.colors()
