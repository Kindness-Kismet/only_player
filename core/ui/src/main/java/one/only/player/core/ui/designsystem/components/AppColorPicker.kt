package one.only.player.core.ui.designsystem.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R

// 简单的 HSV 取色器：预览 + 色相/饱和度/明度滑条
@Composable
fun AppColorPicker(
    color: Color,
    onColorChange: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 只取首次传入的颜色，避免滑条回调反向重置选择
    val initialHsv = remember { color.toHsv() }
    var hue by remember(initialHsv) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialHsv) { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember(initialHsv) { mutableFloatStateOf(initialHsv[2]) }
    val resolved = remember(hue, saturation, brightness) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness)))
    }
    LaunchedEffect(resolved) {
        onColorChange(resolved)
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(resolved),
        )
        AppText(
            text = "#%06X".format(resolved.toArgb() and 0xFFFFFF),
            role = AppTextRole.BODY2,
        )
        AppText(text = stringResource(R.string.color_hue), role = AppTextRole.BODY2)
        AppSlider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
        AppText(text = stringResource(R.string.color_saturation), role = AppTextRole.BODY2)
        AppSlider(value = saturation, onValueChange = { saturation = it })
        AppText(text = stringResource(R.string.color_brightness), role = AppTextRole.BODY2)
        AppSlider(value = brightness, onValueChange = { brightness = it })
    }
}

private fun Color.toHsv(): FloatArray = FloatArray(3).also {
    AndroidColor.colorToHSV(toArgb(), it)
}
