package one.only.player.feature.player.ui.panel

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalFloatingPlayerPanelState = compositionLocalOf<FloatingPlayerPanelState?> { null }

internal val LocalFloatingPlayerPanelOnDismiss = compositionLocalOf<(() -> Unit)?> { null }

// 播放器面板尺寸档位，从极简悬浮岛到大型扩展面板按功能自适应过渡。
enum class PanelSizeTier {
    MINI,
    COMPACT,
    STANDARD,
    MEDIUM,
    EXPANDED,
    LARGE,
}

internal object FloatingPlayerPanelDefaults {
    val Margin = 12.dp
    val MinWidth = 260.dp
    val MinHeight = 168.dp
    val MiniLandscapeHeight = 58.dp
    val MiniPortraitHeight = 64.dp
    val MaxPortraitWidth = 560.dp
    val TwinOrbGap = 8.dp
    val TwinOrbLandscapeWidth = 96.dp
    val TwinOrbPortraitWidth = 104.dp
    val TwinOrbPortraitHeight = 42.dp
    val Elevation = 16.dp
    val HeaderTopPadding = 10.dp
    val EnterSlideOffset = 16.dp
    const val PortraitLargeHeightFraction = 0.82f
}

private const val PANEL_ENTER_DURATION_MS = 200
private const val PANEL_EXIT_DURATION_MS = 140
private const val PANEL_MORPH_DURATION_MS = 220
private const val PANEL_CONTENT_FADE_OUT_MS = 55
private const val PANEL_SAME_SIZE_FADE_IN_MS = 140
private const val ENTER_CONTENT_REVEAL_START = 0.20f
private const val MORPH_CONTENT_REVEAL_START = 0.15f
private const val LAYOUT_SETTLE_EPSILON_PX = 1f
private const val CORNER_SETTLE_EPSILON_DP = 0.5f
private val PanelMotionEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val PanelExitEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

private data class PanelGeometry(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val cornerDp: Float,
)

private fun FloatingPanelLayout.toGeometry(): PanelGeometry = PanelGeometry(
    x = x.toFloat(),
    y = y.toFloat(),
    width = width.toFloat(),
    height = height.toFloat(),
    cornerDp = cornerRadiusDp,
)

private fun lerpFloat(
    start: Float,
    end: Float,
    fraction: Float,
): Float = start + (end - start) * fraction

private fun lerpGeometry(
    start: PanelGeometry,
    end: PanelGeometry,
    fraction: Float,
): PanelGeometry = PanelGeometry(
    x = lerpFloat(start.x, end.x, fraction),
    y = lerpFloat(start.y, end.y, fraction),
    width = lerpFloat(start.width, end.width, fraction),
    height = lerpFloat(start.height, end.height, fraction),
    cornerDp = lerpFloat(start.cornerDp, end.cornerDp, fraction),
)

private fun revealAlphaForProgress(
    progress: Float,
    startFraction: Float,
): Float = ((progress - startFraction) / (1f - startFraction)).coerceIn(0f, 1f)

@Stable
class FloatingPlayerPanelState {
    var viewportWidth by mutableIntStateOf(0)
        private set
    var viewportHeight by mutableIntStateOf(0)
        private set

    var intendedWidthPx by mutableFloatStateOf(Float.NaN)
        private set
    var intendedHeightPx by mutableFloatStateOf(Float.NaN)
        private set
    var intendedOffsetXPx by mutableFloatStateOf(Float.NaN)
        private set
    var intendedOffsetYPx by mutableFloatStateOf(Float.NaN)
        private set

    internal var lastResolved by mutableStateOf<FloatingPanelLayout?>(null)

    fun updateViewport(
        width: Int,
        height: Int,
    ) {
        if (width == viewportWidth && height == viewportHeight) return
        if (width <= 0 || height <= 0) return
        viewportWidth = width
        viewportHeight = height
    }

    fun reset() {
        intendedWidthPx = Float.NaN
        intendedHeightPx = Float.NaN
        intendedOffsetXPx = Float.NaN
        intendedOffsetYPx = Float.NaN
    }

    fun resetOffset() {
        intendedOffsetXPx = Float.NaN
        intendedOffsetYPx = Float.NaN
    }

    fun expandToMax() {
        val layout = lastResolved
        if (layout == null) {
            intendedWidthPx = Float.MAX_VALUE
            intendedHeightPx = Float.MAX_VALUE
            return
        }
        intendedWidthPx = layout.maxWidth.toFloat()
        intendedHeightPx = layout.maxHeight.toFloat()
    }

    fun expandHeightToMax() {
        val layout = lastResolved
        intendedHeightPx = layout?.maxHeight?.toFloat() ?: Float.MAX_VALUE
    }

