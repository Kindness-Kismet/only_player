package one.only.player.core.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 存在明显可滚动余量（超过视口 2%）即启用，避免静态页出现无效滚动条。
private const val SCROLLBAR_ENABLE_CONTENT_RATIO = 1.02f
private const val IDLE_HIDE_DELAY_MS = 1400L
private const val SHOW_FADE_DURATION_MS = 160
private const val HIDE_FADE_DURATION_MS = 280
private const val THUMB_MORPH_DURATION_MS = 180
private const val THUMB_MAX_HEIGHT_FRACTION = 0.40f
private const val END_SNAP_THRESHOLD = 0.999f
private const val HOLD_TO_GRAB_TIMEOUT_MS = 150L
private const val DRAG_SLOP_SCALE = 0.75f

private val ScrollbarHitWidth = 34.dp
private val ScrollbarEndMargin = 4.dp
private val ScrollbarTopInset = 8.dp
private val ScrollbarBottomInset = 10.dp
private val ThumbMinHeight = 38.dp
private val ThumbIdleWidth = 3.5.dp
private val ThumbScrollingWidth = 4.5.dp
private val ThumbDraggingWidth = 7.dp
private val TrackWidth = 7.dp
private val ThumbGrabVerticalPadding = 24.dp
private val DragGlowBlurRadius = 6.5.dp

private const val DRAG_GLOW_ALPHA_DARK = 0.42f
private const val DRAG_GLOW_ALPHA_LIGHT = 0.28f

private val CapsuleMorphEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private class ScrollbarHitLayoutState {
    var trackHeightPx: Float = 0f
    var placedTopPx: Float = 0f
    var hitHeightPx: Float = 0f
}

@Stable
private data class ScrollbarMetrics(
    val isScrollable: Boolean,
    val progress: Float,
    val thumbFraction: Float,
)

private val EmptyScrollbarMetrics = ScrollbarMetrics(
    isScrollable = false,
    progress = 0f,
    thumbFraction = 1f,
)

@Stable
private interface VerticalScrollbarAdapter {
    val isScrollInProgress: Boolean
    val metrics: ScrollbarMetrics

    suspend fun scrollToProgress(progress: Float)
}

@Composable
fun BoxScope.AppVerticalScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    isEnabled: Boolean = true,
) {
    val adapter = remember(state) { LazyListScrollbarAdapter(state) }
    AppVerticalScrollbarOverlay(
        adapter = adapter,
        modifier = modifier,
        contentPadding = contentPadding,
        isEnabled = isEnabled,
    )
}

@Composable
fun BoxScope.AppVerticalScrollbar(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    isEnabled: Boolean = true,
) {
    val adapter = remember(state) { LazyGridScrollbarAdapter(state) }
    AppVerticalScrollbarOverlay(
        adapter = adapter,
        modifier = modifier,
        contentPadding = contentPadding,
        isEnabled = isEnabled,
    )
}

@Composable
fun BoxScope.AppVerticalScrollbar(
    state: ScrollState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    isEnabled: Boolean = true,
) {
    val adapter = remember(state) { ScrollStateScrollbarAdapter(state) }
    AppVerticalScrollbarOverlay(
        adapter = adapter,
        modifier = modifier,
        contentPadding = contentPadding,
        isEnabled = isEnabled,
    )
}

