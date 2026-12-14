package one.only.player.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardDefaults as MaterialCardDefaults
import androidx.compose.material3.Checkbox as MaterialCheckbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton as MaterialRadioButton
import androidx.compose.material3.Surface as MaterialSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.radiobutton.RadioButton as CouiRadioButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalPreferenceGrouped = compositionLocalOf { false }

// 偏好条目契约
interface AppPreferenceComponents {
    @Composable
    fun PreferenceGroup(
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    )

    @Composable
    fun PreferenceItem(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        showArrow: Boolean,
        trailingContent: @Composable RowScope.() -> Unit,
    )

    @Composable
    fun SelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    )

    @Composable
    fun SingleSelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
    )
}

internal object MiuixPreferenceComponents : AppPreferenceComponents {
    @Composable
    override fun PreferenceGroup(
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        CompositionLocalProvider(LocalPreferenceGrouped provides true) {
            Card(
                modifier = modifier.fillMaxWidth(),
                // 原生 surfaceContainer 与页面/弹窗底同色，改用高一阶容器色保证卡片可见
                colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainerHigh),
                content = content,
            )
        }
    }

    @Composable
    override fun PreferenceItem(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        showArrow: Boolean,
        trailingContent: @Composable RowScope.() -> Unit,
    ) {
        PreferenceContainer(modifier = modifier) {
            if (showArrow) {
                ArrowPreference(
                    title = title,
                    summary = description,
                    startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                    endActions = trailingContent,
                    onClick = onClick,
                    enabled = isEnabled,
                )
            } else {
                BasicComponent(
                    title = title,
                    summary = description,
                    startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                    endActions = trailingContent,
                    onClick = if (isEnabled) onClick else null,
                    enabled = isEnabled,
                )
            }
        }
    }

    @Composable
    override fun SelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        PreferenceContainer(modifier = modifier) {
            CheckboxPreference(
                title = title,
                summary = description,
                checked = isSelected,
                onCheckedChange = { onClick() },
                checkboxLocation = CheckboxLocation.End,
            )
        }
    }

    @Composable
    override fun SingleSelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
    ) {
        PreferenceContainer(modifier = modifier) {
            RadioButtonPreference(
                title = title,
                summary = description,
                selected = isSelected,
                onClick = onClick,
            )
        }
    }
}

internal object CouiPreferenceComponents : AppPreferenceComponents {
    @Composable
    override fun PreferenceGroup(
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        CompositionLocalProvider(LocalPreferenceGrouped provides true) {
            Group(modifier = modifier, content = content)
        }
    }

    @Composable
    override fun PreferenceItem(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        showArrow: Boolean,
        trailingContent: @Composable RowScope.() -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Item(
                modifier = itemModifier,
                onClick = onClick.takeIf { isEnabled },
                enabled = isEnabled,
                icon = icon?.let { imageVector ->
                    {
                        AppIcon(imageVector = imageVector, contentDescription = null)
                    }
                },
                summary = description?.let { summary ->
                    {
                        CouiText(text = summary, kind = CouiTextKind.ItemSummary)
                    }
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, content = trailingContent)
                    if (showArrow) {
                        AppIcon(
                            imageVector = AppIcons.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.rotate(-90f),
                        )
                    }
                },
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
    override fun SelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Item(
                modifier = itemModifier,
                onClick = onClick,
                summary = description?.let { summary ->
                    {
                        CouiText(text = summary, kind = CouiTextKind.ItemSummary)
                    }
                },
                trailing = { Checkbox(checked = isSelected) },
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
    override fun SingleSelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Item(
                modifier = itemModifier,
                onClick = onClick,
                summary = description?.let { summary ->
                    {
                        CouiText(text = summary, kind = CouiTextKind.ItemSummary)
                    }
                },
                trailing = { CouiRadioButton(selected = isSelected) },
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
}

internal object Material3PreferenceComponents : AppPreferenceComponents {
    @Composable
    override fun PreferenceGroup(
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        CompositionLocalProvider(LocalPreferenceGrouped provides true) {
            MaterialCard(
                modifier = modifier.fillMaxWidth(),
                shape = preferenceCardShape(),
                colors = MaterialCardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                content = content,
            )
        }
    }

    @Composable
    override fun PreferenceItem(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
        showArrow: Boolean,
        trailingContent: @Composable RowScope.() -> Unit,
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
                Row(verticalAlignment = Alignment.CenterVertically, content = trailingContent)
                if (showArrow) {
                    AppIcon(
                        imageVector = AppIcons.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.rotate(-90f),
                        tint = rememberAppColors().onSurfaceVariant,
                    )
                }
            }
        }
    }

    @Composable
    override fun SelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        Material3PreferenceContainer(modifier = modifier) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = isSelected, onClick = onClick, role = Role.Checkbox)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(text = title, role = AppTextRole.BODY1)
                    description?.let { text ->
                        AppText(
                            text = text,
                            role = AppTextRole.FOOTNOTE1,
                            color = rememberAppColors().onSurfaceVariant,
                        )
                    }
                }
                MaterialCheckbox(checked = isSelected, onCheckedChange = null)
            }
        }
    }

    @Composable
    override fun SingleSelectablePreference(
        title: String,
        modifier: Modifier,
        description: String?,
        isSelected: Boolean,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)?,
    ) {
        Material3PreferenceContainer(modifier = modifier) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(text = title, role = AppTextRole.BODY1)
                    description?.let { text ->
                        AppText(
                            text = text,
                            role = AppTextRole.FOOTNOTE1,
                            color = rememberAppColors().onSurfaceVariant,
                        )
                    }
                }
                MaterialRadioButton(selected = isSelected, onClick = null)
            }
        }
    }
}

