package one.only.player.core.ui.components

import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.itos.coui.switch.Switch as CouiSwitch
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch

// 开关控件契约
interface AppSwitchComponents {
    @Composable
    fun Switch(
        isChecked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        isEnabled: Boolean,
    )
}

internal object MiuixSwitchComponents : AppSwitchComponents {
    @Composable
    override fun Switch(
        isChecked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        isEnabled: Boolean,
    ) {
        MiuixSwitch(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = isEnabled,
        )
    }
}

internal object CouiSwitchComponents : AppSwitchComponents {
    @Composable
    override fun Switch(
        isChecked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        isEnabled: Boolean,
    ) {
        CouiSwitch(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = isEnabled,
        )
    }
}

internal object Material3SwitchComponents : AppSwitchComponents {
    @Composable
    override fun Switch(
        isChecked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        isEnabled: Boolean,
    ) {
        MaterialSwitch(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = isEnabled,
        )
    }
}

@Composable
fun AppSwitch(
    isChecked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    LocalAppComponents.current.switch.Switch(
        isChecked = isChecked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        isEnabled = isEnabled,
    )
}