// Miuix 灵动胶囊纯滚动条：静止 1.4s 自动淡出，拖拽时舒展加宽并点亮主题色微光。
@Composable
private fun BoxScope.AppVerticalScrollbarOverlay(
    adapter: VerticalScrollbarAdapter,
    modifier: Modifier,
    contentPadding: PaddingValues,
    isEnabled: Boolean,
) {
    val isScrollable by remember(adapter, isEnabled) {
        derivedStateOf { isEnabled && adapter.metrics.isScrollable }
    }
    val isScrollInProgress by remember(adapter) {
        derivedStateOf { adapter.isScrollInProgress }
    }
    var isVisible by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isScrollable, isScrollInProgress, isDragging) {
        if (!isScrollable) {
            isDragging = false
            isVisible = false
            return@LaunchedEffect
        }
        if (isScrollInProgress || isDragging) {
            isVisible = true
            return@LaunchedEffect
        }
        if (isVisible) {
            delay(IDLE_HIDE_DELAY_MS)
            isVisible = false
        }
    }

    LaunchedEffect(isDragging, adapter) {
        if (!isDragging) return@LaunchedEffect
        snapshotFlow { dragProgress }
            .conflate()
            .collect { targetProgress ->
                adapter.scrollToProgress(targetProgress)
            }
    }

    if (!isScrollable) return

    val colorScheme = MiuixTheme.colorScheme
    val isDarkTheme = colorScheme.background.luminance() < 0.5f
    val inkColor = colorScheme.onBackground
    val accentColor = colorScheme.primary

    val overlayAlpha by animateFloatAsState(
        targetValue = if (isVisible || isDragging) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isVisible || isDragging) SHOW_FADE_DURATION_MS else HIDE_FADE_DURATION_MS,
        ),
        label = "scrollbar_overlay_alpha",
    )
    val thumbWidth by animateDpAsState(
        targetValue = when {
            isDragging -> ThumbDraggingWidth
            isScrollInProgress -> ThumbScrollingWidth
            else -> ThumbIdleWidth
        },
        animationSpec = tween(durationMillis = THUMB_MORPH_DURATION_MS, easing = CapsuleMorphEasing),
        label = "scrollbar_thumb_width",
    )
    val trackAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = THUMB_MORPH_DURATION_MS, easing = CapsuleMorphEasing),
        label = "scrollbar_track_alpha",
    )
    val dragGlowAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = THUMB_MORPH_DURATION_MS, easing = CapsuleMorphEasing),
        label = "scrollbar_glow_alpha",
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            isDragging -> accentColor
            isScrollInProgress -> inkColor.copy(alpha = 0.50f)
            else -> inkColor.copy(alpha = if (isDarkTheme) 0.32f else 0.26f)
        },
        animationSpec = tween(durationMillis = THUMB_MORPH_DURATION_MS),
        label = "scrollbar_thumb_color",
    )
    val trackColor = inkColor.copy(alpha = if (isDarkTheme) 0.07f else 0.06f)

    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val minThumbHeightPx = with(density) { ThumbMinHeight.toPx() }
    val grabVerticalPaddingPx = with(density) { ThumbGrabVerticalPadding.toPx() }
    val dragGlowBlurRadiusPx = with(density) { DragGlowBlurRadius.toPx() }
    val dragGlowPaint = remember(dragGlowBlurRadiusPx) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.FILL
            maskFilter = BlurMaskFilter(dragGlowBlurRadiusPx, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val dragGlowMaxAlpha = if (isDarkTheme) DRAG_GLOW_ALPHA_DARK else DRAG_GLOW_ALPHA_LIGHT
    val latestAdapter by rememberUpdatedState(adapter)
    val canInteract = isVisible || isDragging
    val latestCanInteract by rememberUpdatedState(canInteract)
    val hitLayoutState = remember { ScrollbarHitLayoutState() }

    Box(
        modifier = modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(
                top = contentPadding.calculateTopPadding() + ScrollbarTopInset,
                bottom = contentPadding.calculateBottomPadding() + ScrollbarBottomInset,
                end = contentPadding.calculateEndPadding(layoutDirection),
            )
            .width(ScrollbarHitWidth)
            .testTag("app_vertical_scrollbar"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val effectiveOverlayAlpha = overlayAlpha
            if (effectiveOverlayAlpha <= 0.005f) return@Canvas
            val currentMetrics = adapter.metrics
            if (!currentMetrics.isScrollable) return@Canvas

            val trackHeight = size.height
            if (trackHeight <= 0f) return@Canvas
            val endMarginPx = ScrollbarEndMargin.toPx()
            val trackWidthPx = TrackWidth.toPx()
            val thumbWidthPx = thumbWidth.toPx()
            val thumbHeight = resolveThumbHeight(trackHeight, currentMetrics.thumbFraction, minThumbHeightPx)
            val maxThumbTop = (trackHeight - thumbHeight).coerceAtLeast(0f)
            val activeProgress = if (isDragging) dragProgress else currentMetrics.progress
            val thumbTop = activeProgress * maxThumbTop
            val isRtl = layoutDirection == LayoutDirection.Rtl

            if (trackAlpha > 0.005f) {
                val trackLeft = if (isRtl) endMarginPx else size.width - endMarginPx - trackWidthPx
                val trackRadius = trackWidthPx / 2f
                drawRoundRect(
                    color = trackColor.copy(alpha = trackColor.alpha * trackAlpha * effectiveOverlayAlpha),
                    topLeft = Offset(trackLeft, 0f),
                    size = Size(trackWidthPx, trackHeight),
                    cornerRadius = CornerRadius(trackRadius, trackRadius),
                )
            }

            val thumbLeft = if (isRtl) endMarginPx else size.width - endMarginPx - thumbWidthPx
            val thumbRadius = thumbWidthPx / 2f
            if (dragGlowAlpha > 0.005f) {
                // 使用原生高斯模糊绘制外发光并置于实心滑块下方，保持边缘锐利且无分层朦胧感。
                val glowColor = accentColor.copy(alpha = dragGlowMaxAlpha * dragGlowAlpha * effectiveOverlayAlpha)
                drawDragGaussianGlow(
                    paint = dragGlowPaint,
                    color = glowColor,
                    thumbLeft = thumbLeft,
                    thumbTop = thumbTop,
                    thumbWidth = thumbWidthPx,
                    thumbHeight = thumbHeight,
                    thumbRadius = thumbRadius,
                )
            }

            drawRoundRect(
                color = thumbColor.copy(alpha = thumbColor.alpha * effectiveOverlayAlpha),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbWidthPx, thumbHeight),
                cornerRadius = CornerRadius(thumbRadius, thumbRadius),
            )
        }

        // 仅在可见滑块区域挂载手势命中；不声明系统手势豁免，由系统与本地方向阈值自然区分侧边返回与垂直拖拽。
        Box(
            modifier = Modifier
                .scrollbarThumbHitLayout(
                    adapter = adapter,
                    hitLayoutState = hitLayoutState,
                    canInteract = canInteract,
                    isDragging = isDragging,
                    minThumbHeightPx = minThumbHeightPx,
                    grabVerticalPaddingPx = grabVerticalPaddingPx,
                )
                .testTag("app_vertical_scrollbar_thumb")
                .pointerInput(adapter) {
                    detectScrollbarThumbDrag(
                        canInteractProvider = { latestCanInteract },
                        adapterProvider = { latestAdapter },
                        hitLayoutState = hitLayoutState,
                        minThumbHeightPx = minThumbHeightPx,
                        hapticFeedback = hapticFeedback,
                        onDragStart = { initialProgress ->
                            dragProgress = initialProgress
                            isDragging = true
                        },
                        onDragProgress = { nextProgress ->
                            dragProgress = nextProgress
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                    )
                },
        )
    }
}