@Composable
internal fun Material3PreferenceContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (LocalPreferenceGrouped.current) {
        Box(modifier = modifier) {
            content()
        }
    } else {
        MaterialSurface(
            shape = preferenceCardShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = modifier,
        ) {
            content()
        }
    }
}

@Composable
fun PreferenceGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    LocalAppComponents.current.preference.PreferenceGroup(
        modifier = modifier,
        content = content,
    )
}

@Composable
internal fun PreferenceContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (LocalPreferenceGrouped.current) {
        Box(modifier = modifier) {
            content()
        }
    } else {
        Surface(
            shape = preferenceCardShape(),
            // 原生浅色 surfaceContainer 为纯白，与弹窗底同色会吞掉卡片，改用高一阶容器色拉开层次
            color = MiuixTheme.colorScheme.surfaceContainerHigh,
            modifier = modifier,
        ) {
            content()
        }
    }
}

@Composable
fun PreferenceItem(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    showArrow: Boolean = false,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    LocalAppComponents.current.preference.PreferenceItem(
        modifier = modifier,
        title = title,
        description = description,
        icon = icon,
        isEnabled = isEnabled,
        onClick = onClick,
        onLongClick = onLongClick,
        showArrow = showArrow,
        trailingContent = trailingContent,
    )
}

private val PreferenceCardShape = RoundedCornerShape(18.dp)

// 独立卡片圆角：每个条目使用统一的完整圆角
@Composable
internal fun preferenceCardShape(): RoundedCornerShape = PreferenceCardShape

@Composable
internal fun PreferenceIcon(
    icon: ImageVector,
    isEnabled: Boolean,
) {
    MiuixIcon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.padding(end = 12.dp),
        tint = MiuixTheme.colorScheme.onBackground.applyAlpha(isEnabled),
    )
}

@Composable
fun SelectablePreference(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    isSelected: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
) {
    LocalAppComponents.current.preference.SelectablePreference(
        title = title,
        modifier = modifier,
        description = description,
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

@Composable
fun SingleSelectablePreference(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    isSelected: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    LocalAppComponents.current.preference.SingleSelectablePreference(
        title = title,
        modifier = modifier,
        description = description,
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

@Preview(showBackground = true)
@Composable
fun PreferenceItemPreview() {
    PreferenceItem(
        title = "Title",
        description = "Description of the preference item goes here.",
        icon = AppIcons.DoubleTap,
        isEnabled = true,
    )
}

@Preview(showBackground = true)
@Composable
fun SelectablePreferencePreview() {
    SelectablePreference(
        title = "Title",
        description = "Description of the preference item goes here.",
    )
}

internal fun Color.applyAlpha(isEnabled: Boolean): Color = if (isEnabled) this else this.copy(alpha = 0.6f)
