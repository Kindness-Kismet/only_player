package one.only.player.feature.videopicker.screens.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

@Stable
internal class DragReorderState<T : Any>(
    initialItems: List<T>,
    private var onCommit: (List<T>) -> Unit,
) {
    var workingItems by mutableStateOf(initialItems)
        private set

    var draggedKey by mutableStateOf<T?>(null)
        private set

    private var dragStartCenter = Offset.Zero
    private var dragDelta by mutableStateOf(Offset.Zero)
    private var hasOrderChanged = false
    private var lastSwappedAtMs = 0L
    private var lastSyncedItems = initialItems
    private var pendingCommittedItems: List<T>? = null
    private val slotBounds = mutableStateMapOf<T, Rect>()
    private val pendingReleases = mutableStateMapOf<T, ReleaseRequest>()
    private var nextReleaseSeq = 0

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
        pendingReleases.keys.filterNot(valid::contains).forEach(pendingReleases::remove)
    }

    fun updateSlotBounds(key: T, bounds: Rect): Offset? {
        val previousCenter = slotBounds[key]?.center
        slotBounds[key] = bounds
        if (draggedKey == key || previousCenter == null) return null
        val delta = previousCenter - bounds.center
        return if (delta.getDistance() > MIN_DISPLACEMENT_PX) delta else null
    }

    fun startDrag(key: T, haptic: HapticFeedback) {
        val bounds = slotBounds[key] ?: return
        pendingReleases.remove(key)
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
        val currentKey = draggedKey ?: return
        val dropOffset = translationFor(currentKey)
        val committed = workingItems
        val shouldCommit = hasOrderChanged
        // 同步缓存松手瞬间的偏移，避免动画启动前出现一帧回跳。
        if (dropOffset.getDistance() > MIN_DISPLACEMENT_PX) {
            pendingReleases[currentKey] = ReleaseRequest(
                seq = nextReleaseSeq++,
                offset = dropOffset,
            )
        }
        draggedKey = null
        dragDelta = Offset.Zero
        hasOrderChanged = false
        haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
        if (shouldCommit) {
            pendingCommittedItems = committed
            onCommit(committed)
        }
    }

    fun clearReleaseIfMatching(key: T, seq: Int) {
        if (pendingReleases[key]?.seq == seq) {
            pendingReleases.remove(key)
        }
    }

    fun peekRelease(key: T): ReleaseRequest? = pendingReleases[key]

    fun translationFor(key: T): Offset {
        if (draggedKey != key) return Offset.Zero
        val currentBounds = slotBounds[key] ?: return dragDelta
        // 换位后以新槽位中心补偿偏移，确保图标始终紧跟手指不跳变。
        return (dragStartCenter + dragDelta) - currentBounds.center
    }

    private companion object {
        const val SWAP_COOLDOWN_MS = 90L
        const val MIN_DISPLACEMENT_PX = 0.5f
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

@Composable
internal fun <T : Any> Modifier.dragReorderItem(
    state: DragReorderState<T>,
    key: T,
    enabled: Boolean,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestState by rememberUpdatedState(state)
    val latestHaptic by rememberUpdatedState(haptic)
    val slotOffset = remember(key) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var appliedReleaseSeq by remember(key) { mutableIntStateOf(-1) }
    val isDragging = state.draggedKey == key
    val pendingRelease = state.peekRelease(key)

    LaunchedEffect(pendingRelease?.seq) {
        val release = pendingRelease ?: return@LaunchedEffect
        if (appliedReleaseSeq == release.seq) return@LaunchedEffect
        slotOffset.snapTo(release.offset)
        appliedReleaseSeq = release.seq
        try {
            slotOffset.animateTo(Offset.Zero, DROP_SETTLE_SPRING)
        } finally {
            latestState.clearReleaseIfMatching(key, release.seq)
        }
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) DRAG_ACTIVE_SCALE else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "drag_scale",
    )

    val translation = when {
        isDragging -> state.translationFor(key)
        pendingRelease != null && appliedReleaseSeq != pendingRelease.seq -> pendingRelease.offset
        else -> slotOffset.value
    }

    return this
        .zIndex(if (isDragging) 1f else 0f)
        .onGloballyPositioned { coords ->
            val displacement = latestState.updateSlotBounds(key, coords.boundsInParent())
                ?: return@onGloballyPositioned
            val compensated = displacement + slotOffset.value
            scope.launch {
                slotOffset.snapTo(compensated)
                slotOffset.animateTo(Offset.Zero, SLOT_MOVE_SPRING)
            }
        }
        .graphicsLayer {
            translationX = translation.x
            translationY = translation.y
            scaleX = dragScale
            scaleY = dragScale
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

internal data class ReleaseRequest(
    val seq: Int,
    val offset: Offset,
)

private const val DRAG_ACTIVE_SCALE = 1.08f

private val SLOT_MOVE_SPRING = spring<Offset>(
    dampingRatio = 0.82f,
    stiffness = Spring.StiffnessMediumLow,
)

private val DROP_SETTLE_SPRING = spring<Offset>(
    dampingRatio = 0.78f,
    stiffness = Spring.StiffnessMedium,
)
