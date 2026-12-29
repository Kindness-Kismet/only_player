package one.only.player.feature.videopicker.screens.profile

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex

@Stable
internal class DragReorderState<T : Any>(
    initialItems: List<T>,
    private var onCommit: (List<T>) -> Unit,
) {
    var workingItems by mutableStateOf(initialItems)
        private set

    var draggedKey by mutableStateOf<T?>(null)
        private set

    private var containerTopLeft = Offset.Zero
    private var dragStartCenter = Offset.Zero
    private var dragDelta by mutableStateOf(Offset.Zero)
    private var hasOrderChanged = false
    private var lastSwappedAtMs = 0L
    private var lastSyncedItems = initialItems
    private var pendingCommittedItems: List<T>? = null
    private val slotBounds = mutableStateMapOf<T, Rect>()

    val isDragging: Boolean
        get() = draggedKey != null

    fun updateCommit(callback: (List<T>) -> Unit) {
        onCommit = callback
    }

    fun syncItems(items: List<T>) {
        if (isDragging) return
        // 等待 DataStore 回传本次提交的新顺序时，避免短暂回弹到旧顺序。
        if (pendingCommittedItems != null && items == lastSyncedItems) return
        pendingCommittedItems = null
        lastSyncedItems = items
        workingItems = items
        val valid = items.toSet()
        slotBounds.keys.filterNot(valid::contains).forEach(slotBounds::remove)
    }

    fun updateContainerOrigin(origin: Offset) {
        containerTopLeft = origin
    }

    fun updateSlotBounds(
        key: T,
        rootPosition: Offset,
        size: androidx.compose.ui.unit.IntSize,
    ) {
        slotBounds[key] = Rect(
            offset = rootPosition - containerTopLeft,
            size = size.toSize(),
        )
    }

    fun startDrag(key: T, haptic: HapticFeedback) {
        val bounds = slotBounds[key] ?: return
        draggedKey = key
        dragStartCenter = bounds.center
        dragDelta = Offset.Zero
        hasOrderChanged = false
        lastSwappedAtMs = 0L
        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }

    fun onDrag(
        dragAmount: Offset,
        uptimeMillis: Long,
        haptic: HapticFeedback,
    ) {
        val currentKey = draggedKey ?: return
        dragDelta += dragAmount
        if (uptimeMillis - lastSwappedAtMs < SWAP_COOLDOWN_MS) return

        val pointerCenter = dragStartCenter + dragDelta
        val targetKey = workingItems.firstOrNull { candidate ->
            candidate != currentKey && slotBounds[candidate]?.contains(pointerCenter) == true
        } ?: return

        val fromIndex = workingItems.indexOf(currentKey)
        val toIndex = workingItems.indexOf(targetKey)
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return

        workingItems = workingItems.toMutableList().apply {
            add(toIndex, removeAt(fromIndex))
        }
        hasOrderChanged = true
        lastSwappedAtMs = uptimeMillis
        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    fun finishDrag(haptic: HapticFeedback) {
        if (draggedKey == null) return
        val committed = workingItems
        val shouldCommit = hasOrderChanged
        draggedKey = null
        dragDelta = Offset.Zero
        hasOrderChanged = false
        haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
        if (shouldCommit) {
            pendingCommittedItems = committed
            onCommit(committed)
        }
    }

    fun translationFor(key: T): Offset {
        if (draggedKey != key) return Offset.Zero
        val currentBounds = slotBounds[key] ?: return dragDelta
        // 换位后以新槽位中心补偿偏移，确保图标始终紧跟手指不跳变。
        return (dragStartCenter + dragDelta) - currentBounds.center
    }

    private companion object {
        const val SWAP_COOLDOWN_MS = 90L
    }
}

@Composable
internal fun <T : Any> rememberDragReorderState(
    items: List<T>,
    onCommit: (List<T>) -> Unit,
): DragReorderState<T> {
    val state = remember { DragReorderState(items, onCommit) }
    state.updateCommit(onCommit)
    LaunchedEffect(items, state.isDragging) {
        state.syncItems(items)
    }
    return state
}

internal fun <T : Any> Modifier.dragReorderContainer(state: DragReorderState<T>): Modifier = onGloballyPositioned { coords ->
    state.updateContainerOrigin(coords.positionInRoot())
}

@Composable
internal fun <T : Any> Modifier.dragReorderItem(
    state: DragReorderState<T>,
    key: T,
    enabled: Boolean,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val latestState by rememberUpdatedState(state)
    val latestHaptic by rememberUpdatedState(haptic)
    val isDragging = state.draggedKey == key
    val translation = state.translationFor(key)

    return this
        .zIndex(if (isDragging) 1f else 0f)
        .onGloballyPositioned { coords ->
            latestState.updateSlotBounds(key, coords.positionInRoot(), coords.size)
        }
        .graphicsLayer {
            translationX = translation.x
            translationY = translation.y
            val scale = if (isDragging) DRAG_ACTIVE_SCALE else 1f
            scaleX = scale
            scaleY = scale
            alpha = if (isDragging) DRAG_ACTIVE_ALPHA else 1f
        }
        .pointerInput(key, enabled) {
            if (!enabled) return@pointerInput
            detectDragGestures(
                onDragStart = { latestState.startDrag(key, latestHaptic) },
                onDragEnd = { latestState.finishDrag(latestHaptic) },
                onDragCancel = { latestState.finishDrag(latestHaptic) },
                onDrag = { change, dragAmount ->
                    change.consume()
                    latestState.onDrag(dragAmount, change.uptimeMillis, latestHaptic)
                },
            )
        }
}

private const val DRAG_ACTIVE_SCALE = 1.07f
private const val DRAG_ACTIVE_ALPHA = 0.94f
