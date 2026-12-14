package one.only.player.core.ui.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface as MaterialSurface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface

// 标签胶囊控件契约
interface AppChipComponents {
    @Composable
    fun Chip(
        text: String,
        modifier: Modifier,
    )
}

internal object MiuixChipComponents : AppChipComponents {
    @Composable
    override fun Chip(
        text: String,
        modifier: Modifier,
    ) {
        val colors = rememberAppColors()
        MiuixSurface(
            modifier = modifier,
            shape = RoundedCornerShape(50),
            color = colors.secondaryContainer,
        ) {
            AppChipContent(text = text, color = colors.onSecondaryContainer)
        }
    }
}

// Material3 与 COUI 低版本回退共用 Material Surface 实现
internal val Material3ChipComponents: AppChipComponents = CouiChipComponents

internal object CouiChipComponents : AppChipComponents {
    @Composable
    override fun Chip(
        text: String,
        modifier: Modifier,
    ) {
        val colors = rememberAppColors()
        MaterialSurface(
            modifier = modifier,
            shape = RoundedCornerShape(50),
            color = colors.secondaryContainer,
        ) {
            AppChipContent(text = text, color = colors.onSecondaryContainer)
        }
    }
}

@Composable
private fun AppChipContent(
    text: String,
    color: androidx.compose.ui.graphics.Color,
) {
    AppText(
        text = text,
        role = AppTextRole.BODY2,
        color = color,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// 小标签胶囊，配色来自当前设计系统
@Composable
fun AppChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    LocalAppComponents.current.chip.Chip(text = text, modifier = modifier)
}
