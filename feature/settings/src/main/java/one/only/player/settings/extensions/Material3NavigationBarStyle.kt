package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.Material3NavigationBarStyle
import one.only.player.core.ui.R

@Composable
fun Material3NavigationBarStyle.name(): String {
    val stringRes = when (this) {
        Material3NavigationBarStyle.STANDARD -> R.string.navigation_bar_style_standard
        Material3NavigationBarStyle.FLOATING -> R.string.navigation_bar_style_floating
    }

    return stringResource(id = stringRes)
}
