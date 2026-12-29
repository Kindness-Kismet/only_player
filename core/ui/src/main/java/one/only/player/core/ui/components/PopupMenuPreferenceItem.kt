package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 静态且不超过 7 项的设置选择行，统一复用弹出菜单与上下指示箭头。
@Composable
fun PopupMenuPreferenceItem(
    title: String,
    menuItems: List<AppPopupMenuItem>,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }

    PreferenceContainer(modifier = modifier) {
        Box(modifier = Modifier.fillMaxWidth()) {
            BasicComponent(
                title = title,
                summary = description,
                startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
                endActions = {
                    DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions)
                },
                holdDownState = expanded,
                onClick = if (isEnabled) ({ expanded = true }) else null,
                enabled = isEnabled,
            )
            AppPopupMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                groups = listOf(menuItems),
            )
        }
    }
}
