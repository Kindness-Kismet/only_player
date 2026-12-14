package one.only.player.core.ui.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

// 偏好行控件契约
interface AppPreferenceRowComponents {
    @Composable
    fun PreferenceCard(
        modifier: Modifier,
        insideMargin: PaddingValues?,
        content: @Composable ColumnScope.() -> Unit,
    )

    @Composable
    fun ClickableRow(
        modifier: Modifier,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        onClick: () -> Unit,
        content: @Composable ColumnScope.() -> Unit,
    )

    @Composable
    fun PreferenceRow(
        title: String,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
    )

    @Composable
    fun SwitchRow(
        title: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
    )

    @Composable
    fun SliderRow(
        title: String,
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        valueText: String?,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: () -> Unit,
    )
}

internal object MiuixPreferenceRowComponents : AppPreferenceRowComponents {
    @Composable
    override fun PreferenceCard(
        modifier: Modifier,
        insideMargin: PaddingValues?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        val cardColors = top.yukonga.miuix.kmp.basic.CardDefaults.defaultColors(
            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surfaceContainerHigh,
        )
        if (insideMargin == null) {
            Card(modifier = modifier, colors = cardColors, content = content)
        } else {
            Card(modifier = modifier, insideMargin = insideMargin, colors = cardColors, content = content)
        }
    }

    @Composable
    override fun ClickableRow(
        modifier: Modifier,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        onClick: () -> Unit,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        BasicComponent(
            modifier = modifier,
            insideMargin = contentPadding,
            onClick = onClick.takeIf { isEnabled },
        ) {
            content()
        }
    }

    @Composable
    override fun PreferenceRow(
        title: String,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
    ) {
        ArrowPreference(
            modifier = modifier,
            title = title,
            summary = summary,
            startAction = icon?.let { { AppIcon(imageVector = it, contentDescription = null) } },
            onClick = onClick,
            enabled = isEnabled,
        )
    }

    @Composable
    override fun SwitchRow(
        title: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
    ) {
        SwitchPreference(
            modifier = modifier,
            title = title,
            summary = summary,
            startAction = icon?.let { { AppIcon(imageVector = it, contentDescription = null) } },
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = isEnabled,
        )
    }

    @Composable
    override fun SliderRow(
        title: String,
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        valueText: String?,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: () -> Unit,
    ) {
        SliderPreference(
            modifier = modifier,
            title = title,
            value = value,
            valueText = valueText,
            valueRange = valueRange,
            steps = steps,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}

internal object CouiPreferenceRowComponents : AppPreferenceRowComponents {
    @Composable
    override fun PreferenceCard(
        modifier: Modifier,
        insideMargin: PaddingValues?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        Group(modifier = modifier, content = content)
    }

    @Composable
    override fun ClickableRow(
        modifier: Modifier,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        onClick: () -> Unit,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        Item(
            modifier = modifier,
            enabled = isEnabled,
            onClick = onClick.takeIf { isEnabled },
        ) {
            Column(content = content)
        }
    }

    @Composable
    override fun PreferenceRow(
        title: String,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
    ) {
        Item(
            modifier = modifier,
            enabled = isEnabled,
            icon = icon?.let { imageVector ->
                {
                    AppIcon(imageVector = imageVector, contentDescription = null)
                }
            },
            summary = summary?.let { text ->
                {
                    CouiText(text = text, kind = CouiTextKind.ItemSummary)
                }
            },
            onClick = onClick.takeIf { isEnabled },
        ) {
            CouiText(text = title, kind = CouiTextKind.ItemTitle)
        }
    }

    @Composable
    override fun SwitchRow(
        title: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
    ) {
        CouiSwitchItem(
            title = title,
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            summary = summary,
            icon = icon,
            isEnabled = isEnabled,
        )
    }

    @Composable
    override fun SliderRow(
        title: String,
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        valueText: String?,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: () -> Unit,
    ) {
        Item(modifier = modifier) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CouiText(text = title, kind = CouiTextKind.ItemTitle)
                CouiSlider(
                    modifier = Modifier.fillMaxWidth(),
                    value = value,
                    onValueChange = onValueChange,
                    valueRange = valueRange,
                    steps = steps,
                    onValueChangeFinished = onValueChangeFinished,
                )
            }
        }
    }
}

