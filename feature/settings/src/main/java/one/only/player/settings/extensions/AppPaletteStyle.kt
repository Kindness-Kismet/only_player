package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.AppPaletteStyle
import one.only.player.core.ui.R

@Composable
fun AppPaletteStyle.name(): String {
    val stringRes = when (this) {
        AppPaletteStyle.TONAL_SPOT -> R.string.palette_style_tonal_spot
        AppPaletteStyle.NEUTRAL -> R.string.palette_style_neutral
        AppPaletteStyle.VIBRANT -> R.string.palette_style_vibrant
        AppPaletteStyle.EXPRESSIVE -> R.string.palette_style_expressive
        AppPaletteStyle.MONOCHROME -> R.string.palette_style_monochrome
        AppPaletteStyle.FIDELITY -> R.string.palette_style_fidelity
        AppPaletteStyle.RAINBOW -> R.string.palette_style_rainbow
        AppPaletteStyle.FRUIT_SALAD -> R.string.palette_style_fruit_salad
        AppPaletteStyle.CONTENT -> R.string.palette_style_content
    }

    return stringResource(id = stringRes)
}
