package one.only.player.core.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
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
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils
import top.yukonga.miuix.kmp.window.WindowListPopup

@Immutable
data class AppPopupMenuItem(
    val text: String,
    val testTag: String,
    val icon: ImageVector? = null,
    val isSelected: Boolean = false,
    val onClick: () -> Unit,
)

private val DefaultMenuPositionProvider = ListPopupDefaults.dropdownPositionProvider(
    horizontalMargin = 12.dp,
    verticalMargin = 0.dp,
)

// 原生 OverlayListPopup 覆盖右侧值与箭头区域展开，空间不足时自动向上翻转。
internal val OverlapValuePositionProvider: PopupPositionProvider = object : PopupPositionProvider {
    private val margins = PaddingValues(horizontal = 12.dp, vertical = 0.dp)

    override fun getMargins(): PaddingValues = margins

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowBounds: IntRect,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
        popupMargin: IntRect,
        alignment: PopupPositionProvider.Align,
    ): IntOffset {
        val alignEnd = when (alignment) {
            PopupPositionProvider.Align.End,
            PopupPositionProvider.Align.TopEnd,
            PopupPositionProvider.Align.BottomEnd,
            -> layoutDirection == LayoutDirection.Ltr
            else -> layoutDirection == LayoutDirection.Rtl
        }
        val minX = windowBounds.left + popupMargin.left
        val maxX = (windowBounds.right - popupMargin.right - popupContentSize.width).coerceAtLeast(minX)
        val wantedX = if (alignEnd) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val x = wantedX.coerceIn(minX, maxX)

        val minY = minOf(windowBounds.top + popupMargin.top, anchorBounds.top).coerceAtLeast(windowBounds.top)
        val maxY = (windowBounds.bottom - popupMargin.bottom - popupContentSize.height).coerceAtLeast(minY)
        val below = windowBounds.bottom - popupMargin.bottom - anchorBounds.top
        val above = anchorBounds.bottom - minY
        val alignTop = popupContentSize.height <= below || below >= above
        val wantedY = if (alignTop) anchorBounds.top else anchorBounds.bottom - popupContentSize.height
        val y = wantedY.coerceIn(minY, maxY)
        return IntOffset(x, y)
    }
}

internal const val GlassPopupExitDelayMillis = 420L

private object FullScreenPopupPositionProvider : ComposePopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

// 统一弹出菜单入口：默认走原生 OverlayListPopup/WindowListPopup，HyperOS 4 走 GlassPopup，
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

    if (popupStyle == PopupMenuStyle.HYPER_OS_4) {
        HyperOsPopupMenu(
            expanded = expanded && itemCount > 0,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            useWindowHost = useWindowHost,
        ) {
            HyperOsPopupItems(visibleGroups, onDismissRequest)
        }
        return
    }

    StandardPopupMenu(
        expanded = expanded && itemCount > 0,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        groups = visibleGroups,
        itemCount = itemCount,
        useWindowHost = useWindowHost,
    )
}

// 预览等自定义内容沿用普通菜单的锚点与样式，交互时不自动关闭。
@Composable
fun AppPopupPanel(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    width: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalPopupMenuStyle.current == PopupMenuStyle.HYPER_OS_4) {
        HyperOsPopupMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            onDismissFinished = null,
            useWindowHost = false,
            sizing = GlassPopupSizing(maxWidth = width),
        ) {
            Column(modifier = Modifier.width(width), content = content)
        }
    } else {
        OverlayListPopup(
            show = expanded,
            popupPositionProvider = DefaultMenuPositionProvider,
            alignment = PopupPositionProvider.Align.End,
            popupModifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = onDismissRequest,
        ) {
            Column(
                modifier = Modifier.width(width).verticalScroll(rememberScrollState()),
                content = content,
            )
        }
    }
}

@Composable
internal fun StandardPopupItems(
    groups: List<List<AppPopupMenuItem>>,
    itemCount: Int,
    onDismissRequest: () -> Unit,
) {
    ListPopupColumn {
        var itemIndex = 0
        groups.forEachIndexed { groupIndex, group ->
            group.forEachIndexed { indexInGroup, item ->
                val currentIndex = itemIndex++
                // 分隔线并入分组首项，保证 ListPopupColumn 直接子节点数等于条目数；
                // 它的可见高度按前 8 个子节点计算，分隔线单独占位会把末尾操作挤进滚动区。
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
}

@Composable
private fun StandardPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)?,
    groups: List<List<AppPopupMenuItem>>,
    itemCount: Int,
    useWindowHost: Boolean,
) {
    val popupModifier = Modifier.semantics { testTagsAsResourceId = true }
    val content: @Composable () -> Unit = {
        StandardPopupItems(groups, itemCount, onDismissRequest)
    }

    // 普通页面复用根布局，避免创建独立窗口时消耗入场动画。对话框内仍需独立窗口。
    if (useWindowHost) {
        WindowListPopup(
            show = expanded,
            popupPositionProvider = DefaultMenuPositionProvider,
            alignment = PopupPositionProvider.Align.End,
            popupModifier = popupModifier,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    } else {
        OverlayListPopup(
            show = expanded,
            popupPositionProvider = DefaultMenuPositionProvider,
            alignment = PopupPositionProvider.Align.End,
            popupModifier = popupModifier,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    }
}

@Composable
private fun HyperOsPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)?,
    useWindowHost: Boolean,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    content: @Composable ColumnScope.() -> Unit,
) {
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val popupVisibleState = remember { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (expanded) {
            popupVisibleState.value = true
        } else if (popupVisibleState.value) {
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
                HyperOsPopupHostContent(
                    expanded = expanded,
                    onDismissRequest = onDismissRequest,
                    anchorBounds = anchorBounds,
                    backdrop = null,
                    sizing = sizing,
                    content = content,
                )
            }
        }
        return
    }

    val backdrop = LocalPopupBackdrop.current
    MiuixPopupUtils.PopupLayout(
        visible = popupVisibleState,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        enableWindowDim = false,
        enableBackHandler = false,
        renderInRootScaffold = true,
    ) {
        HyperOsPopupHostContent(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            anchorBounds = anchorBounds,
            backdrop = backdrop,
            sizing = sizing,
            content = content,
        )
    }
}

@Composable
private fun HyperOsPopupHostContent(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    backdrop: Backdrop?,
    sizing: GlassPopupSizing,
    content: @Composable ColumnScope.() -> Unit,
) {
    // GlassPopup 内部使用 animateFloatAsState(if (show) 1f else 0f)；
    // 宿主挂载首帧必须先以 false 组合，下一帧再置 true 才能触发入场展开动效。
    var animatedShow by remember { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (expanded) {
            if (!animatedShow) {
                withFrameNanos { }
            }
            animatedShow = true
        } else {
            animatedShow = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
    ) {
        GlassPopup(
            show = animatedShow,
            onDismissRequest = onDismissRequest,
            anchorBounds = anchorBounds,
            backdrop = backdrop,
            horizontalAlignment = Alignment.End,
            sizing = sizing,
            content = content,
        )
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
