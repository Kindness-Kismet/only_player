package one.only.player.feature.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val DRAGGING_TILE_SCALE = 1.05f
private const val TILE_DRAG_ANIMATION_MS = 160
private val MenuGridContentPadding = PaddingValues(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 20.dp)

// 极简悬浮岛首屏：按自定义 MENU 排序横向排列胶囊控件，点击触发平滑生长展开。
@Composable
internal fun MenuMiniIslandContent(
    menuControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    onNavigate: (MenuRoute) -> Unit,
    onDismiss: () -> Unit,
) {
    val tiles = bindings.resolve(menuControls)

    LazyRow(
        modifier = Modifier
            .fillMaxSize()
            .testTag("panel_menu_mini_island"),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = tiles,
            key = PlayerControlBinding::menuTestTag,
        ) { binding ->
            MiniIslandCapsuleButton(
                binding = binding,
                onClick = { navigateOrExecute(binding, onNavigate, onDismiss) },
            )
        }
    }
}

private fun navigateOrExecute(
    binding: PlayerControlBinding,
    onNavigate: (MenuRoute) -> Unit,
    onDismiss: () -> Unit,
) {
    when (val action = binding.action) {
        is PlayerControlAction.OpenPanel -> onNavigate(action.route)
        is PlayerControlAction.Execute -> {
            action.onExecute()
            onDismiss()
        }
    }
}

// 全部菜单网格：由副岛展开按钮触发，一屏浏览全部自定义控件；编辑模式下长按拖动实时重排。
@Composable
internal fun MenuRootContent(
    menuControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    onNavigate: (MenuRoute) -> Unit,
    onDismiss: () -> Unit,
) {
    val reorderState = LocalMenuReorderState.current
    val isReorderModeEnabled = reorderState?.isReorderModeEnabled == true
    val hapticFeedback = LocalHapticFeedback.current
    val latestMenuControls by rememberUpdatedState(menuControls)
    val latestReorderState by rememberUpdatedState(reorderState)

    // 拖动过程中先在内存即时换位，松手后再一次性写回持久化，异步落盘的延迟对界面连续性没有影响。
    var workingControls by remember { mutableStateOf(menuControls) }
    var pendingCommittedOrder by remember { mutableStateOf<List<PlayerControl>?>(null) }
    var isDraggingTile by remember { mutableStateOf(false) }

    fun commitWorkingOrderIfNeeded() {
        val activeReorderState = latestReorderState ?: return
        val baselineOrder = pendingCommittedOrder ?: latestMenuControls
        if (workingControls == baselineOrder) return
        pendingCommittedOrder = workingControls
        activeReorderState.commitOrder(workingControls)
    }

    LaunchedEffect(menuControls, isDraggingTile, pendingCommittedOrder) {
        if (isDraggingTile) return@LaunchedEffect
        val pendingOrder = pendingCommittedOrder
        if (pendingOrder != null) {
            if (menuControls == pendingOrder) {
                pendingCommittedOrder = null
            }
            return@LaunchedEffect
        }
        if (workingControls != menuControls) {
            workingControls = menuControls
        }
    }

    LaunchedEffect(isReorderModeEnabled) {
        if (!isReorderModeEnabled) {
            isDraggingTile = false
            commitWorkingOrderIfNeeded()
        }
    }

    val tiles = bindings.resolve(workingControls)
    val controlByKey = remember(bindings) {
        bindings.values.associate { it.menuTestTag to it.control }
    }
    val lazyGridState = rememberLazyGridState()
    val reorderableLazyGridState = rememberReorderableLazyGridState(
        lazyGridState = lazyGridState,
        scrollThresholdPadding = MenuGridContentPadding,
    ) { from, to ->
        val fromControl = controlByKey[from.key] ?: return@rememberReorderableLazyGridState
        val toControl = controlByKey[to.key] ?: return@rememberReorderableLazyGridState
        val updatedOrder = workingControls.moveControlTo(fromControl, toControl)
        if (updatedOrder != workingControls) {
            workingControls = updatedOrder
            hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isReorderModeEnabled,
            enter = expandVertically(animationSpec = tween(TILE_DRAG_ANIMATION_MS)) +
                fadeIn(animationSpec = tween(TILE_DRAG_ANIMATION_MS)),
            exit = shrinkVertically(animationSpec = tween(TILE_DRAG_ANIMATION_MS)) +
                fadeOut(animationSpec = tween(TILE_DRAG_ANIMATION_MS)),
        ) {
            MenuReorderHint()
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 92.dp),
                state = lazyGridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = MenuGridContentPadding,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = tiles,
                    key = PlayerControlBinding::menuTestTag,
                ) { binding ->
                    ReorderableItem(
                        state = reorderableLazyGridState,
                        key = binding.menuTestTag,
                        enabled = isReorderModeEnabled,
                    ) { isDragging ->
                        MenuTileButton(
                            binding = binding,
                            isReorderModeEnabled = isReorderModeEnabled,
                            isDragging = isDragging,
                            onClick = { navigateOrExecute(binding, onNavigate, onDismiss) },
                            onDragStarted = {
                                isDraggingTile = true
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            },
                            onDragStopped = {
                                isDraggingTile = false
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                commitWorkingOrderIfNeeded()
                            },
                        )
                    }
                }
            }
            AppVerticalScrollbar(
                state = lazyGridState,
                contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp),
                isEnabled = !isReorderModeEnabled,
            )
        }
    }
}