private fun Modifier.scrollbarThumbHitLayout(
    adapter: VerticalScrollbarAdapter,
    hitLayoutState: ScrollbarHitLayoutState,
    canInteract: Boolean,
    isDragging: Boolean,
    minThumbHeightPx: Float,
    grabVerticalPaddingPx: Float,
): Modifier = layout { measurable, constraints ->
    val trackHeight = constraints.maxHeight.toFloat()
    hitLayoutState.trackHeightPx = trackHeight
    val isActive = canInteract && trackHeight > 0f
    val currentMetrics = if (isActive) adapter.metrics else EmptyScrollbarMetrics
    if (!isActive || !currentMetrics.isScrollable) {
        if (!isDragging) {
            hitLayoutState.placedTopPx = 0f
            hitLayoutState.hitHeightPx = 0f
        }
        val placeable = measurable.measure(Constraints.fixed(0, 0))
        return@layout layout(0, 0) {
            placeable.placeRelative(0, 0)
        }
    }

    // 拖拽期间固定命中框位置，避免节点随手指移动造成局部坐标偏移。
    if (!isDragging || hitLayoutState.hitHeightPx <= 0f) {
        val thumbHeight = resolveThumbHeight(
            trackHeight = trackHeight,
            thumbFraction = currentMetrics.thumbFraction,
            minThumbHeightPx = minThumbHeightPx,
        )
        val maxThumbTop = (trackHeight - thumbHeight).coerceAtLeast(0f)
        val thumbTop = currentMetrics.progress * maxThumbTop
        val hitTop = (thumbTop - grabVerticalPaddingPx).coerceAtLeast(0f)
        val hitBottom = (thumbTop + thumbHeight + grabVerticalPaddingPx).coerceAtMost(trackHeight)
        hitLayoutState.placedTopPx = hitTop
        hitLayoutState.hitHeightPx = (hitBottom - hitTop).coerceAtLeast(1f)
    }

    val widthPx = constraints.maxWidth.coerceAtLeast(0)
    val heightPx = hitLayoutState.hitHeightPx.roundToInt().coerceIn(0, constraints.maxHeight)
    val topPx = hitLayoutState.placedTopPx.roundToInt()
        .coerceIn(0, (constraints.maxHeight - heightPx).coerceAtLeast(0))
    hitLayoutState.placedTopPx = topPx.toFloat()
    val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
    layout(widthPx, constraints.maxHeight) {
        placeable.placeRelative(0, topPx)
    }
}

