package one.only.player.core.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.glass.GlassDropdownDefaults
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PopupProgressVisibilityThreshold = 0.0015f
private val PopupFallbackShadowElevation = 12.dp

private class PopupFrameState(
    var rect: Rect = Rect.Zero,
    var cornerRadius: Dp = GlassPopupDefaults.CornerRadius,
)

private class PopupPlacementResult(
    val rect: Rect,
    val alignTop: Boolean,
)

// 复用 c001apk（Miuix GlassDropdownPopup）的弧线弹出动画，用于默认样式的单选设置行菜单。
@Composable
internal fun ArcMotionPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    modifier: Modifier = Modifier,
    minWidth: Dp = GlassPopupDefaults.MinWidth,
    maxWidth: Dp = GlassPopupDefaults.MaxWidth,
    maxHeight: Dp = GlassPopupDefaults.MaxHeight,
    safeMargin: Dp = GlassPopupDefaults.SafeMargin,
    cornerRadius: Dp = GlassDropdownDefaults.CornerRadius,
    containerColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    contentPadding: PaddingValues = PaddingValues(vertical = GlassPopupDefaults.ContentPaddingVertical),
    handleBack: Boolean = true,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visibility = remember { MutableTransitionState(false) }
    LaunchedEffect(show) {
        visibility.targetState = show
    }
    val transition = rememberTransition(visibility, label = "arcMotionPopup")
    val sizeProgress = transition.animateFloat(
        transitionSpec = {
            val base = GlassMotion.arcBounds<Float>(targetState)
            spring(base.dampingRatio, base.stiffness, PopupProgressVisibilityThreshold)
        },
        label = "arcPopupSize",
    ) { if (it) 1f else 0f }
    val positionProgress = transition.animateFloat(
        transitionSpec = {
            val base = GlassMotion.arcPosition<Float>(targetState)
            spring(base.dampingRatio, base.stiffness, PopupProgressVisibilityThreshold)
        },
        label = "arcPopupPosition",
    ) { if (it) 1f else 0f }
    val fadeProgress = transition.animateFloat(
        transitionSpec = { GlassMotion.arcFade(targetState) },
        label = "arcPopupFade",
    ) { if (it) 1f else 0f }
    val sharpnessProgress = transition.animateFloat(
        transitionSpec = { GlassMotion.arcBlur(targetState) },
        label = "arcPopupBlur",
    ) { if (it) 1f else 0f }

    val active by remember(visibility) {
        derivedStateOf { visibility.targetState || !visibility.isIdle }
    }
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    LaunchedEffect(active, show) {
        if (!active && !show) {
            currentOnDismissFinished?.invoke()
        }
    }
    if (!active) return

    val layoutDirection = LocalLayoutDirection.current
    val startCorner = GlassDropdownDefaults.StartCornerRadius
    AnimatedPopupSurface(
        show = show,
        onDismissRequest = onDismissRequest,
        minWidth = minWidth,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        safeMargin = safeMargin,
        containerColor = containerColor,
        contentPadding = contentPadding,
        handleBack = handleBack,
        modifier = modifier,
        panelLayer = {
            val geometry = sizeProgress.value.coerceAtLeast(0f)
            alpha = if (show && geometry <= GlassMotion.ARC_VISIBLE_FRACTION) 0f else fadeProgress.value
            val blur = (1f - sharpnessProgress.value) * GlassMotion.ARC_EXIT_BLUR_DP * density
            renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
        },
        computeFrame = { end, windowBounds, marginPx ->
            computeArcFrame(
                anchor = anchorBounds,
                end = end,
                window = windowBounds,
                margin = marginPx,
                sizeFraction = sizeProgress.value,
                positionFraction = positionProgress.value,
                startRadius = startCorner,
                endRadius = cornerRadius,
                layoutDirection = layoutDirection,
            )
        },
        contentLayer = {
            val fraction = GlassMotion.ARC_START_WIDTH + (1f - GlassMotion.ARC_START_WIDTH) * sizeProgress.value
            val scale = fraction.coerceAtLeast(0f)
            scaleX = scale
            scaleY = scale
        },
        content = content,
    )
}