    fun expandWidthToMax() {
        val layout = lastResolved
        intendedWidthPx = layout?.maxWidth?.toFloat() ?: Float.MAX_VALUE
    }

    fun shrinkToMin() {
        val layout = lastResolved
        if (layout == null) {
            intendedWidthPx = 0f
            intendedHeightPx = 0f
            return
        }
        intendedWidthPx = layout.minWidth.toFloat()
        intendedHeightPx = layout.minHeight.toFloat()
    }

    fun moveToCenter() {
        val layout = lastResolved ?: return
        intendedOffsetXPx = ((layout.contentWidth - layout.width) / 2f).coerceAtLeast(0f)
        intendedOffsetYPx = ((layout.contentHeight - layout.height) / 2f).coerceAtLeast(0f)
    }

    internal fun beginMove(layout: FloatingPanelLayout) {
        if (intendedOffsetXPx.isSpecified()) return
        intendedOffsetXPx = (layout.x - layout.contentLeft).toFloat()
        intendedOffsetYPx = (layout.y - layout.contentTop).toFloat()
    }

    internal fun moveBy(
        dragX: Float,
        dragY: Float,
        layout: FloatingPanelLayout,
    ) {
        beginMove(layout)
        val maxX = (layout.contentWidth - layout.width).coerceAtLeast(0).toFloat()
        val maxY = (layout.contentHeight - layout.height).coerceAtLeast(0).toFloat()
        intendedOffsetXPx = (intendedOffsetXPx + dragX).coerceIn(0f, maxX)
        intendedOffsetYPx = (intendedOffsetYPx + dragY).coerceIn(0f, maxY)
    }

    fun applyDebugCommand(command: String): Boolean {
        when (command.trim().lowercase()) {
            "max" -> expandToMax()
            "min" -> shrinkToMin()
            "default" -> reset()
            "height_max" -> expandHeightToMax()
            "width_max" -> expandWidthToMax()
            else -> return false
        }
        return true
    }

    fun applyDebugMove(command: String): Boolean {
        when (command.trim().lowercase()) {
            "default" -> resetOffset()
            "center" -> moveToCenter()
            else -> return false
        }
        return true
    }

    fun debugSnapshot(): String {
        val layout = lastResolved
        return buildString {
            append("w=").append(layout?.width ?: -1)
            append(",h=").append(layout?.height ?: -1)
            append(",x=").append(layout?.x ?: -1)
            append(",y=").append(layout?.y ?: -1)
            append(",minW=").append(layout?.minWidth ?: -1)
            append(",minH=").append(layout?.minHeight ?: -1)
            append(",maxW=").append(layout?.maxWidth ?: -1)
            append(",maxH=").append(layout?.maxHeight ?: -1)
            append(",customSize=").append(intendedWidthPx.isSpecified() || intendedHeightPx.isSpecified())
            append(",customOffset=").append(intendedOffsetXPx.isSpecified() || intendedOffsetYPx.isSpecified())
            append(",portrait=").append(layout?.isPortrait ?: false)
            append(",viewport=").append(viewportWidth).append("x").append(viewportHeight)
        }
    }
}

@Composable
fun rememberFloatingPlayerPanelState(): FloatingPlayerPanelState = remember { FloatingPlayerPanelState() }

internal data class FloatingPanelLayout(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val cornerRadiusDp: Float,
    val minWidth: Int,
    val minHeight: Int,
    val maxWidth: Int,
    val maxHeight: Int,
    val contentLeft: Int,
    val contentTop: Int,
    val contentWidth: Int,
    val contentHeight: Int,
    val isPortrait: Boolean,
    val twinOrbWidthPx: Int,
    val twinOrbHeightPx: Int,
    val twinOrbGapPx: Int,
)