private suspend fun PointerInputScope.detectScrollbarThumbDrag(
    canInteractProvider: () -> Boolean,
    adapterProvider: () -> VerticalScrollbarAdapter,
    hitLayoutState: ScrollbarHitLayoutState,
    minThumbHeightPx: Float,
    hapticFeedback: HapticFeedback,
    onDragStart: (Float) -> Unit,
    onDragProgress: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val dragSlopPx = viewConfiguration.touchSlop * DRAG_SLOP_SCALE
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!canInteractProvider()) return@awaitEachGesture
        if (hitLayoutState.trackHeightPx <= 0f) return@awaitEachGesture
        if (!adapterProvider().metrics.isScrollable) return@awaitEachGesture

        val downYInTrack = hitLayoutState.placedTopPx + down.position.y
        val confirmedYInTrack = awaitScrollbarDragStartY(
            pointerId = down.id,
            downPositionX = down.position.x,
            downYInTrack = downYInTrack,
            hitLayoutState = hitLayoutState,
            dragSlopPx = dragSlopPx,
        ) ?: return@awaitEachGesture

        if (!canInteractProvider()) return@awaitEachGesture
        val trackHeight = hitLayoutState.trackHeightPx
        if (trackHeight <= 0f) return@awaitEachGesture
        val currentMetrics = adapterProvider().metrics
        if (!currentMetrics.isScrollable) return@awaitEachGesture

        val thumbHeight = resolveThumbHeight(
            trackHeight = trackHeight,
            thumbFraction = currentMetrics.thumbFraction,
            minThumbHeightPx = minThumbHeightPx,
        )
        val maxThumbTop = (trackHeight - thumbHeight).coerceAtLeast(1f)
        val currentThumbTop = currentMetrics.progress * maxThumbTop
        val grabOffsetY = (downYInTrack - currentThumbTop).coerceIn(0f, thumbHeight)
        val initialTop = (confirmedYInTrack - grabOffsetY).coerceIn(0f, maxThumbTop)
        onDragStart((initialTop / maxThumbTop).coerceIn(0f, 1f))
        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)

        var isNormalRelease = false
        try {
            isNormalRelease = trackThumbDragPointer(
                pointerId = down.id,
                hitLayoutState = hitLayoutState,
                grabOffsetY = grabOffsetY,
                maxThumbTop = maxThumbTop,
                onDragProgress = onDragProgress,
            )
        } finally {
            onDragEnd()
            if (isNormalRelease) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitScrollbarDragStartY(
    pointerId: PointerId,
    downPositionX: Float,
    downYInTrack: Float,
    hitLayoutState: ScrollbarHitLayoutState,
    dragSlopPx: Float,
): Float? {
    // 仅在确认垂直拖动或按住停顿后进入拖拽，避免拦截系统侧边返回手势或触发误震动。
    var latestYInTrack = downYInTrack
    var isRejected = false
    withTimeoutOrNull(HOLD_TO_GRAB_TIMEOUT_MS) {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId }
            if (change == null || !change.pressed || change.isConsumed) {
                isRejected = true
                return@withTimeoutOrNull
            }
            latestYInTrack = hitLayoutState.placedTopPx + change.position.y
            val absDx = abs(change.position.x - downPositionX)
            val absDy = abs(latestYInTrack - downYInTrack)
            if (absDx >= dragSlopPx && absDx > absDy) {
                isRejected = true
                return@withTimeoutOrNull
            }
            if (absDy >= dragSlopPx && absDy >= absDx) {
                change.consume()
                return@withTimeoutOrNull
            }
        }
    }
    return if (isRejected) null else latestYInTrack
}

