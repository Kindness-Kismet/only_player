package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.ColorSource
import one.only.player.core.ui.R

@Composable
fun ColorSource.name(): String {
    val stringRes = when (this) {
        ColorSource.SYSTEM -> R.string.color_source_system
        ColorSource.CUSTOM -> R.string.color_source_custom
    }

    return stringResource(id = stringRes)
}
