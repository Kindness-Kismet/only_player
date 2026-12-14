package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.Material3TopBarStyle
import one.only.player.core.ui.R

@Composable
fun Material3TopBarStyle.name(): String {
    val stringRes = when (this) {
        Material3TopBarStyle.SMALL -> R.string.material3_top_bar_style_small
        Material3TopBarStyle.MEDIUM -> R.string.material3_top_bar_style_medium
        Material3TopBarStyle.LARGE -> R.string.material3_top_bar_style_large
        Material3TopBarStyle.CENTER_ALIGNED -> R.string.material3_top_bar_style_center_aligned
    }

    return stringResource(id = stringRes)
}
