package one.only.player.core.ui.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderDefaults as MaterialSliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.itos.coui.slider.CouiSliderDefaults
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.theme.CouiTheme
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults

// 滑条控件契约
interface AppSliderComponents {
    @Composable
    fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: (() -> Unit)?,
        foregroundColor: Color?,
        backgroundColor: Color?,
    )
}

internal object MiuixSliderComponents : AppSliderComponents {
    @Composable
    override fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: (() -> Unit)?,
        foregroundColor: Color?,
        backgroundColor: Color?,
    ) {
        val colors = when {
            foregroundColor != null && backgroundColor != null -> SliderDefaults.sliderColors(
                foregroundColor = foregroundColor,
                backgroundColor = backgroundColor,
            )

            foregroundColor != null -> SliderDefaults.sliderColors(foregroundColor = foregroundColor)
            backgroundColor != null -> SliderDefaults.sliderColors(backgroundColor = backgroundColor)
            else -> null
        }
        if (colors == null) {
            MiuixSlider(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier,
                enabled = isEnabled,
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
            )
        } else {
            MiuixSlider(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier,
                enabled = isEnabled,
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
            )
        }
    }
}

internal object CouiSliderComponents : AppSliderComponents {
    @Composable
    override fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: (() -> Unit)?,
        foregroundColor: Color?,
        backgroundColor: Color?,
    ) {
        val sliderModifier = modifier.fillMaxWidth()
        val colors = foregroundColor?.let {
            CouiSliderDefaults.colors(primary = it, dark = CouiTheme.isDark)
        }
        if (colors == null) {
            CouiSlider(
                modifier = sliderModifier,
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = isEnabled,
                onValueChangeFinished = { onValueChangeFinished?.invoke() },
            )
        } else {
            CouiSlider(
                modifier = sliderModifier,
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = isEnabled,
                onValueChangeFinished = { onValueChangeFinished?.invoke() },
                colors = colors,
            )
        }
    }
}

internal object Material3SliderComponents : AppSliderComponents {
    @Composable
    override fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: (() -> Unit)?,
        foregroundColor: Color?,
        backgroundColor: Color?,
    ) {
        if (foregroundColor == null && backgroundColor == null) {
            MaterialSlider(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier,
                enabled = isEnabled,
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
            )
            return
        }
        val activeColor = foregroundColor ?: MaterialTheme.colorScheme.primary
        MaterialSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = isEnabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = MaterialSliderDefaults.colors(
                thumbColor = activeColor,
                activeTrackColor = activeColor,
                inactiveTrackColor = backgroundColor ?: MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
    }
}

// 滑条门面
@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    foregroundColor: Color? = null,
    backgroundColor: Color? = null,
) {
    LocalAppComponents.current.slider.Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        isEnabled = isEnabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        foregroundColor = foregroundColor,
        backgroundColor = backgroundColor,
    )
}