internal fun resolveFloatingPanelLayout(
    containerWidth: Int,
    containerHeight: Int,
    isPortrait: Boolean,
    isRtl: Boolean,
    density: Float,
    insetLeft: Int,
    insetTop: Int,
    insetRight: Int,
    insetBottom: Int,
    sizeTier: PanelSizeTier,
    hasTwinOrb: Boolean,
    intendedWidthPx: Float,
    intendedHeightPx: Float,
    intendedOffsetXPx: Float,
    intendedOffsetYPx: Float,
): FloatingPanelLayout {
    val margin = (FloatingPlayerPanelDefaults.Margin.value * density).roundToInt()
    val contentLeft = insetLeft + margin
    val contentTop = insetTop + margin
    val contentRight = (containerWidth - insetRight - margin).coerceAtLeast(contentLeft)
    val contentBottom = (containerHeight - insetBottom - margin).coerceAtLeast(contentTop)
    val contentWidth = (contentRight - contentLeft).coerceAtLeast(0)
    val contentHeight = (contentBottom - contentTop).coerceAtLeast(0)

    val twinOrbGapPx = (FloatingPlayerPanelDefaults.TwinOrbGap.value * density).roundToInt()
    val twinOrbWidthPx = if (isPortrait) {
        (FloatingPlayerPanelDefaults.TwinOrbPortraitWidth.value * density).roundToInt()
    } else {
        (FloatingPlayerPanelDefaults.TwinOrbLandscapeWidth.value * density).roundToInt()
    }
    val twinOrbHeightPx = if (isPortrait) {
        (FloatingPlayerPanelDefaults.TwinOrbPortraitHeight.value * density).roundToInt()
    } else {
        (FloatingPlayerPanelDefaults.MiniLandscapeHeight.value * density).roundToInt()
    }

    val isMini = sizeTier == PanelSizeTier.MINI
    val minWidth = minOf((FloatingPlayerPanelDefaults.MinWidth.value * density).roundToInt(), contentWidth)
        .coerceAtLeast(0)
    val rawMinHeightDp = if (isMini) {
        if (isPortrait) {
            FloatingPlayerPanelDefaults.MiniPortraitHeight.value
        } else {
            FloatingPlayerPanelDefaults.MiniLandscapeHeight.value
        }
    } else {
        FloatingPlayerPanelDefaults.MinHeight.value
    }
    val minHeight = minOf((rawMinHeightDp * density).roundToInt(), contentHeight).coerceAtLeast(0)
    val maxWidth = contentWidth
    val maxHeight = contentHeight

    val defaultSpec = resolveTierDefaultSpec(
        sizeTier = sizeTier,
        isPortrait = isPortrait,
        hasTwinOrb = hasTwinOrb,
        density = density,
        contentWidth = contentWidth,
        contentHeight = contentHeight,
        twinOrbReservePx = twinOrbWidthPx + twinOrbGapPx,
    )
    val width = coercePanelDimension(intendedWidthPx, defaultSpec.widthPx, minWidth, maxWidth)
    val height = coercePanelDimension(intendedHeightPx, defaultSpec.heightPx, minHeight, maxHeight)

    // 底部居中锚定，Mini 岛生长为完整面板时底边稳固向上与向两侧同步展开。
    val horizontalClusterWidth = if (isMini && !isPortrait && hasTwinOrb) {
        width + twinOrbGapPx + twinOrbWidthPx
    } else {
        width
    }
    val clusterOffsetX = ((contentWidth - horizontalClusterWidth) / 2).coerceAtLeast(0)
    val defaultOffsetX = if (isMini && !isPortrait && hasTwinOrb && isRtl) {
        (clusterOffsetX + twinOrbWidthPx + twinOrbGapPx).coerceIn(0, (contentWidth - width).coerceAtLeast(0))
    } else {
        clusterOffsetX.coerceIn(0, (contentWidth - width).coerceAtLeast(0))
    }
    val defaultOffsetY = (contentHeight - height).coerceAtLeast(0)

    val maxOffsetX = (contentWidth - width).coerceAtLeast(0)
    val maxOffsetY = (contentHeight - height).coerceAtLeast(0)
    val offsetX = if (intendedOffsetXPx.isSpecified()) {
        intendedOffsetXPx.roundToInt().coerceIn(0, maxOffsetX)
    } else {
        defaultOffsetX
    }
    val offsetY = if (intendedOffsetYPx.isSpecified()) {
        intendedOffsetYPx.roundToInt().coerceIn(0, maxOffsetY)
    } else {
        defaultOffsetY
    }

    return FloatingPanelLayout(
        x = contentLeft + offsetX,
        y = contentTop + offsetY,
        width = width,
        height = height,
        cornerRadiusDp = defaultSpec.cornerRadiusDp,
        minWidth = minWidth,
        minHeight = minHeight,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        contentLeft = contentLeft,
        contentTop = contentTop,
        contentWidth = contentWidth,
        contentHeight = contentHeight,
        isPortrait = isPortrait,
        twinOrbWidthPx = twinOrbWidthPx,
        twinOrbHeightPx = twinOrbHeightPx,
        twinOrbGapPx = twinOrbGapPx,
    )
}

private data class TierDefaultSpec(
    val widthPx: Int,
    val heightPx: Int,
    val cornerRadiusDp: Float,
)

