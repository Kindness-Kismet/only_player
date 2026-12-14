package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.window.WindowListPopup

@Immutable
data class MenuAction(
    val text: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

// 顶栏图标按钮的下拉菜单：分组之间自动插入分隔线，弹窗与屏幕边缘留出边距。
@Composable
fun MenuActionsPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    groups: List<List<MenuAction>>,
) {
    val visibleGroups = groups.filter(List<MenuAction>::isNotEmpty)
    val actionCount = visibleGroups.sumOf(List<MenuAction>::size)
    if (LocalDesignSystem.current == DesignSystem.COUI) {
        CouiMenuActionsPopup(
            expanded = expanded && actionCount > 0,
            onDismissRequest = onDismissRequest,
            visibleGroups = visibleGroups,
        )
        return
    }
    if (LocalDesignSystem.current == DesignSystem.MATERIAL3) {
        Material3MenuActionsPopup(
            expanded = expanded && actionCount > 0,
            onDismissRequest = onDismissRequest,
            visibleGroups = visibleGroups,
        )
        return
    }
    WindowListPopup(
        show = expanded && actionCount > 0,
        popupPositionProvider = MenuPositionProvider,
        alignment = PopupPositionProvider.Align.End,
        onDismissRequest = onDismissRequest,
    ) {
        val dismiss = LocalDismissState.current
        ListPopupColumn {
            var actionIndex = 0
            visibleGroups.forEachIndexed { groupIndex, group ->
                group.forEachIndexed { indexInGroup, action ->
                    val currentIndex = actionIndex++
                    // 分隔线并入分组首项，保证 ListPopupColumn 的直接子节点数等于操作数；
                    // 它的可见高度按前 8 个子节点计算，分隔线单独占位会把末尾操作挤进滚动区。
                    Column {
                        if (groupIndex > 0 && indexInGroup == 0) HorizontalDivider()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(action.testTag),
                            propagateMinConstraints = true,
                        ) {
                            DropdownImpl(
                                item = DropdownItem(
                                    text = action.text,
                                    icon = { modifier ->
                                        Icon(
                                            imageVector = action.icon,
                                            contentDescription = null,
                                            modifier = modifier,
                                        )
                                    },
                                ),
                                optionSize = actionCount,
                                isSelected = false,
                                index = currentIndex,
                                dropdownColors = DropdownDefaults.dropdownColors(),
                                isFirst = currentIndex == 0,
                                isLast = currentIndex == actionCount - 1,
                                onSelectedIndexChange = {
                                    dismiss?.invoke()
                                    onDismissRequest()
                                    action.onClick()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Material3MenuActionsPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    visibleGroups: List<List<MenuAction>>,
) {
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        visibleGroups.forEachIndexed { groupIndex, group ->
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(groupIndex, visibleGroups.size)) {
                group.forEachIndexed { indexInGroup, action ->
                    DropdownMenuItem(
                        onClick = {
                            onDismissRequest()
                            action.onClick()
                        },
                        text = { AppText(text = action.text, role = AppTextRole.BODY1) },
                        shape = MenuDefaults.itemShape(indexInGroup, group.size).shape,
                        modifier = Modifier.testTag(action.testTag),
                        leadingIcon = {
                            AppIcon(imageVector = action.icon, contentDescription = null)
                        },
                    )
                }
            }
        }
    }
}

// miuix 默认的 DropdownPositionProvider 水平边距为 0，会让菜单紧贴屏幕边缘。
private val MenuPositionProvider = ListPopupDefaults.dropdownPositionProvider(horizontalMargin = 12.dp)

// COUI 菜单，分组首项带分隔线
@Composable
private fun CouiMenuActionsPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    visibleGroups: List<List<MenuAction>>,
) {
    val items = visibleGroups.flatMapIndexed { groupIndex, group ->
        group.mapIndexed { indexInGroup, action ->
            CouiMenuItem(
                value = action,
                text = action.text,
                icon = action.icon,
                dividerBefore = groupIndex > 0 && indexInGroup == 0,
            )
        }
    }
    CouiMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        items = items,
        onItemClick = { item ->
            onDismissRequest()
            item.value.onClick()
        },
    )
}