private suspend fun AwaitPointerEventScope.trackThumbDragPointer(
    pointerId: PointerId,
    hitLayoutState: ScrollbarHitLayoutState,
    grabOffsetY: Float,
    maxThumbTop: Float,
    onDragProgress: (Float) -> Unit,
): Boolean {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId }
            ?: event.changes.firstOrNull()
            ?: return false
        if (!change.pressed) {
            val isNormalRelease = !change.isConsumed
            change.consume()
            return isNormalRelease
        }
        change.consume()
        val pointerYInTrack = hitLayoutState.placedTopPx + change.position.y
        val nextTop = (pointerYInTrack - grabOffsetY).coerceIn(0f, maxThumbTop)
        onDragProgress((nextTop / maxThumbTop).coerceIn(0f, 1f))
    }
}

private fun DrawScope.drawDragGaussianGlow(
    paint: AndroidPaint,
    color: Color,
    thumbLeft: Float,
    thumbTop: Float,
    thumbWidth: Float,
    thumbHeight: Float,
    thumbRadius: Float,
) {
    paint.color = color.toArgb()
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRoundRect(
            thumbLeft,
            thumbTop,
            thumbLeft + thumbWidth,
            thumbTop + thumbHeight,
            thumbRadius,
            thumbRadius,
            paint,
        )
    }
}

private fun resolveThumbHeight(
    trackHeight: Float,
    thumbFraction: Float,
    minThumbHeightPx: Float,
): Float {
    val maxThumbHeight = (trackHeight * THUMB_MAX_HEIGHT_FRACTION).coerceAtLeast(minThumbHeightPx.coerceAtMost(trackHeight))
    return (trackHeight * thumbFraction).coerceIn(minThumbHeightPx.coerceAtMost(trackHeight), maxThumbHeight)
}

@Stable
private class ScrollStateScrollbarAdapter(
    private val state: ScrollState,
) : VerticalScrollbarAdapter {
    override val isScrollInProgress: Boolean
        get() = state.isScrollInProgress

    override val metrics: ScrollbarMetrics
        get() {
            val maxScroll = state.maxValue
            val viewport = state.viewportSize
            if (maxScroll <= 0 || viewport <= 0 || maxScroll == Int.MAX_VALUE) {
                return EmptyScrollbarMetrics
            }
            val totalContentHeight = viewport.toFloat() + maxScroll.toFloat()
            if (totalContentHeight < viewport * SCROLLBAR_ENABLE_CONTENT_RATIO) {
                return EmptyScrollbarMetrics
            }
            return ScrollbarMetrics(
                isScrollable = true,
                progress = (state.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f),
                thumbFraction = (viewport.toFloat() / totalContentHeight).coerceIn(0f, 1f),
            )
        }

    override suspend fun scrollToProgress(progress: Float) {
        val maxScroll = state.maxValue
        if (maxScroll <= 0 || maxScroll == Int.MAX_VALUE) return
        state.scrollTo((progress.coerceIn(0f, 1f) * maxScroll).roundToInt())
    }
}

