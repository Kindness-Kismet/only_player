package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.PopupMenuStyle
import one.only.player.core.ui.R

@Composable
fun PopupMenuStyle.name(): String = stringResource(
    when (this) {
        PopupMenuStyle.STANDARD -> R.string.popup_menu_style_default
        PopupMenuStyle.HYPER_OS_4 -> R.string.bar_style_hyperos4
    },
)