internal object Material3PreferenceRowComponents : AppPreferenceRowComponents {
    @Composable
    override fun PreferenceCard(
        modifier: Modifier,
        insideMargin: PaddingValues?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        MaterialCard(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(insideMargin ?: PaddingValues(0.dp)),
                content = content,
            )
        }
    }

    @Composable
    override fun ClickableRow(
        modifier: Modifier,
        isEnabled: Boolean,
        contentPadding: PaddingValues,
        onClick: () -> Unit,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clickable(enabled = isEnabled, onClick = onClick)
                .padding(contentPadding),
            content = content,
        )
    }

    @Composable
    override fun PreferenceRow(
        title: String,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        onClick: () -> Unit,
    ) {
        val colors = rememberAppColors()
        val titleAlpha = if (isEnabled) 1f else 0.38f
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clickable(enabled = isEnabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let { imageVector ->
                AppIcon(
                    imageVector = imageVector,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .size(24.dp),
                    tint = colors.onSurface.copy(alpha = titleAlpha),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    role = AppTextRole.BODY1,
                    color = colors.onSurface.copy(alpha = titleAlpha),
                )
                summary?.let { text ->
                    AppText(
                        text = text,
                        role = AppTextRole.FOOTNOTE1,
                        color = colors.onSurfaceVariant.copy(alpha = titleAlpha),
                    )
                }
            }
        }
    }

    @Composable
    override fun SwitchRow(
        title: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        summary: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
    ) {
        Material3SwitchItem(
            title = title,
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            summary = summary,
            icon = icon,
            isEnabled = isEnabled,
        )
    }

    @Composable
    override fun SliderRow(
        title: String,
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        valueText: String?,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: () -> Unit,
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = title,
                    role = AppTextRole.BODY1,
                    modifier = Modifier.weight(1f),
                )
                valueText?.let { text ->
                    AppText(
                        text = text,
                        role = AppTextRole.FOOTNOTE1,
                        color = rememberAppColors().onSurfaceVariant,
                    )
                }
            }
            AppSlider(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
            )
        }
    }
}

// Material3 开关行内容，供分组内外复用
@Composable
internal fun Material3SwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
) {
    val colors = rememberAppColors()
    val titleAlpha = if (isEnabled) 1f else 0.38f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = isEnabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { imageVector ->
            AppIcon(
                imageVector = imageVector,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(24.dp),
                tint = colors.onSurface.copy(alpha = titleAlpha),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = title,
                role = AppTextRole.BODY1,
                color = colors.onSurface.copy(alpha = titleAlpha),
            )
            summary?.let { text ->
                AppText(
                    text = text,
                    role = AppTextRole.FOOTNOTE1,
                    color = colors.onSurfaceVariant.copy(alpha = titleAlpha),
                )
            }
        }
        MaterialSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = isEnabled,
        )
    }
}

// 开关行内容，供分组内外复用
@Composable
internal fun CouiSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
) {
    Item(
        modifier = modifier.toggleable(
            value = checked,
            enabled = isEnabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        enabled = isEnabled,
        icon = icon?.let { imageVector ->
            {
                AppIcon(imageVector = imageVector, contentDescription = null)
            }
        },
        summary = summary?.let { text ->
            {
                CouiText(text = text, kind = CouiTextKind.ItemSummary)
            }
        },
        trailing = {
            CouiSwitch(
                checked = checked,
                onCheckedChange = null,
                enabled = isEnabled,
            )
        },
    ) {
        CouiText(text = title, kind = CouiTextKind.ItemTitle)
    }
}

// 偏好分组卡片
@Composable
fun AppPreferenceCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    LocalAppComponents.current.preferenceRow.PreferenceCard(
        modifier = modifier,
        insideMargin = insideMargin,
        content = content,
    )
}

// 无箭头的可点击行
@Composable
fun AppClickableRow(
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    LocalAppComponents.current.preferenceRow.ClickableRow(
        modifier = modifier,
        isEnabled = isEnabled,
        contentPadding = contentPadding,
        onClick = onClick,
        content = content,
    )
}

// 可点击的偏好行
@Composable
fun AppPreferenceRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    LocalAppComponents.current.preferenceRow.PreferenceRow(
        title = title,
        modifier = modifier,
        summary = summary,
        icon = icon,
        isEnabled = isEnabled,
        onClick = onClick,
    )
}

// 开关偏好行，整行可切换
@Composable
fun AppSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
) {
    LocalAppComponents.current.preferenceRow.SwitchRow(
        title = title,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        summary = summary,
        icon = icon,
        isEnabled = isEnabled,
    )
}

// 滑条偏好行
@Composable
fun AppSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: () -> Unit = {},
) {
    LocalAppComponents.current.preferenceRow.SliderRow(
        title = title,
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        valueText = valueText,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
    )
}
