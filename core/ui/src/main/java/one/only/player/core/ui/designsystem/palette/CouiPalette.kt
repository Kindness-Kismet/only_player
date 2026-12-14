package one.only.player.core.ui.designsystem.palette

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.itos.coui.theme.CouiColorScheme
import com.itos.coui.theme.CouiPresets

// COUI 原生中性面 + 共享强调色
internal fun ColorScheme.toCouiNativeScheme(isDark: Boolean): CouiColorScheme {
    val base = if (isDark) CouiPresets.Dark else CouiPresets.Light
    val onAccent = if (primary.luminance() > 0.6f) Color.Black else Color.White
    return base.copy(
        accent = primary,
        onAccent = onAccent,
        accentOnSurface = primary,
        checkboxAccent = primary,
        menuCheckboxAccent = primary,
    )
}