@Stable
private class LazyListScrollbarAdapter(
    private val state: LazyListState,
) : VerticalScrollbarAdapter {
    override val isScrollInProgress: Boolean
        get() = state.isScrollInProgress

    override val metrics: ScrollbarMetrics
        get() {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo
            if (totalItems <= 0 || visibleItems.isEmpty()) return EmptyScrollbarMetrics
            if (!state.canScrollForward && !state.canScrollBackward) return EmptyScrollbarMetrics

            val viewportHeight = (
                layoutInfo.viewportSize.height -
                    layoutInfo.beforeContentPadding -
                    layoutInfo.afterContentPadding
                ).coerceAtLeast(1)
            val spacing = layoutInfo.mainAxisItemSpacing
            val averageItemSize = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
            val itemStride = (averageItemSize + spacing).coerceAtLeast(1f)
            val estimatedContentHeight = (totalItems * itemStride - spacing).coerceAtLeast(viewportHeight.toFloat())
            if (estimatedContentHeight < viewportHeight * SCROLLBAR_ENABLE_CONTENT_RATIO) {
                return EmptyScrollbarMetrics
            }

            val visibleItemSpan = visibleItems.visibleSpanInViewport(viewportHeight, spacing)
            val maxScrollItems = (totalItems - visibleItemSpan).coerceAtLeast(0f)
            if (maxScrollItems <= 0f) return EmptyScrollbarMetrics

            val anchorItem = visibleItems.firstOrNull { it.offset + it.size > 0 } ?: visibleItems.first()
            val anchorStride = (anchorItem.size + spacing).coerceAtLeast(1).toFloat()
            val scrolledIntoAnchor = (-anchorItem.offset).coerceIn(-spacing, anchorItem.size).toFloat()
            val currentItemPosition = (anchorItem.index + scrolledIntoAnchor / anchorStride).coerceAtLeast(0f)

            val progress = when {
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> 1f
                else -> (currentItemPosition / maxScrollItems).coerceIn(0f, 1f)
            }
            return ScrollbarMetrics(
                isScrollable = true,
                progress = progress,
                thumbFraction = (viewportHeight.toFloat() / estimatedContentHeight).coerceIn(0f, 1f),
            )
        }

    override suspend fun scrollToProgress(progress: Float) {
        val layoutInfo = state.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        val visibleItems = layoutInfo.visibleItemsInfo
        if (totalItems <= 0 || visibleItems.isEmpty()) return

        val clamped = progress.coerceIn(0f, 1f)
        val viewportHeight = (
            layoutInfo.viewportSize.height -
                layoutInfo.beforeContentPadding -
                layoutInfo.afterContentPadding
            ).coerceAtLeast(1)
        val spacing = layoutInfo.mainAxisItemSpacing
        val averageItemSize = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
        val itemStride = (averageItemSize + spacing).coerceAtLeast(1f)
        if (clamped >= END_SNAP_THRESHOLD && totalItems > 1) {
            val tailOffset = maxOf(averageItemSize.roundToInt(), visibleItems.last().size).coerceAtLeast(0)
            state.scrollToItem(totalItems - 1, tailOffset)
            return
        }

        val visibleItemSpan = visibleItems.visibleSpanInViewport(viewportHeight, spacing)
        val maxScrollItems = (totalItems - visibleItemSpan).coerceAtLeast(0f)
        val targetItemFloat = clamped * maxScrollItems
        val targetIndex = targetItemFloat.toInt().coerceIn(0, totalItems - 1)
        val targetOffsetPx = ((targetItemFloat - targetIndex) * itemStride).roundToInt().coerceAtLeast(0)
        state.scrollToItem(targetIndex, targetOffsetPx)
    }

    private fun List<LazyListItemInfo>.visibleSpanInViewport(
        viewportHeight: Int,
        spacing: Int,
    ): Float {
        var span = 0f
        for (item in this) {
            val clippedTop = item.offset.coerceAtLeast(0)
            val clippedBottom = (item.offset + item.size).coerceAtMost(viewportHeight)
            val visiblePx = (clippedBottom - clippedTop).coerceAtLeast(0)
            val stride = (item.size + spacing).coerceAtLeast(1)
            span += visiblePx.toFloat() / stride.toFloat()
        }
        return span
    }
}

private data class VisibleGridRow(
    val firstIndex: Int,
    val spanCount: Int,
    val top: Int,
    val height: Int,
)

