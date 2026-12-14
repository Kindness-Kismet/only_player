package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.MiuixColorMode
import one.only.player.core.ui.R

@Composable
fun MiuixColorMode.name(): String {
    val stringRes = when (this) {
        MiuixColorMode.NATIVE -> R.string.miuix_color_mode_native
        MiuixColorMode.MONET -> R.string.miuix_color_mode_monet
    }

    return stringResource(id = stringRes)
}