// 复用 c001apk（Miuix GlassPopup）的边缘展开动画，用于默认样式的普通弹出菜单与面板。
@Composable
internal fun MorphMotionPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    modifier: Modifier = Modifier,
    minWidth: Dp = GlassPopupDefaults.MinWidth,
    maxWidth: Dp = GlassPopupDefaults.MaxWidth,
    maxHeight: Dp = GlassPopupDefaults.MaxHeight,
    safeMargin: Dp = GlassPopupDefaults.SafeMargin,
    cornerRadius: Dp = GlassPopupDefaults.CornerRadius,
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
    containerColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    contentPadding: PaddingValues = PaddingValues(vertical = GlassPopupDefaults.ContentPaddingVertical),
    handleBack: Boolean = true,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 首帧先以 false 挂载，下一帧再置 true，确保 animateFloatAsState 完整播放入场形变。
    var animatedShow by remember { mutableStateOf(false) }
    var hasOpened by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            hasOpened = true
            if (!animatedShow) withFrameNanos { }
            animatedShow = true
        } else {
            animatedShow = false
        }
    }
    val progress = animateFloatAsState(
        targetValue = if (animatedShow) 1f else 0f,
        animationSpec = GlassMotion.popupMorph(),
        label = "morphPopupBounds",
    )
    val fade = animateFloatAsState(
        targetValue = if (animatedShow) 1f else 0f,
        animationSpec = GlassMotion.popupMorphFade(animatedShow),
        label = "morphPopupFade",
    )
    val sharpness = animateFloatAsState(
        targetValue = if (animatedShow) 1f else 0f,
        animationSpec = GlassMotion.popupMorphBlur(),
        label = "morphPopupBlur",
    )
    val active by remember(show, animatedShow, progress) {
        derivedStateOf { show || animatedShow || progress.value > 0.001f }
    }
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    LaunchedEffect(hasOpened, active, show) {
        if (hasOpened && !active && !show) {
            currentOnDismissFinished?.invoke()
        }
    }
    if (!active) return

    val layoutDirection = LocalLayoutDirection.current
    val startCorner = GlassMotion.POPUP_START_CORNER_DP.dp
    AnimatedPopupSurface(
        show = show,
        onDismissRequest = onDismissRequest,
        minWidth = minWidth,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        safeMargin = safeMargin,
        containerColor = containerColor,
        contentPadding = contentPadding,
        handleBack = handleBack,
        modifier = modifier,
        panelLayer = {},
        computeFrame = { end, windowBounds, marginPx ->
            val placement = placeMenuBesideAnchor(anchorBounds, end, marginPx, windowBounds, layoutDirection, horizontalAlignment)
            computeMorphFrame(
                anchor = anchorBounds,
                placement = placement,
                end = end,
                progress = progress.value,
                startRadius = startCorner,
                endRadius = cornerRadius,
                layoutDirection = layoutDirection,
                horizontalAlignment = horizontalAlignment,
            )
        },
        contentLayer = {
            val t = progress.value.coerceAtLeast(0f)
            val scale = GlassMotion.POPUP_START_WIDTH + (1f - GlassMotion.POPUP_START_WIDTH) * t
            scaleX = scale
            scaleY = scale
            val blur = (1f - sharpness.value) * GlassMotion.POPUP_MORPH_BLUR_PX
            renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
            alpha = fade.value
        },
        content = content,
    )
}