@Stable
private class LazyGridScrollbarAdapter(
    private val state: LazyGridState,
) : VerticalScrollbarAdapter {
    override val isScrollInProgress: Boolean
        get() = state.isScrollInProgress

    override val metrics: ScrollbarMetrics
        get() {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo
            if (totalItems <= 0 || visibleItems.isEmpty()) return EmptyScrollbarMetrics
            if (!state.canScrollForward && !state.canScrollBackward) return EmptyScrollbarMetrics

            val viewportHeight = (
                layoutInfo.viewportSize.height -
                    layoutInfo.beforeContentPadding -
                    layoutInfo.afterContentPadding
                ).coerceAtLeast(1)
            val spacing = layoutInfo.mainAxisItemSpacing
            val visibleRows = collectVisibleRows(visibleItems)
            if (visibleRows.isEmpty()) return EmptyScrollbarMetrics

            val averageItemsPerRow = visibleRows.sumOf { it.spanCount }.toFloat() / visibleRows.size
            val averageRowStride = visibleRows.sumOf { it.height + spacing }.toFloat() / visibleRows.size
            val estimatedRows = totalItems / averageItemsPerRow.coerceAtLeast(1f)
            val estimatedContentHeight = (estimatedRows * averageRowStride - spacing).coerceAtLeast(viewportHeight.toFloat())
            if (estimatedContentHeight < viewportHeight * SCROLLBAR_ENABLE_CONTENT_RATIO) {
                return EmptyScrollbarMetrics
            }

            val visibleItemSpan = visibleRows.visibleSpanInViewport(viewportHeight, spacing)
            val maxScrollItems = (totalItems - visibleItemSpan).coerceAtLeast(0f)
            if (maxScrollItems <= 0f) return EmptyScrollbarMetrics

            val anchorRow = visibleRows.firstOrNull { it.top + it.height > 0 } ?: visibleRows.first()
            val anchorStride = (anchorRow.height + spacing).coerceAtLeast(1).toFloat()
            val scrolledIntoRow = (-anchorRow.top).coerceIn(-spacing, anchorRow.height).toFloat()
            val currentItemPosition = (
                anchorRow.firstIndex + (scrolledIntoRow / anchorStride) * anchorRow.spanCount
                ).coerceAtLeast(0f)

            val progress = when {
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> 1f
                else -> (currentItemPosition / maxScrollItems).coerceIn(0f, 1f)
            }
            return ScrollbarMetrics(
                isScrollable = true,
                progress = progress,
                thumbFraction = (viewportHeight.toFloat() / estimatedContentHeight).coerceIn(0f, 1f),
            )
        }

    override suspend fun scrollToProgress(progress: Float) {
        val layoutInfo = state.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        val visibleItems = layoutInfo.visibleItemsInfo
        if (totalItems <= 0 || visibleItems.isEmpty()) return

        val clamped = progress.coerceIn(0f, 1f)
        val viewportHeight = (
            layoutInfo.viewportSize.height -
                layoutInfo.beforeContentPadding -
                layoutInfo.afterContentPadding
            ).coerceAtLeast(1)
        val spacing = layoutInfo.mainAxisItemSpacing
        val visibleRows = collectVisibleRows(visibleItems)
        if (visibleRows.isEmpty()) return

        val averageRowStride = visibleRows.sumOf { it.height + spacing }.toFloat() / visibleRows.size
        if (clamped >= END_SNAP_THRESHOLD && totalItems > 1) {
            val tailOffset = maxOf(averageRowStride.roundToInt(), visibleRows.last().height).coerceAtLeast(0)
            state.scrollToItem(totalItems - 1, tailOffset)
            return
        }

        val visibleItemSpan = visibleRows.visibleSpanInViewport(viewportHeight, spacing)
        val maxScrollItems = (totalItems - visibleItemSpan).coerceAtLeast(0f)
        val targetItemFloat = clamped * maxScrollItems
        // 按主列数对齐行首索引并映射行内像素偏移，避免多列网格拖行内索引回跳。
        val dominantColumns = visibleRows.maxOf { it.spanCount }.coerceAtLeast(1)
        val targetRowFloat = targetItemFloat / dominantColumns
        val snappedRow = floor(targetRowFloat).toInt().coerceAtLeast(0)
        val snappedIndex = (snappedRow * dominantColumns).coerceIn(0, totalItems - 1)
        val rowOffsetPx = ((targetRowFloat - snappedRow) * averageRowStride).roundToInt().coerceAtLeast(0)
        state.scrollToItem(snappedIndex, rowOffsetPx)
    }

    private fun collectVisibleRows(
        visibleItems: List<LazyGridItemInfo>,
    ): List<VisibleGridRow> {
        val grouped = LinkedHashMap<Int, VisibleGridRow>()
        for (item in visibleItems) {
            val rowKey = item.row
            val existing = grouped[rowKey]
            if (existing == null) {
                grouped[rowKey] = VisibleGridRow(
                    firstIndex = item.index,
                    spanCount = 1,
                    top = item.offset.y,
                    height = item.size.height,
                )
            } else {
                grouped[rowKey] = existing.copy(
                    firstIndex = minOf(existing.firstIndex, item.index),
                    spanCount = existing.spanCount + 1,
                    top = minOf(existing.top, item.offset.y),
                    height = maxOf(existing.height, item.size.height),
                )
            }
        }
        return grouped.values.toList()
    }

    private fun List<VisibleGridRow>.visibleSpanInViewport(
        viewportHeight: Int,
        spacing: Int,
    ): Float {
        var span = 0f
        for (row in this) {
            val clippedTop = row.top.coerceAtLeast(0)
            val clippedBottom = (row.top + row.height).coerceAtMost(viewportHeight)
            val visiblePx = (clippedBottom - clippedTop).coerceAtLeast(0)
            val stride = (row.height + spacing).coerceAtLeast(1)
            span += (visiblePx.toFloat() / stride.toFloat()) * row.spanCount
        }
        return span
    }
}
