package one.only.player.core.ui.designsystem.palette

import com.materialkolor.PaletteStyle
import one.only.player.core.model.AppPaletteStyle

// 应用级调色板样式到 material-kolor 的映射
internal fun AppPaletteStyle.toPaletteStyle(): PaletteStyle = when (this) {
    AppPaletteStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
    AppPaletteStyle.NEUTRAL -> PaletteStyle.Neutral
    AppPaletteStyle.VIBRANT -> PaletteStyle.Vibrant
    AppPaletteStyle.EXPRESSIVE -> PaletteStyle.Expressive
    AppPaletteStyle.MONOCHROME -> PaletteStyle.Monochrome
    AppPaletteStyle.FIDELITY -> PaletteStyle.Fidelity
    AppPaletteStyle.RAINBOW -> PaletteStyle.Rainbow
    AppPaletteStyle.FRUIT_SALAD -> PaletteStyle.FruitSalad
    AppPaletteStyle.CONTENT -> PaletteStyle.Content
}
