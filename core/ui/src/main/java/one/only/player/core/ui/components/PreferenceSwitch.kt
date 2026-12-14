package one.only.player.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import com.itos.coui.layout.Group
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.CouiSwitchItem
import one.only.player.core.ui.designsystem.components.Material3SwitchItem
import top.yukonga.miuix.kmp.preference.SwitchPreference

// 开关偏好契约
interface AppLegacySwitchComponents {
    @Composable
    fun PreferenceSwitch(
        title: String,
        modifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
    )
}

internal object MiuixLegacySwitchComponents : AppLegacySwitchComponents {
    @Composable
    override fun PreferenceSwitch(
        title: String,
        modifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
    ) {
        PreferenceContainer(modifier = modifier) {
            SwitchPreference(
                title = title,
                summary = description,
                startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                checked = isChecked,
                onCheckedChange = { onClick() },
                enabled = isEnabled,
            )
        }
    }
}

internal object CouiLegacySwitchComponents : AppLegacySwitchComponents {
    @Composable
    override fun PreferenceSwitch(
        title: String,
        modifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            CouiSwitchItem(
                title = title,
                checked = isChecked,
                onCheckedChange = { onClick() },
                modifier = itemModifier,
                summary = description,
                icon = icon,
                isEnabled = isEnabled,
            )
        }
        if (LocalPreferenceGrouped.current) content(modifier) else Group(modifier = modifier) { content(Modifier) }
    }
}

internal object Material3LegacySwitchComponents : AppLegacySwitchComponents {
    @Composable
    override fun PreferenceSwitch(
        title: String,
        modifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Material3SwitchItem(
                title = title,
                checked = isChecked,
                onCheckedChange = { onClick() },
                modifier = itemModifier,
                summary = description,
                icon = icon,
                isEnabled = isEnabled,
            )
        }
        if (LocalPreferenceGrouped.current) {
            content(modifier)
        } else {
            Material3PreferenceContainer(modifier = modifier) { content(Modifier) }
        }
    }
}

@Composable
fun PreferenceSwitch(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
    isChecked: Boolean = true,
    onClick: (() -> Unit) = {},
) {
    LocalAppComponents.current.legacySwitch.PreferenceSwitch(
        title = title,
        modifier = modifier,
        description = description,
        icon = icon,
        isEnabled = isEnabled,
        isChecked = isChecked,
        onClick = onClick,
    )
}

@Preview
@Composable
fun PreferenceSwitchPreview() {
    PreferenceSwitch(
        title = "Title",
        description = "Description of the preference item goes here.",
        icon = AppIcons.DoubleTap,
        onClick = {},
    )
}
