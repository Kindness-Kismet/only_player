package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.AppIconStyle
import one.only.player.core.ui.R

@Composable
fun AppIconStyle.name(): String = stringResource(
    when (this) {
        AppIconStyle.SOLAR_LINE_DUOTONE -> R.string.app_icon_style_solar_line_duotone
        AppIconStyle.SOLAR_BOLD_DUOTONE -> R.string.app_icon_style_solar_bold_duotone
    },
)