// 把被拖动控件移到目标控件所在位置，保留不可用控件在原序列中的相对位置。
private fun List<PlayerControl>.moveControlTo(
    fromControl: PlayerControl,
    toControl: PlayerControl,
): List<PlayerControl> {
    if (fromControl == toControl) return this
    val fromIndex = indexOf(fromControl)
    val toIndex = indexOf(toControl)
    if (fromIndex < 0 || toIndex < 0) return this
    return toMutableList().apply {
        removeAt(fromIndex)
        add(toIndex, fromControl)
    }
}

@Composable
private fun MenuReorderHint() {
    val tokens = rememberPlayerPanelTokens()
    MiuixText(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("text_menu_reorder_hint")
            .padding(start = 14.dp, top = 4.dp, end = 14.dp),
        text = stringResource(R.string.menu_reorder_hint),
        color = tokens.secondaryContentColor,
        style = MiuixTheme.textStyles.footnote1,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun MiniIslandCapsuleButton(
    binding: PlayerControlBinding,
    onClick: () -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "mini_island_press_scale",
    )
    val contentAlpha = if (binding.isEnabled) 1f else 0.4f
    Row(
        modifier = Modifier
            .testTag(binding.menuTestTag)
            .semantics { contentDescription = binding.menuTestTag }
            .height(42.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(tokens.itemColor)
            .then(
                if (tokens.itemBorderColor != Color.Transparent) {
                    Modifier.border(0.8.dp, tokens.itemBorderColor, CircleShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                enabled = binding.isEnabled,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(
            imageVector = binding.icon,
            contentDescription = null,
            tint = tokens.itemContentColor.copy(alpha = contentAlpha),
            modifier = Modifier.size(18.dp),
        )
        MiuixText(
            text = binding.label,
            color = tokens.itemContentColor.copy(alpha = contentAlpha),
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReorderableCollectionItemScope.MenuTileButton(
    binding: PlayerControlBinding,
    isReorderModeEnabled: Boolean,
    isDragging: Boolean,
    onClick: () -> Unit,
    onDragStarted: () -> Unit,
    onDragStopped: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tokens = rememberPlayerPanelTokens()
    val shape = RoundedCornerShape(tokens.tileCornerRadius)
    val contentAlpha = if (binding.isEnabled) 1f else 0.4f
    val tileScale by animateFloatAsState(
        targetValue = when {
            isDragging -> DRAGGING_TILE_SCALE
            isPressed && !isReorderModeEnabled -> 0.95f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (isDragging) TILE_DRAG_ANIMATION_MS else 110),
        label = "menu_tile_drag_scale",
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (isDragging) tokens.itemSelectedColor else tokens.itemColor,
        animationSpec = tween(durationMillis = TILE_DRAG_ANIMATION_MS),
        label = "menu_tile_background",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isDragging) {
            tokens.itemSelectedContentColor
        } else {
            tokens.itemContentColor.copy(alpha = contentAlpha)
        },
        animationSpec = tween(durationMillis = TILE_DRAG_ANIMATION_MS),
        label = "menu_tile_content",
    )
    Column(
        modifier = Modifier
            .testTag(binding.menuTestTag)
            .semantics { contentDescription = binding.menuTestTag }
            .fillMaxWidth()
            .height(84.dp)
            .longPressDraggableHandle(
                enabled = isReorderModeEnabled,
                interactionSource = interactionSource,
                onDragStarted = { onDragStarted() },
                onDragStopped = onDragStopped,
            )
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            }
            .clip(shape)
            .background(backgroundColor)
            .then(
                when {
                    isDragging -> Modifier.border(0.8.dp, tokens.itemSelectedColor, shape)
                    tokens.itemBorderColor != Color.Transparent -> Modifier.border(0.8.dp, tokens.itemBorderColor, shape)
                    else -> Modifier
                },
            )
            .then(
                if (!isReorderModeEnabled) {
                    Modifier.clickable(
                        enabled = binding.isEnabled,
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MiuixIcon(
            imageVector = binding.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.size(6.dp))
        MiuixText(
            text = binding.label,
            color = contentColor,
            style = MiuixTheme.textStyles.footnote1,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