@Composable
private fun AnimatedPopupSurface(
    show: Boolean,
    onDismissRequest: () -> Unit,
    minWidth: Dp,
    maxWidth: Dp,
    maxHeight: Dp,
    safeMargin: Dp,
    containerColor: Color,
    contentPadding: PaddingValues,
    handleBack: Boolean,
    modifier: Modifier,
    panelLayer: GraphicsLayerScope.() -> Unit,
    computeFrame: (end: Size, windowBounds: Rect, marginPx: Float) -> PopupFrameState,
    contentLayer: GraphicsLayerScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    if (handleBack) {
        BackHandler(enabled = show) { currentOnDismissRequest() }
    }

    val systemBars = WindowInsets.systemBars
    val displayCutout = WindowInsets.displayCutout
    val safeInsets = remember(systemBars, displayCutout) { systemBars.union(displayCutout) }
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val hostOrigin = remember { mutableStateOf(Offset.Zero) }
    val frameState = remember { PopupFrameState() }
    val shape: Shape = remember {
        GenericShape { size, _ ->
            val radiusPx = with(density) { frameState.cornerRadius.coerceAtLeast(0.dp).toPx() }
                .coerceAtMost(minOf(size.width, size.height) / 2f)
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    radiusX = radiusPx,
                    radiusY = radiusPx,
                ),
            )
        }
    }

    // 外部点击层：消费按下与抬起事件，松手时关闭菜单避免穿透到底层控件。
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val released = change.changedToUp()
                        change.consume()
                        if (!change.pressed) {
                            if (released) currentOnDismissRequest()
                            break
                        }
                    }
                }
            },
    )

    val interactiveModifier = if (show) {
        Modifier
    } else {
        Modifier
            .clearAndSetSemantics { }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
    }

    Layout(
        modifier = modifier
            .onGloballyPositioned { hostOrigin.value = it.positionInWindow() }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(
                        (frameState.rect.left - hostOrigin.value.x).fastRoundToInt(),
                        (frameState.rect.top - hostOrigin.value.y).fastRoundToInt(),
                    )
                }
            }
            .graphicsLayer {
                panelLayer()
                shadowElevation = PopupFallbackShadowElevation.toPx()
                this.shape = shape
                clip = true
            }
            .clip(shape)
            .then(interactiveModifier),
        content = {
            Box(modifier = Modifier.background(containerColor))
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
                content = content,
            )
        },
    ) { measurables, constraints ->
        val containerSize = windowInfo.containerSize
        val windowWidth = containerSize.width.coerceAtLeast(0)
        val windowHeight = containerSize.height.coerceAtLeast(0)
        val safeLeft = safeInsets.getLeft(this, layoutDirection).coerceIn(0, windowWidth)
        val safeTop = safeInsets.getTop(this).coerceIn(0, windowHeight)
        val safeRight = (windowWidth - safeInsets.getRight(this, layoutDirection)).coerceIn(safeLeft, windowWidth)
        val safeBottom = (windowHeight - safeInsets.getBottom(this)).coerceIn(safeTop, windowHeight)
        val origin = hostOrigin.value
        val left = maxOf(safeLeft.toFloat(), origin.x)
        val top = maxOf(safeTop.toFloat(), origin.y)
        val placementBounds = Rect(
            left = left,
            top = top,
            right = minOf(safeRight.toFloat(), origin.x + constraints.maxWidth).coerceAtLeast(left),
            bottom = minOf(safeBottom.toFloat(), origin.y + constraints.maxHeight).coerceAtLeast(top),
        )
        val marginPx = safeMargin.toPx()
        val availableWidth = (placementBounds.width - marginPx * 2f).toInt().coerceAtLeast(0)
        val availableHeight = (placementBounds.height - marginPx * 2f).toInt().coerceAtLeast(0)
        val widest = maxWidth.roundToPx().coerceAtMost(availableWidth)
        val narrowest = minWidth.roundToPx().coerceAtMost(widest)
        val tallest = maxHeight.roundToPx().coerceAtMost(availableHeight)
        val width = measurables[1].maxIntrinsicWidth(tallest).coerceIn(narrowest, widest)
        val viewportHeight = measurables[1].minIntrinsicHeight(width).coerceAtMost(tallest)
        val foreground = measurables[1].measure(
            Constraints(minWidth = width, maxWidth = width, minHeight = 0, maxHeight = viewportHeight),
        )
        val end = Size(foreground.width.toFloat(), foreground.height.toFloat())
        val current = computeFrame(end, placementBounds, marginPx)
        frameState.rect = current.rect
        frameState.cornerRadius = current.cornerRadius.coerceAtLeast(0.dp)
        val panelWidth = current.rect.width.roundToInt().coerceAtLeast(0)
        val panelHeight = current.rect.height.roundToInt().coerceAtLeast(0)
        val localLeft = current.rect.left - origin.x
        val localTop = current.rect.top - origin.y
        val background = measurables[0].measure(Constraints.fixed(panelWidth, panelHeight))
        layout(panelWidth, panelHeight) {
            background.place(0, 0)
            foreground.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                contentLayer()
                translationX = localLeft - localLeft.fastRoundToInt()
                translationY = localTop - localTop.fastRoundToInt()
            }
        }
    }
}

private fun alignPopupLeft(
    anchorLeft: Float,
    anchorRight: Float,
    width: Float,
    direction: LayoutDirection,
    horizontalAlignment: Alignment.Horizontal,
): Float = when (horizontalAlignment) {
    Alignment.Start -> if (direction == LayoutDirection.Ltr) anchorLeft else anchorRight - width
    Alignment.CenterHorizontally -> (anchorLeft + anchorRight - width) * 0.5f
    else -> if (direction == LayoutDirection.Ltr) anchorRight - width else anchorLeft
}

private fun placeMenuBesideAnchor(
    anchor: Rect,
    size: Size,
    margin: Float,
    window: Rect,
    direction: LayoutDirection,
    horizontalAlignment: Alignment.Horizontal,
): PopupPlacementResult {
    val alignedLeft = alignPopupLeft(anchor.left, anchor.right, size.width, direction, horizontalAlignment)
    val minLeft = window.left + margin
    val left = alignedLeft.coerceIn(minLeft, (window.right - size.width - margin).coerceAtLeast(minLeft))
    val minTop = minOf(window.top + margin, anchor.top).coerceAtLeast(window.top)
    val below = window.bottom - margin - anchor.top
    val above = anchor.bottom - minTop
    val alignTop = size.height <= below || below >= above
    val wanted = if (alignTop) anchor.top else anchor.bottom - size.height
    val top = wanted.coerceIn(minTop, (window.bottom - size.height - margin).coerceAtLeast(minTop))
    return PopupPlacementResult(Rect(left, top, left + size.width, top + size.height), alignTop)
}

