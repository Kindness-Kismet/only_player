package one.only.player.feature.player.ui.panel

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlin.math.roundToInt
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
    const val PortraitLargeHeightFraction = 0.82f
}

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

    var isMovingByDrag by remember { mutableStateOf(false) }
    var hasSyncedVisibleGeometry by remember { mutableStateOf(false) }
    val animX = remember { Animatable(layout.x.toFloat()) }
    val animY = remember { Animatable(layout.y.toFloat()) }
    val animWidth = remember { Animatable(layout.width.toFloat()) }
    val animHeight = remember { Animatable(layout.height.toFloat()) }
    val animCornerDp = remember { Animatable(layout.cornerRadiusDp) }

    LaunchedEffect(
        shouldShow,
        layout.x,
        layout.y,
        layout.width,
        layout.height,
        layout.cornerRadiusDp,
        isMovingByDrag,
    ) {
        if (!shouldShow) {
            hasSyncedVisibleGeometry = false
            return@LaunchedEffect
        }
        val shouldSnap = !hasSyncedVisibleGeometry || isMovingByDrag
        hasSyncedVisibleGeometry = true
        if (shouldSnap) {
            animX.snapTo(layout.x.toFloat())
            animY.snapTo(layout.y.toFloat())
            animWidth.snapTo(layout.width.toFloat())
            animHeight.snapTo(layout.height.toFloat())
            animCornerDp.snapTo(layout.cornerRadiusDp)
            return@LaunchedEffect
        }
        val morphSpec = spring<Float>(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMediumLow,
        )
        launch { animX.animateTo(layout.x.toFloat(), morphSpec) }
        launch { animY.animateTo(layout.y.toFloat(), morphSpec) }
        launch { animWidth.animateTo(layout.width.toFloat(), morphSpec) }
        launch { animHeight.animateTo(layout.height.toFloat(), morphSpec) }
        launch { animCornerDp.animateTo(layout.cornerRadiusDp, morphSpec) }
    }

    val panelX = if (isMovingByDrag) layout.x else animX.value.roundToInt()
    val panelY = if (isMovingByDrag) layout.y else animY.value.roundToInt()
    val panelWidthPx = animWidth.value.roundToInt().coerceAtLeast(1)
    val panelHeightPx = animHeight.value.roundToInt().coerceAtLeast(1)
    val panelWidth = with(density) { panelWidthPx.toDp() }
    val panelHeight = with(density) { panelHeightPx.toDp() }
    val panelShape = RoundedCornerShape(animCornerDp.value.dp)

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

    val isTwinOrbVisible = shouldShow && hasTwinOrb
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
                if (targetState) tween(180) else tween(140)
            },
            label = "twin_orb_alpha",
        ) { visible -> if (visible) 1f else 0f }
        val twinOrbScale by twinOrbTransition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                } else {
                    spring(stiffness = Spring.StiffnessMediumLow)
                }
            },
            label = "twin_orb_scale",
        ) { visible -> if (visible) 1f else 0.84f }
        val twinOrbSlideFraction by twinOrbTransition.animateFloat(
            transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
            label = "twin_orb_slide",
        ) { visible -> if (visible) 0f else 0.5f }
        val activeTwinOrbActions = miniIslandActions ?: lastMiniIslandActions
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(twinOrbX, twinOrbY) }
                .testTag("panel_mini_twin_orb")
                .requiredSize(twinOrbWidthDp, twinOrbHeightDp)
                .graphicsLayer {
                    // 进出场变换与阴影合在同一 RenderNode，随透明度同步更新阴影高度以刷新 Outline 透明度并避免离屏裁切。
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
                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        activeTwinOrbActions?.invoke(this)
                    }
                }
            }
        }
    }

    val panelTransition = updateTransition(
        targetState = shouldShow,
        label = "floating_player_panel",
    )
    if (panelTransition.currentState || panelTransition.targetState) {
        val panelAlpha by panelTransition.animateFloat(
            transitionSpec = {
                if (targetState) tween(180) else tween(150)
            },
            label = "panel_alpha",
        ) { visible -> if (visible) 1f else 0f }
        val panelScale by panelTransition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                } else {
                    spring(stiffness = Spring.StiffnessMediumLow)
                }
            },
            label = "panel_scale",
        ) { visible -> if (visible) 1f else 0.94f }
        val panelSlideFraction by panelTransition.animateFloat(
            transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
            label = "panel_slide",
        ) { visible -> if (visible) 0f else 1f / 6f }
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
                    // 进出场变换与阴影合在同一 RenderNode，随透明度同步更新阴影高度以刷新 Outline 透明度并避免离屏裁切。
                    alpha = panelAlpha
                    scaleX = panelScale
                    scaleY = panelScale
                    translationY = panelSlideFraction * size.height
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
                    Column(modifier = Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = !isMiniIsland,
                            enter = fadeIn(tween(180)) + expandVertically(expandFrom = Alignment.Top),
                            exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Top),
                        ) {
                            PanelHeader(
                                title = title,
                                titleColor = tokens.contentColor,
                                navigationIcon = navigationIcon,
                                trailingActions = trailingActions,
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
                            content = content,
                        )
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
        // 标题随路由渐变切换，与内容渐变保持一致，避免瞬切突兀
        AnimatedContent(
            targetState = title,
            transitionSpec = {
                fadeIn(tween(140)) togetherWith fadeOut(tween(90))
            },
            label = "panel_title",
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
        ) { titleText ->
            MiuixText(
                text = titleText,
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