private fun resolveTierDefaultSpec(
    sizeTier: PanelSizeTier,
    isPortrait: Boolean,
    hasTwinOrb: Boolean,
    density: Float,
    contentWidth: Int,
    contentHeight: Int,
    twinOrbReservePx: Int,
): TierDefaultSpec {
    fun dpToPx(dpValue: Float): Int = (dpValue * density).roundToInt()

    if (isPortrait) {
        val portraitWidth = minOf(contentWidth, dpToPx(FloatingPlayerPanelDefaults.MaxPortraitWidth.value))
        val maxLargeHeight = (contentHeight * FloatingPlayerPanelDefaults.PortraitLargeHeightFraction).roundToInt()
        return when (sizeTier) {
            PanelSizeTier.MINI -> TierDefaultSpec(
                widthPx = portraitWidth,
                heightPx = dpToPx(FloatingPlayerPanelDefaults.MiniPortraitHeight.value),
                cornerRadiusDp = 30f,
            )

            PanelSizeTier.COMPACT -> TierDefaultSpec(
                widthPx = portraitWidth,
                heightPx = minOf(contentHeight, dpToPx(220f)),
                cornerRadiusDp = 26f,
            )

            PanelSizeTier.STANDARD -> TierDefaultSpec(
                widthPx = portraitWidth,
                heightPx = minOf(contentHeight, dpToPx(328f)),
                cornerRadiusDp = 28f,
            )

            PanelSizeTier.MEDIUM -> TierDefaultSpec(
                widthPx = portraitWidth,
                heightPx = minOf(contentHeight, dpToPx(436f)),
                cornerRadiusDp = 28f,
            )

            PanelSizeTier.EXPANDED -> TierDefaultSpec(
                widthPx = portraitWidth,
                heightPx = minOf(contentHeight, dpToPx(548f)),
                cornerRadiusDp = 28f,
            )

            PanelSizeTier.LARGE -> TierDefaultSpec(
                widthPx = portraitWidth,
                heightPx = minOf(contentHeight, maxOf(maxLargeHeight, dpToPx(580f))),
                cornerRadiusDp = 28f,
            )
        }
    }

    val miniMaxWidth = if (hasTwinOrb) {
        (contentWidth - twinOrbReservePx).coerceAtLeast(0)
    } else {
        contentWidth
    }
    return when (sizeTier) {
        PanelSizeTier.MINI -> TierDefaultSpec(
            widthPx = minOf(miniMaxWidth, dpToPx(520f)),
            heightPx = dpToPx(FloatingPlayerPanelDefaults.MiniLandscapeHeight.value),
            cornerRadiusDp = 29f,
        )

        PanelSizeTier.COMPACT -> TierDefaultSpec(
            widthPx = minOf(contentWidth, dpToPx(324f)),
            heightPx = minOf(contentHeight, dpToPx(196f)),
            cornerRadiusDp = 24f,
        )

        PanelSizeTier.STANDARD -> TierDefaultSpec(
            widthPx = minOf(contentWidth, dpToPx(404f)),
            heightPx = minOf(contentHeight, dpToPx(268f)),
            cornerRadiusDp = 26f,
        )

        PanelSizeTier.MEDIUM -> TierDefaultSpec(
            widthPx = minOf(contentWidth, dpToPx(468f)),
            heightPx = minOf(contentHeight, dpToPx(320f)),
            cornerRadiusDp = 26f,
        )

        PanelSizeTier.EXPANDED -> TierDefaultSpec(
            widthPx = minOf(contentWidth, dpToPx(560f)),
            heightPx = minOf(contentHeight, dpToPx(344f)),
            cornerRadiusDp = 26f,
        )

        PanelSizeTier.LARGE -> TierDefaultSpec(
            widthPx = minOf(contentWidth, dpToPx(648f)),
            heightPx = contentHeight,
            cornerRadiusDp = 26f,
        )
    }
}

@Composable
fun BoxScope.FloatingPlayerPanel(
    shouldShow: Boolean,
    title: String,
    panelState: FloatingPlayerPanelState,
    modifier: Modifier = Modifier,
    sizeTier: PanelSizeTier = PanelSizeTier.MEDIUM,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(),
    navigationIcon: @Composable (() -> Unit)? = null,
    trailingActions: @Composable (() -> Unit)? = null,
    miniIslandActions: (@Composable RowScope.() -> Unit)? = null,
    onDismiss: (() -> Unit)? = LocalFloatingPlayerPanelOnDismiss.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    FloatingPlayerPanel(
        shouldShow = shouldShow,
        contentKey = Unit,
        title = { title },
        panelState = panelState,
        modifier = modifier,
        sizeTier = sizeTier,
        testTag = testTag,
        contentPadding = contentPadding,
        navigationIcon = navigationIcon?.let { icon -> { icon() } },
        trailingActions = trailingActions?.let { actions -> { actions() } },
        miniIslandActions = miniIslandActions,
        onDismiss = onDismiss,
        content = { content() },
    )
}

