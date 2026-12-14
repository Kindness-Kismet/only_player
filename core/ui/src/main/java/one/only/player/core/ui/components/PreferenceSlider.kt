package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppSlider
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.preference.SliderPreference

// 滑条偏好契约
interface AppLegacySliderComponents {
    @Composable
    fun PreferenceSlider(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChange: (Float) -> Unit,
        onValueChangeFinished: () -> Unit,
        trailingContent: @Composable () -> Unit,
    )
}

internal object MiuixLegacySliderComponents : AppLegacySliderComponents {
    @Composable
    override fun PreferenceSlider(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChange: (Float) -> Unit,
        onValueChangeFinished: () -> Unit,
        trailingContent: @Composable () -> Unit,
    ) {
        PreferenceContainer(modifier = modifier) {
            SliderPreference(
                value = value,
                onValueChange = onValueChange,
                title = title,
                summary = description,
                startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                endActions = { trailingContent() },
                enabled = isEnabled,
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
            )
        }
    }
}

internal object CouiLegacySliderComponents : AppLegacySliderComponents {
    @Composable
    override fun PreferenceSlider(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChange: (Float) -> Unit,
        onValueChangeFinished: () -> Unit,
        trailingContent: @Composable () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Item(
                modifier = itemModifier,
                enabled = isEnabled,
                summary = description?.let { text ->
                    {
                        CouiText(text = text, kind = CouiTextKind.ItemSummary)
                    }
                },
                trailing = trailingContent,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CouiText(text = title, kind = CouiTextKind.ItemTitle)
                    AppSlider(
                        value = value,
                        onValueChange = onValueChange,
                        isEnabled = isEnabled,
                        valueRange = valueRange,
                        steps = steps,
                        onValueChangeFinished = onValueChangeFinished,
                    )
                }
            }
        }
        if (LocalPreferenceGrouped.current) content(modifier) else Group(modifier = modifier) { content(Modifier) }
    }
}

internal object Material3LegacySliderComponents : AppLegacySliderComponents {
    @Composable
    override fun PreferenceSlider(
        modifier: Modifier,
        title: String,
        description: String?,
        icon: ImageVector?,
        isEnabled: Boolean,
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChange: (Float) -> Unit,
        onValueChangeFinished: () -> Unit,
        trailingContent: @Composable () -> Unit,
    ) {
        val content: @Composable (Modifier) -> Unit = { itemModifier ->
            Row(
                modifier = itemModifier
                    .fillMaxWidth()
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
                        tint = rememberAppColors().onSurface.copy(alpha = if (isEnabled) 1f else 0.38f),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    AppText(text = title, role = AppTextRole.BODY1)
                    description?.let { text ->
                        AppText(
                            text = text,
                            role = AppTextRole.FOOTNOTE1,
                            color = rememberAppColors().onSurfaceVariant,
                        )
                    }
                    AppSlider(
                        value = value,
                        onValueChange = onValueChange,
                        isEnabled = isEnabled,
                        valueRange = valueRange,
                        steps = steps,
                        onValueChangeFinished = onValueChangeFinished,
                    )
                }
                trailingContent()
            }
        }
        if (LocalPreferenceGrouped.current) {
            content(modifier)
        } else {
            Material3PreferenceContainer(modifier = modifier) { content(Modifier) }
        }
    }
}

@Composable
fun PreferenceSlider(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    trailingContent: @Composable () -> Unit = {},
) {
    LocalAppComponents.current.legacySlider.PreferenceSlider(
        modifier = modifier,
        title = title,
        description = description,
        icon = icon,
        isEnabled = isEnabled,
        value = value,
        valueRange = valueRange,
        steps = steps,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        trailingContent = trailingContent,
    )
}
