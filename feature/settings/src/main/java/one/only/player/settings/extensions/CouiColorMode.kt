package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.CouiColorMode
import one.only.player.core.ui.R

@Composable
fun CouiColorMode.name(): String {
    val stringRes = when (this) {
        CouiColorMode.NATIVE -> R.string.coui_color_mode_native
        CouiColorMode.MONET -> R.string.coui_color_mode_monet
    }

    return stringResource(id = stringRes)
}