@Composable
fun <T> BoxScope.FloatingPlayerPanel(
    shouldShow: Boolean,
    contentKey: T,
    title: @Composable (T) -> String,
    panelState: FloatingPlayerPanelState,
    modifier: Modifier = Modifier,
    sizeTier: PanelSizeTier = PanelSizeTier.MEDIUM,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(),
    navigationIcon: (@Composable (T) -> Unit)? = null,
    trailingActions: (@Composable (T) -> Unit)? = null,
    miniIslandActions: (@Composable RowScope.() -> Unit)? = null,
    onDismiss: (() -> Unit)? = LocalFloatingPlayerPanelOnDismiss.current,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val configuration = LocalConfiguration.current
    val tokens = rememberPlayerPanelTokens()
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val safeDrawingPadding = WindowInsets.safeDrawing.asPaddingValues()
    val fallbackWidth = with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val fallbackHeight = with(density) { configuration.screenHeightDp.dp.roundToPx() }
    val containerWidth = panelState.viewportWidth.takeIf { it > 0 } ?: fallbackWidth
    val containerHeight = panelState.viewportHeight.takeIf { it > 0 } ?: fallbackHeight
    val isMiniIsland = sizeTier == PanelSizeTier.MINI
    val hasTwinOrb = isMiniIsland && miniIslandActions != null

    val layout = resolveFloatingPanelLayout(
        containerWidth = containerWidth,
        containerHeight = containerHeight,
        isPortrait = isPortrait,
        isRtl = isRtl,
        density = density.density,
        insetLeft = with(density) { safeDrawingPadding.calculateLeftPadding(layoutDirection).roundToPx() },
        insetTop = with(density) { safeDrawingPadding.calculateTopPadding().roundToPx() },
        insetRight = with(density) { safeDrawingPadding.calculateRightPadding(layoutDirection).roundToPx() },
        insetBottom = with(density) { safeDrawingPadding.calculateBottomPadding().roundToPx() },
        sizeTier = sizeTier,
        hasTwinOrb = hasTwinOrb,
        intendedWidthPx = panelState.intendedWidthPx,
        intendedHeightPx = panelState.intendedHeightPx,
        intendedOffsetXPx = if (isMiniIsland) Float.NaN else panelState.intendedOffsetXPx,
        intendedOffsetYPx = if (isMiniIsland) Float.NaN else panelState.intendedOffsetYPx,
    )
    SideEffect {
        if (panelState.lastResolved != layout) {
            panelState.lastResolved = layout
        }
    }

    val targetGeometry = layout.toGeometry()
    var isMovingByDrag by remember { mutableStateOf(false) }
    var hasEntered by remember { mutableStateOf(false) }
    // 以不可变 key 与目标尺寸驱动内部渲染，形变进度与内容渐显共用同一时钟，两者保持同步。
    var committedKey by remember { mutableStateOf(contentKey) }
    var committedIsMiniIsland by remember { mutableStateOf(isMiniIsland) }
    var committedWidthPx by remember { mutableIntStateOf(layout.width) }
    var committedHeightPx by remember { mutableIntStateOf(layout.height) }

    var fromGeometry by remember { mutableStateOf(targetGeometry) }
    var toGeometry by remember { mutableStateOf(targetGeometry) }
    var isRevealingWithMorph by remember { mutableStateOf(false) }
    val morphProgress = remember { Animatable(1f) }
    val contentAlpha = remember { Animatable(1f) }

    val renderedKey = if (shouldShow && !hasEntered) contentKey else committedKey
    val renderedIsMiniIsland = if (shouldShow && !hasEntered) isMiniIsland else committedIsMiniIsland
    val renderedWidthPx = (if (shouldShow && !hasEntered) layout.width else committedWidthPx).coerceAtLeast(1)
    val renderedHeightPx = (if (shouldShow && !hasEntered) layout.height else committedHeightPx).coerceAtLeast(1)
    val renderedWidthDp = with(density) { renderedWidthPx.toDp() }
    val renderedHeightDp = with(density) { renderedHeightPx.toDp() }

    LaunchedEffect(
        shouldShow,
        targetGeometry,
        contentKey,
        isMiniIsland,
        isMovingByDrag,
    ) {
        if (!shouldShow) {
            hasEntered = false
            isRevealingWithMorph = false
            return@LaunchedEffect
        }

        if (isMovingByDrag) {
            fromGeometry = targetGeometry
            toGeometry = targetGeometry
            isRevealingWithMorph = false
            morphProgress.snapTo(1f)
            committedWidthPx = layout.width
            committedHeightPx = layout.height
            return@LaunchedEffect
        }

        // 首次进场：外壳定位于目标尺寸，进场动画与内部控件渐显由 panelTransition 同步驱动。
        if (!hasEntered) {
            fromGeometry = targetGeometry
            toGeometry = targetGeometry
            isRevealingWithMorph = false
            morphProgress.snapTo(1f)
            contentAlpha.snapTo(1f)
            committedKey = contentKey
            committedIsMiniIsland = isMiniIsland
            committedWidthPx = layout.width
            committedHeightPx = layout.height
            hasEntered = true
            return@LaunchedEffect
        }

        val currentGeometry = lerpGeometry(fromGeometry, toGeometry, morphProgress.value)
        val currentVisibleAlpha = if (isRevealingWithMorph) {
            revealAlphaForProgress(morphProgress.value, MORPH_CONTENT_REVEAL_START)
        } else {
            contentAlpha.value
        }
        val isContentChanging = contentKey != committedKey || isMiniIsland != committedIsMiniIsland
        val isSizeChanging = abs(currentGeometry.width - targetGeometry.width) > LAYOUT_SETTLE_EPSILON_PX ||
            abs(currentGeometry.height - targetGeometry.height) > LAYOUT_SETTLE_EPSILON_PX ||
            abs(currentGeometry.cornerDp - targetGeometry.cornerDp) > CORNER_SETTLE_EPSILON_DP
        val isPositionChanging = abs(currentGeometry.x - targetGeometry.x) > LAYOUT_SETTLE_EPSILON_PX ||
            abs(currentGeometry.y - targetGeometry.y) > LAYOUT_SETTLE_EPSILON_PX

        // 同内容仅尺寸或位置变化时保持内部控件持续可见，系统栏收起或面板伸缩时显示保持连续。
        if (!isContentChanging) {
            committedWidthPx = layout.width
            committedHeightPx = layout.height
            isRevealingWithMorph = false
            contentAlpha.snapTo(currentVisibleAlpha)
            coroutineScope {
                if (isSizeChanging || isPositionChanging) {
                    fromGeometry = currentGeometry
                    toGeometry = targetGeometry
                    morphProgress.snapTo(0f)
                    launch {
                        morphProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(PANEL_MORPH_DURATION_MS, easing = PanelMotionEasing),
                        )
                    }
                }
                if (contentAlpha.value < 1f) {
                    launch {
                        contentAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(PANEL_SAME_SIZE_FADE_IN_MS, easing = PanelMotionEasing),
                        )
                    }
                }
            }
            return@LaunchedEffect
        }

        // 阶段 1：固定当前外壳几何，旧内容在原尺寸内快速淡出，退出期间保持完整形状。
        fromGeometry = currentGeometry
        toGeometry = currentGeometry
        morphProgress.snapTo(1f)
        isRevealingWithMorph = false
        contentAlpha.snapTo(currentVisibleAlpha)
        if (contentAlpha.value > 0f) {
            contentAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(PANEL_CONTENT_FADE_OUT_MS, easing = PanelExitEasing),
            )
        }

        // 阶段 2：在透明态挂载新内容并锁定最终目标尺寸，等布局首帧就绪后再同步展开与渐显。
        committedKey = contentKey
        committedIsMiniIsland = isMiniIsland
        committedWidthPx = layout.width
        committedHeightPx = layout.height

        if (isSizeChanging || isPositionChanging) {
            fromGeometry = currentGeometry
            toGeometry = targetGeometry
            morphProgress.snapTo(0f)
            isRevealingWithMorph = true
            withFrameNanos { }
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(PANEL_MORPH_DURATION_MS, easing = PanelMotionEasing),
            )
            contentAlpha.snapTo(1f)
            isRevealingWithMorph = false
        } else {
            withFrameNanos { }
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(PANEL_SAME_SIZE_FADE_IN_MS, easing = PanelMotionEasing),
            )
        }
    }

    val shouldUseDirectLayout = isMovingByDrag || (shouldShow && !hasEntered)
    val animatedGeometry = if (shouldUseDirectLayout) {
        targetGeometry
    } else {
        lerpGeometry(fromGeometry, toGeometry, morphProgress.value)
    }
    val panelX = animatedGeometry.x.roundToInt()
    val panelY = animatedGeometry.y.roundToInt()
    val panelWidthPx = animatedGeometry.width.roundToInt().coerceAtLeast(1)
    val panelHeightPx = animatedGeometry.height.roundToInt().coerceAtLeast(1)
    val panelCornerDp = animatedGeometry.cornerDp
    val panelWidth = with(density) { panelWidthPx.toDp() }
    val panelHeight = with(density) { panelHeightPx.toDp() }
    val panelShape = RoundedCornerShape(panelCornerDp.dp)

    val panelTransition = updateTransition(
        targetState = shouldShow,
        label = "floating_player_panel",
    )
    val panelEnterProgress by panelTransition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(PANEL_ENTER_DURATION_MS, easing = PanelMotionEasing)
            } else {
                tween(PANEL_EXIT_DURATION_MS, easing = PanelExitEasing)
            }
        },
        label = "panel_enter_progress",
    ) { visible -> if (visible) 1f else 0f }

    val baseContentAlpha = if (isRevealingWithMorph) {
        revealAlphaForProgress(morphProgress.value, MORPH_CONTENT_REVEAL_START)
    } else {
        contentAlpha.value
    }
    // 首次展开过程按进场进度渐显内部控件，外壳落位时正好 100% 显示；退场随外壳整体淡出。
    val enterContentMultiplier = if (shouldShow) {
        revealAlphaForProgress(panelEnterProgress, ENTER_CONTENT_REVEAL_START)
    } else {
        1f
    }
    val effectiveContentAlpha = if (shouldShow && !hasEntered) {
        0f
    } else {
        baseContentAlpha * enterContentMultiplier
    }

    // 分段双岛副岛：横屏悬浮在主岛外侧，竖屏居中悬浮在主岛上方；展开子面板时自动融合退场。
    val twinOrbX = if (isPortrait) {
        panelX + (panelWidthPx - layout.twinOrbWidthPx) / 2
    } else if (isRtl) {
        panelX - layout.twinOrbGapPx - layout.twinOrbWidthPx
    } else {
        panelX + panelWidthPx + layout.twinOrbGapPx
    }
    val twinOrbY = if (isPortrait) {
        (panelY - layout.twinOrbGapPx - layout.twinOrbHeightPx).coerceAtLeast(layout.contentTop)
    } else {
        panelY + (panelHeightPx - layout.twinOrbHeightPx) / 2
    }
    val twinOrbWidthDp = with(density) { layout.twinOrbWidthPx.toDp() }
    val twinOrbHeightDp = with(density) { layout.twinOrbHeightPx.toDp() }

    val isTwinOrbVisible = shouldShow && hasTwinOrb && (!hasEntered || committedIsMiniIsland)
    var lastMiniIslandActions by remember { mutableStateOf(miniIslandActions) }
    SideEffect {
        if (miniIslandActions != null) {
            lastMiniIslandActions = miniIslandActions
        }
    }
    val twinOrbTransition = updateTransition(
        targetState = isTwinOrbVisible,
        label = "panel_twin_orb",
    )
    if (twinOrbTransition.currentState || twinOrbTransition.targetState) {
        val twinOrbAlpha by twinOrbTransition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    tween(PANEL_ENTER_DURATION_MS, easing = PanelMotionEasing)
                } else {
                    tween(PANEL_EXIT_DURATION_MS, easing = PanelExitEasing)
                }
            },
            label = "twin_orb_alpha",
        ) { visible -> if (visible) 1f else 0f }
        val twinOrbScale by twinOrbTransition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    tween(PANEL_ENTER_DURATION_MS, easing = PanelMotionEasing)
                } else {
                    tween(PANEL_EXIT_DURATION_MS, easing = PanelExitEasing)
                }
            },
            label = "twin_orb_scale",
        ) { visible -> if (visible) 1f else 0.92f }
        val twinOrbSlideFraction by twinOrbTransition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    tween(PANEL_ENTER_DURATION_MS, easing = PanelMotionEasing)
                } else {
                    tween(PANEL_EXIT_DURATION_MS, easing = PanelExitEasing)
                }
            },
            label = "twin_orb_slide",
        ) { visible -> if (visible) 0f else 0.35f }
        val activeTwinOrbActions = miniIslandActions ?: lastMiniIslandActions
        val twinOrbContentAlpha = if (isTwinOrbVisible) {
            if (committedIsMiniIsland) effectiveContentAlpha else 0f
        } else {
            1f
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(twinOrbX, twinOrbY) }
                .testTag("panel_mini_twin_orb")
                .requiredSize(twinOrbWidthDp, twinOrbHeightDp)
                .graphicsLayer {
                    // 进出场变换与阴影合在同一 RenderNode，随透明度同步更新阴影高度以刷新 Outline 透明度，离屏裁切由此省去。
                    alpha = twinOrbAlpha
                    scaleX = twinOrbScale
                    scaleY = twinOrbScale
                    if (isPortrait) {
                        translationY = twinOrbSlideFraction * size.height
                    } else {
                        translationX = twinOrbSlideFraction * size.width * if (isRtl) 1f else -1f
                    }
                    shadowElevation = FloatingPlayerPanelDefaults.Elevation.toPx() * twinOrbAlpha
                    shape = CircleShape
                    clip = false
                }
                .playerFrostedPanelSurface(
                    tokens = tokens,
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            contentAlignment = Alignment.Center,
        ) {
            MiuixTheme(colors = tokens.rememberPanelMiuixColors()) {
                MaterialTheme(colorScheme = tokens.rememberPanelMaterialColorScheme()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp)
                            .graphicsLayer { alpha = twinOrbContentAlpha },
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        activeTwinOrbActions?.invoke(this)
                    }
                }
            }
        }
    }

    if (panelTransition.currentState || panelTransition.targetState) {
        val panelAlpha = panelEnterProgress
        val panelScale = lerpFloat(0.96f, 1f, panelEnterProgress)
        val panelSlideProgress = 1f - panelEnterProgress
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(panelX, panelY) }
                .then(modifier)
                .then(
                    if (testTag != null) {
                        Modifier
                            .testTag(testTag)
                            .semantics { contentDescription = testTag }
                    } else {
                        Modifier.testTag("player_floating_panel")
                    },
                )
                .requiredSize(panelWidth, panelHeight)
                .graphicsLayer {
                    // 进出场变换与阴影合在同一 RenderNode，随透明度同步更新阴影高度以刷新 Outline 透明度，离屏裁切由此省去。
                    alpha = panelAlpha
                    scaleX = panelScale
                    scaleY = panelScale
                    translationY = panelSlideProgress * FloatingPlayerPanelDefaults.EnterSlideOffset.toPx()
                    shadowElevation = FloatingPlayerPanelDefaults.Elevation.toPx() * panelAlpha
                    shape = panelShape
                    clip = false
                }
                .playerFrostedPanelSurface(
                    tokens = tokens,
                    shape = panelShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            MiuixTheme(colors = tokens.rememberPanelMiuixColors()) {
                MaterialTheme(colorScheme = tokens.rememberPanelMaterialColorScheme()) {
                    // 内层按圆角裁切并显式顶部对齐，形变渐显期标题紧贴顶边且内容零重排。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(panelShape),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                .size(renderedWidthDp, renderedHeightDp)
                                .graphicsLayer { alpha = effectiveContentAlpha },
                        ) {
                            if (!renderedIsMiniIsland) {
                                PanelHeader(
                                    title = title(renderedKey),
                                    titleColor = tokens.contentColor,
                                    navigationIcon = navigationIcon?.let { icon -> { icon(renderedKey) } },
                                    trailingActions = trailingActions?.let { actions -> { actions(renderedKey) } },
                                    onDismiss = onDismiss,
                                    onDragStateChange = { isMovingByDrag = it },
                                    onMove = { dragAmount ->
                                        panelState.moveBy(dragAmount.x, dragAmount.y, layout)
                                    },
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(contentPadding),
                            ) {
                                content(renderedKey)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelHeader(
    title: String,
    titleColor: Color,
    navigationIcon: @Composable (() -> Unit)?,
    trailingActions: @Composable (() -> Unit)?,
    onDismiss: (() -> Unit)?,
    onDragStateChange: (Boolean) -> Unit,
    onMove: (Offset) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = FloatingPlayerPanelDefaults.HeaderTopPadding, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) {
            navigationIcon()
        } else {
            Spacer(modifier = Modifier.size(8.dp))
        }
        val latestOnMove = rememberUpdatedState(onMove)
        val latestOnDragStateChange = rememberUpdatedState(onDragStateChange)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { latestOnDragStateChange.value(true) },
                        onDragEnd = { latestOnDragStateChange.value(false) },
                        onDragCancel = { latestOnDragStateChange.value(false) },
                    ) { change, dragAmount ->
                        change.consume()
                        latestOnMove.value(dragAmount)
                    }
                },
        ) {
            MiuixText(
                text = title,
                color = titleColor,
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        if (trailingActions != null) {
            trailingActions()
        }
        if (onDismiss != null) {
            val closeDescription = stringResource(R.string.player_panel_close)
            MiuixIconButton(
                modifier = Modifier.testTag("btn_player_panel_close"),
                onClick = onDismiss,
            ) {
                MiuixIcon(
                    imageVector = AppIcons.Close,
                    contentDescription = closeDescription,
                    tint = titleColor,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(8.dp))
        }
    }
}

private fun Float.isSpecified(): Boolean = !isNaN()

private fun coercePanelDimension(
    intended: Float,
    default: Int,
    min: Int,
    max: Int,
): Int {
    val boundedMax = max.coerceAtLeast(min)
    if (!intended.isSpecified()) return default.coerceIn(min, boundedMax)
    if (!intended.isFinite() || intended >= boundedMax.toFloat()) return boundedMax
    if (intended <= 0f) return min
    return intended.roundToInt().coerceIn(min, boundedMax)
}
