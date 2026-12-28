package one.only.player.feature.videopicker.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import one.only.player.core.ui.components.AppPopupMenu
import one.only.player.core.ui.components.AppPopupMenuItem

@Immutable
data class MenuAction(
    val text: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

// 顶栏与列表项的弹出菜单：透传至统一 AppPopupMenu 以支持样式自定义与圆角对齐。
@Composable
fun MenuActionsPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    groups: List<List<MenuAction>>,
    onDismissFinished: (() -> Unit)? = null,
) {
    AppPopupMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        groups = groups.map { group ->
            group.map { action ->
                AppPopupMenuItem(
                    text = action.text,
                    testTag = action.testTag,
                    icon = action.icon,
                    onClick = action.onClick,
                )
            }
        },
    )
}
