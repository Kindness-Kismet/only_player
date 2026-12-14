package one.only.player.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Checkbox as MaterialCheckbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference as MiuixCheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 开关/复选偏好契约
interface AppLegacyToggleComponents {
    @Composable
    fun SwitchWithDivider(
        title: String,
        modifier: Modifier,
        switchModifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onChecked: () -> Unit,
    )

    @Composable
    fun CheckboxPreference(
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    )
}

internal object MiuixLegacyToggleComponents : AppLegacyToggleComponents {
    @Composable
    override fun SwitchWithDivider(
        title: String,
        modifier: Modifier,
        switchModifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onChecked: () -> Unit,
    ) {
        PreferenceContainer(modifier = modifier) {
            BasicComponent(
                title = title,
                summary = description,
                startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                onClick = onClick,
                enabled = isEnabled,
                endActions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .height(40.dp)
                                .width(1.dp)
                                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                        )
                        Switch(
                            modifier = switchModifier,
                            checked = isChecked,
                            onCheckedChange = { onChecked() },
                            enabled = isEnabled,
                        )
                    }
                },
            )
        }
    }

    @Composable
    override fun CheckboxPreference(
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        PreferenceContainer {
            MiuixCheckboxPreference(
                title = title,
                summary = description,
                checked = isChecked,
                onCheckedChange = { onClick() },
                startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                checkboxLocation = CheckboxLocation.End,
                enabled = isEnabled,
            )
        }
    }
}

internal object CouiLegacyToggleComponents : AppLegacyToggleComponents {
    @Composable
    override fun SwitchWithDivider(
        title: String,
        modifier: Modifier,
        switchModifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onChecked: () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Item(
                modifier = itemModifier,
                enabled = isEnabled,
                icon = icon?.let { imageVector ->
                    {
                        AppIcon(imageVector = imageVector, contentDescription = null)
                    }
                },
                summary = description?.let { text ->
                    {
                        CouiText(text = text, kind = CouiTextKind.ItemSummary)
                    }
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .height(40.dp)
                                .width(1.dp)
                                .background(CouiTheme.colorScheme.outlineVariant),
                        )
                        CouiSwitch(
                            modifier = switchModifier,
                            checked = isChecked,
                            onCheckedChange = { onChecked() },
                            enabled = isEnabled,
                        )
                    }
                },
                onClick = onClick.takeIf { isEnabled },
            ) {
                CouiText(text = title, kind = CouiTextKind.ItemTitle)
            }
        }
        if (LocalPreferenceGrouped.current) {
            content(modifier)
        } else {
            Group(modifier = modifier) { content(Modifier) }
        }
    }

    @Composable
    override fun CheckboxPreference(
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Item(
                modifier = itemModifier,
                enabled = isEnabled,
                icon = icon?.let { imageVector ->
                    {
                        AppIcon(imageVector = imageVector, contentDescription = null)
                    }
                },
                summary = description?.let { text ->
                    {
                        CouiText(text = text, kind = CouiTextKind.ItemSummary)
                    }
                },
                trailing = { CouiCheckbox(checked = isChecked, enabled = isEnabled) },
                onClick = onClick.takeIf { isEnabled },
            ) {
                CouiText(text = title, kind = CouiTextKind.ItemTitle)
            }
        }
        if (LocalPreferenceGrouped.current) {
            content(Modifier)
        } else {
            Group { content(Modifier) }
        }
    }
}

internal object Material3LegacyToggleComponents : AppLegacyToggleComponents {
    @Composable
    override fun SwitchWithDivider(
        title: String,
        modifier: Modifier,
        switchModifier: Modifier,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onChecked: () -> Unit,
    ) {
        Material3PreferenceContainer(modifier = modifier) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = isEnabled, onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.let { imageVector ->
                    AppIcon(
                        imageVector = imageVector,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 16.dp),
                        tint = rememberAppColors().onSurface.copy(alpha = if (isEnabled) 1f else 0.38f),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = title,
                        role = AppTextRole.BODY1,
                        color = rememberAppColors().onSurface.copy(alpha = if (isEnabled) 1f else 0.38f),
                    )
                    description?.let { text ->
                        AppText(
                            text = text,
                            role = AppTextRole.FOOTNOTE1,
                            color = rememberAppColors().onSurfaceVariant,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .height(40.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                MaterialSwitch(
                    modifier = switchModifier,
                    checked = isChecked,
                    onCheckedChange = { onChecked() },
                    enabled = isEnabled,
                )
            }
        }
    }

    @Composable
    override fun CheckboxPreference(
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        isChecked: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        Material3PreferenceContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = isChecked, onClick = onClick, role = Role.Checkbox)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.let { imageVector ->
                    AppIcon(
                        imageVector = imageVector,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 16.dp),
                        tint = rememberAppColors().onSurface.copy(alpha = if (isEnabled) 1f else 0.38f),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = title,
                        role = AppTextRole.BODY1,
                        color = rememberAppColors().onSurface.copy(alpha = if (isEnabled) 1f else 0.38f),
                    )
                    description?.let { text ->
                        AppText(
                            text = text,
                            role = AppTextRole.FOOTNOTE1,
                            color = rememberAppColors().onSurfaceVariant,
                        )
                    }
                }
                MaterialCheckbox(
                    checked = isChecked,
                    onCheckedChange = null,
                    enabled = isEnabled,
                )
            }
        }
    }
}

@Composable
fun PreferenceSwitchWithDivider(
    title: String = "",
    modifier: Modifier = Modifier,
    switchModifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
    isChecked: Boolean = true,
    onClick: (() -> Unit) = {},
    onChecked: () -> Unit = {},
) {
    LocalAppComponents.current.legacyToggle.SwitchWithDivider(
        title = title,
        modifier = modifier,
        switchModifier = switchModifier,
        description = description,
        icon = icon,
        isEnabled = isEnabled,
        isChecked = isChecked,
        onClick = onClick,
        onChecked = onChecked,
    )
}

@Preview(showBackground = true)
@Composable
fun PreferenceSwitchWithDividerPreview() {
    PreferenceSwitchWithDivider(
        title = "Title",
        description = "Description of the preference items goes here.",
        icon = AppIcons.DoubleTap,
        onClick = {},
        onChecked = {},
    )
}

@Composable
fun PreferenceCheckbox(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
    isChecked: Boolean = true,
    onClick: (() -> Unit) = {},
    onLongClick: (() -> Unit) = {},
) {
    LocalAppComponents.current.legacyToggle.CheckboxPreference(
        title = title,
        description = description,
        icon = icon,
        isEnabled = isEnabled,
        isChecked = isChecked,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}