private fun placeArcPopupOverValue(
    valueAnchor: Rect,
    size: Size,
    margin: Float,
    window: Rect,
): PopupPlacementResult {
    val wantedLeft = if (valueAnchor.center.x <= window.center.x) {
        valueAnchor.left
    } else {
        valueAnchor.right - size.width
    }
    val minLeft = window.left + margin
    val left = wantedLeft.coerceIn(minLeft, (window.right - size.width - margin).coerceAtLeast(minLeft))
    val verticalPlacement = placeMenuBesideAnchor(valueAnchor, size, margin, window, LayoutDirection.Ltr, Alignment.End)
    return PopupPlacementResult(
        rect = Rect(left, verticalPlacement.rect.top, left + size.width, verticalPlacement.rect.bottom),
        alignTop = verticalPlacement.alignTop,
    )
}

private fun computeArcFrame(
    anchor: Rect,
    end: Size,
    window: Rect,
    margin: Float,
    sizeFraction: Float,
    positionFraction: Float,
    startRadius: Dp,
    endRadius: Dp,
    layoutDirection: LayoutDirection,
): PopupFrameState {
    val placement = placeArcPopupOverValue(anchor, end, margin, window)
    val startWidth = end.width * GlassMotion.ARC_START_WIDTH
    val startHeight = startWidth * GlassMotion.ARC_START_RATIO
    val width = (startWidth + (end.width - startWidth) * sizeFraction).coerceAtLeast(0f)
    val endRatio = if (end.width > 0f) end.height / end.width else 1f
    val ratio = GlassMotion.ARC_START_RATIO + (endRatio - GlassMotion.ARC_START_RATIO) * sizeFraction
    val height = (ratio * width).coerceAtLeast(0f)
    val alignLeft = if (anchor != Rect.Zero) anchor.center.x <= window.center.x else layoutDirection == LayoutDirection.Rtl
    val startCenterX = if (alignLeft) placement.rect.left + startWidth / 2f else placement.rect.right - startWidth / 2f
    val clampedAnchor = anchor.top > placement.rect.top && anchor.bottom < placement.rect.bottom
    val minStartCenterY = placement.rect.top + startHeight / 2f
    val maxStartCenterY = (placement.rect.bottom - startHeight / 2f).coerceAtLeast(minStartCenterY)
    val startCenterY = when {
        clampedAnchor -> anchor.center.y.coerceIn(minStartCenterY, maxStartCenterY)
        placement.alignTop -> minStartCenterY
        else -> maxStartCenterY
    }
    val centerX = startCenterX + (placement.rect.center.x - startCenterX) * positionFraction
    val centerY = startCenterY + (placement.rect.center.y - startCenterY) * positionFraction
    val radius = (startRadius + (endRadius - startRadius) * sizeFraction).coerceAtLeast(0.dp)
    return PopupFrameState(
        rect = Rect(
            left = centerX - width / 2f,
            top = centerY - height / 2f,
            right = centerX + width / 2f,
            bottom = centerY + height / 2f,
        ),
        cornerRadius = radius,
    )
}

private fun computeMorphFrame(
    anchor: Rect,
    placement: PopupPlacementResult,
    end: Size,
    progress: Float,
    startRadius: Dp,
    endRadius: Dp,
    layoutDirection: LayoutDirection,
    horizontalAlignment: Alignment.Horizontal,
): PopupFrameState {
    val t = progress.coerceAtLeast(0f)
    val width = end.width * (GlassMotion.POPUP_START_WIDTH + (1f - GlassMotion.POPUP_START_WIDTH) * t)
    val endRatio = if (end.width > 0f) end.height / end.width else 1f
    val ratio = GlassMotion.POPUP_START_RATIO + (endRatio - GlassMotion.POPUP_START_RATIO) * t
    val height = width * ratio
    val left = alignPopupLeft(placement.rect.left, placement.rect.right, width, layoutDirection, horizontalAlignment)
    val pivotY = when {
        end.height > 0f && anchor.top > placement.rect.top && anchor.bottom < placement.rect.bottom ->
            ((anchor.center.y - placement.rect.top) / end.height).coerceIn(0f, 1f)
        placement.alignTop -> 0f
        else -> 1f
    }
    val top = placement.rect.top + (end.height - height) * pivotY
    return PopupFrameState(
        rect = Rect(left, top, left + width, top + height),
        cornerRadius = (startRadius + (endRadius - startRadius) * t).coerceAtLeast(0.dp),
    )
}
