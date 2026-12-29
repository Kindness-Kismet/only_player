package one.only.player.core.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider as ComposePopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import one.only.player.core.model.PopupMenuStyle
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils

@Immutable
data class AppPopupMenuItem(
    val text: String,
    val testTag: String,
    val icon: ImageVector? = null,
    val isSelected: Boolean = false,
    val onClick: () -> Unit,
)

internal const val GlassPopupExitDelayMillis = 420L

private object FullScreenPopupPositionProvider : ComposePopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

// 统一弹出菜单入口：默认与 HyperOS 4 两种样式均复用 c001apk 边缘形变动效，
// 在独立 Dialog 窗口内使用时需设 useWindowHost = true，让菜单在独立窗口中完整显示。
@Composable
fun AppPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    groups: List<List<AppPopupMenuItem>>,
    onDismissFinished: (() -> Unit)? = null,
    useWindowHost: Boolean = false,
) {
    val visibleGroups = groups.filter(List<AppPopupMenuItem>::isNotEmpty)
    val itemCount = visibleGroups.sumOf(List<AppPopupMenuItem>::size)
    val popupStyle = LocalPopupMenuStyle.current

    UnifiedMorphPopup(
        expanded = expanded && itemCount > 0,
        isHyperOs = popupStyle == PopupMenuStyle.HYPER_OS_4,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        useWindowHost = useWindowHost,
    ) {
        if (popupStyle == PopupMenuStyle.HYPER_OS_4) {
            HyperOsPopupItems(visibleGroups, onDismissRequest)
        } else {
            StandardPopupItems(visibleGroups, itemCount, onDismissRequest)
        }
    }
}

// 预览等自定义内容沿用普通菜单的锚点、样式与 c001apk 动效，交互时不自动关闭。
@Composable
fun AppPopupPanel(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    width: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isHyperOs = LocalPopupMenuStyle.current == PopupMenuStyle.HYPER_OS_4
    UnifiedMorphPopup(
        expanded = expanded,
        isHyperOs = isHyperOs,
        onDismissRequest = onDismissRequest,
        onDismissFinished = null,
        useWindowHost = false,
        sizing = GlassPopupSizing(maxWidth = width),
    ) {
        Column(modifier = Modifier.width(width), content = content)
    }
}

@Composable
internal fun ColumnScope.StandardPopupItems(
    groups: List<List<AppPopupMenuItem>>,
    itemCount: Int,
    onDismissRequest: () -> Unit,
) {
    var itemIndex = 0
    groups.forEachIndexed { groupIndex, group ->
        group.forEachIndexed { indexInGroup, item ->
            val currentIndex = itemIndex++
            Column {
                if (groupIndex > 0 && indexInGroup == 0) HorizontalDivider()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(item.testTag),
                    propagateMinConstraints = true,
                ) {
                    DropdownImpl(
                        item = DropdownItem(
                            text = item.text,
                            icon = item.icon?.let { iconVector ->
                                { modifier ->
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = null,
                                        modifier = modifier,
                                    )
                                }
                            },
                        ),
                        optionSize = itemCount,
                        isSelected = item.isSelected,
                        index = currentIndex,
                        dropdownColors = DropdownDefaults.dropdownColors(),
                        isFirst = currentIndex == 0,
                        isLast = currentIndex == itemCount - 1,
                        onSelectedIndexChange = {
                            onDismissRequest()
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedMorphPopup(
    expanded: Boolean,
    isHyperOs: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)?,
    useWindowHost: Boolean,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    content: @Composable ColumnScope.() -> Unit,
) {
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val popupVisibleState = remember { mutableStateOf(false) }

    LaunchedEffect(expanded, isHyperOs) {
        if (expanded) {
            popupVisibleState.value = true
        } else if (isHyperOs && popupVisibleState.value) {
            // 保留宿主等待 GlassPopup 播完弹性收起动效再卸载。
            delay(GlassPopupExitDelayMillis)
            popupVisibleState.value = false
            onDismissFinished?.invoke()
        }
    }

    // 锚点占位与触发按钮同处父 Box，直接读取父容器窗口坐标定位。
    Box(
        modifier = Modifier.onGloballyPositioned { coordinates ->
            val target = coordinates.parentLayoutCoordinates ?: coordinates
            if (target.isAttached) {
                anchorBounds = target.boundsInWindow()
            }
        },
    )

    val hostContent: @Composable (Backdrop?, Boolean) -> Unit = { backdrop, handleBack ->
        MorphPopupHostContent(
            expanded = expanded,
            isHyperOs = isHyperOs,
            onDismissRequest = onDismissRequest,
            anchorBounds = anchorBounds,
            backdrop = backdrop,
            sizing = sizing,
            handleBack = handleBack,
            onDismissFinished = {
                popupVisibleState.value = false
                onDismissFinished?.invoke()
            },
            content = content,
        )
    }

    if (useWindowHost) {
        if (popupVisibleState.value) {
            Popup(
                popupPositionProvider = FullScreenPopupPositionProvider,
                onDismissRequest = onDismissRequest,
                properties = PopupProperties(
                    focusable = true,
                    clippingEnabled = false,
                ),
            ) {
                hostContent(null, false)
            }
        }
        return
    }

    val backdrop = if (isHyperOs) LocalPopupBackdrop.current else null
    MiuixPopupUtils.PopupLayout(
        visible = popupVisibleState,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        enableWindowDim = false,
        enableBackHandler = false,
        renderInRootScaffold = true,
    ) {
        hostContent(backdrop, true)
    }
}

@Composable
private fun MorphPopupHostContent(
    expanded: Boolean,
    isHyperOs: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    backdrop: Backdrop?,
    sizing: GlassPopupSizing,
    handleBack: Boolean,
    onDismissFinished: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
    ) {
        if (isHyperOs) {
            var animatedShow by remember { mutableStateOf(false) }
            LaunchedEffect(expanded) {
                if (expanded) {
                    if (!animatedShow) withFrameNanos { }
                    animatedShow = true
                } else {
                    animatedShow = false
                }
            }
            GlassPopup(
                show = animatedShow,
                onDismissRequest = onDismissRequest,
                anchorBounds = anchorBounds,
                backdrop = backdrop,
                horizontalAlignment = Alignment.End,
                sizing = sizing,
                content = content,
            )
        } else {
            MorphMotionPopup(
                show = expanded,
                onDismissRequest = onDismissRequest,
                anchorBounds = anchorBounds,
                minWidth = sizing.minWidth,
                maxWidth = sizing.maxWidth,
                maxHeight = sizing.maxHeight,
                safeMargin = sizing.safeMargin,
                horizontalAlignment = Alignment.End,
                handleBack = handleBack,
                onDismissFinished = onDismissFinished,
                content = content,
            )
        }
    }
}

@Composable
internal fun ColumnScope.HyperOsPopupItems(
    groups: List<List<AppPopupMenuItem>>,
    onDismissRequest: () -> Unit,
) {
    groups.forEachIndexed { groupIndex, group ->
        if (groupIndex > 0) {
            HorizontalDivider(
                modifier = Modifier.padding(
                    horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                    vertical = GlassPopupDefaults.DividerPaddingVertical,
                ),
                thickness = GlassPopupDefaults.DividerThickness,
            )
        }
        group.forEach { item ->
            GlassPopupItem(
                text = item.text,
                icon = item.icon,
                selected = item.isSelected,
                modifier = Modifier.testTag(item.testTag),
                onClick = {
                    onDismissRequest()
                    item.onClick()
                },
            )
        }
    }
}
