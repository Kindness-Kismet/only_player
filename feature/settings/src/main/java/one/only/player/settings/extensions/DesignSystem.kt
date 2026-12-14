package one.only.player.settings.extensions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.R

@Composable
fun DesignSystem.name(): String {
    val stringRes = when (this) {
        DesignSystem.MATERIAL3 -> R.string.design_system_material3
        DesignSystem.MIUIX -> R.string.design_system_miuix
        DesignSystem.COUI -> R.string.design_system_coui
    }

    return stringResource(id = stringRes)
}
