package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.CouiMaterialStyle
import one.only.player.core.ui.R

@Composable
fun CouiMaterialStyle.name(): String {
    val stringRes = when (this) {
        CouiMaterialStyle.SOLID -> R.string.coui_material_style_solid
        CouiMaterialStyle.BLUR -> R.string.coui_material_style_blur
        CouiMaterialStyle.GLASS -> R.string.coui_material_style_glass
    }

    return stringResource(id = stringRes)
}
