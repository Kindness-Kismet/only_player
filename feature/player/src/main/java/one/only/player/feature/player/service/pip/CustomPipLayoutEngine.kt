package one.only.player.feature.player.service.pip

import android.graphics.Rect
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import one.only.player.core.model.CustomPictureInPictureStyle

internal enum class DetachedIslandPlacement {
    BELOW,
    ABOVE,
    RIGHT,
    LEFT,
    EMBEDDED,
}

internal data class PipSchemeGeometry(
    val style: CustomPictureInPictureStyle,
    val collapsedWindowRect: Rect,
    val expandedWindowRect: Rect,
    val unionWindowRect: Rect,
    val collapsedVideoWidth: Int,
    val collapsedVideoHeight: Int,
    val expandedVideoWidth: Int,
    val expandedVideoHeight: Int,
    val isDockSideMode: Boolean = false,
    val isMicroExpandFullSpan: Boolean = false,
    val detachedPlacement: DetachedIslandPlacement = DetachedIslandPlacement.BELOW,
    val detachedVideoOffsetX: Int = 0,
    val detachedVideoOffsetY: Int = 0,
    val detachedIslandOffsetX: Int = 0,
    val detachedIslandOffsetY: Int = 0,
)

internal object CustomPipMetrics {
    const val VIDEO_ASPECT = 16f / 9f
    const val DEFAULT_VIDEO_WIDTH_DP = 268
    const val MIN_VIDEO_WIDTH_DP = 176
    const val SCREEN_MARGIN_DP = 10
    const val CARD_CORNER_RADIUS_DP = 20
    const val HUD_EXPANDED_CORNER_RADIUS_DP = 22
    const val ISLAND_CORNER_RADIUS_DP = 22
    const val SIDE_ISLAND_CORNER_RADIUS_DP = 24
    const val DOCK_BOTTOM_HEIGHT_DP = 58
    const val DOCK_SIDE_WIDTH_DP = 52
    const val MICRO_EXPAND_MIN_TARGET_DP = 224
    const val MICRO_EXPAND_FULL_SPAN_THRESHOLD_DP = 6
    const val MICRO_EXPAND_RATIO = 0.16f
    const val ISLAND_HORIZONTAL_HEIGHT_DP = 54
    const val ISLAND_SIDE_WIDTH_DP = 48
    const val ISLAND_GAP_DP = 8
    const val SHUTTER_TOP_HEIGHT_DP = 34
    const val SHUTTER_BOTTOM_HEIGHT_DP = 42
    const val SHUTTER_TOTAL_WINGS_DP = SHUTTER_TOP_HEIGHT_DP + SHUTTER_BOTTOM_HEIGHT_DP
    const val SHUTTER_EXPAND_MIN_WIDTH_DP = 304
    const val SHUTTER_MIN_VIDEO_HEIGHT_DP = 100
    const val TIME_LABEL_MIN_WIDTH_DP = 232
    const val PASSIVE_BAR_HEIGHT_DP = 3
}

internal object CustomPipLayoutEngine {

    fun safeBounds(
        screenBounds: Rect,
        insetLeft: Int,
        insetTop: Int,
        insetRight: Int,
        insetBottom: Int,
        density: Float,
    ): Rect {
        val margin = dp(CustomPipMetrics.SCREEN_MARGIN_DP, density)
        val left = screenBounds.left + insetLeft + margin
        val top = screenBounds.top + insetTop + margin
        val right = (screenBounds.right - insetRight - margin).coerceAtLeast(left + 1)
        val bottom = (screenBounds.bottom - insetBottom - margin).coerceAtLeast(top + 1)
        return Rect(left, top, right, bottom)
    }

    fun maxVideoWidth(
        safeBounds: Rect,
        density: Float,
    ): Int {
        val minW = dp(CustomPipMetrics.MIN_VIDEO_WIDTH_DP, density)
        val maxByWidth = safeBounds.width()
        val maxByHeight = floor(safeBounds.height() * CustomPipMetrics.VIDEO_ASPECT).toInt()
        return min(maxByWidth, maxByHeight).coerceAtLeast(minW)
    }

    fun clampVideoWidth(
        desiredWidth: Int,
        safeBounds: Rect,
        density: Float,
    ): Int {
        val minW = dp(CustomPipMetrics.MIN_VIDEO_WIDTH_DP, density)
        val maxW = maxVideoWidth(safeBounds, density)
        return desiredWidth.coerceIn(minW, maxW)
    }

    fun computeGeometry(
        style: CustomPictureInPictureStyle,
        safeBounds: Rect,
        userVideoWidthPx: Int,
        anchorVideoX: Int,
        anchorVideoY: Int,
        density: Float,
    ): PipSchemeGeometry {
        val maxW = maxVideoWidth(safeBounds, density)
        val userW = clampVideoWidth(userVideoWidthPx, safeBounds, density)
        val userH = videoHeightFor(userW)
        val clampedVideoX = clampCoordinate(anchorVideoX, safeBounds.left, safeBounds.right - userW)
        val clampedVideoY = clampCoordinate(anchorVideoY, safeBounds.top, safeBounds.bottom - userH)

        return when (style) {
            CustomPictureInPictureStyle.DOCK_MORPH -> computeDockMorph(
                safeBounds = safeBounds,
                videoW = userW,
                videoH = userH,
                videoX = clampedVideoX,
                videoY = clampedVideoY,
                density = density,
            )

            CustomPictureInPictureStyle.MICRO_EXPAND_HUD -> computeMicroExpandHud(
                safeBounds = safeBounds,
                maxW = maxW,
                userW = userW,
                userH = userH,
                videoX = clampedVideoX,
                videoY = clampedVideoY,
                density = density,
            )

            CustomPictureInPictureStyle.DETACHED_ISLAND -> computeDetachedIsland(
                safeBounds = safeBounds,
                videoW = userW,
                videoH = userH,
                videoX = clampedVideoX,
                videoY = clampedVideoY,
                density = density,
            )

            CustomPictureInPictureStyle.SPLIT_SHUTTER -> computeSplitShutter(
                safeBounds = safeBounds,
                maxW = maxW,
                userW = userW,
                userH = userH,
                videoX = clampedVideoX,
                videoY = clampedVideoY,
                density = density,
            )
        }
    }

    private fun computeDockMorph(
        safeBounds: Rect,
        videoW: Int,
        videoH: Int,
        videoX: Int,
        videoY: Int,
        density: Float,
    ): PipSchemeGeometry {
        val bottomDockH = dp(CustomPipMetrics.DOCK_BOTTOM_HEIGHT_DP, density)
        val sideDockW = dp(CustomPipMetrics.DOCK_SIDE_WIDTH_DP, density)
        val isSideMode = (videoH + bottomDockH > safeBounds.height()) &&
            (videoW + sideDockW <= safeBounds.width())

        val collapsedRect = Rect(videoX, videoY, videoX + videoW, videoY + videoH)
        val expandedW = if (isSideMode) videoW + sideDockW else videoW
        val expandedH = if (isSideMode) videoH else (videoH + bottomDockH).coerceAtMost(safeBounds.height())
        val expandedX = clampCoordinate(videoX, safeBounds.left, safeBounds.right - expandedW)
        val expandedY = clampCoordinate(videoY, safeBounds.top, safeBounds.bottom - expandedH)
        val expandedRect = Rect(expandedX, expandedY, expandedX + expandedW, expandedY + expandedH)

        return PipSchemeGeometry(
            style = CustomPictureInPictureStyle.DOCK_MORPH,
            collapsedWindowRect = collapsedRect,
            expandedWindowRect = expandedRect,
            unionWindowRect = unionRect(collapsedRect, expandedRect),
            collapsedVideoWidth = videoW,
            collapsedVideoHeight = videoH,
            expandedVideoWidth = videoW,
            expandedVideoHeight = videoH,
            isDockSideMode = isSideMode,
        )
    }

    private fun computeMicroExpandHud(
        safeBounds: Rect,
        maxW: Int,
        userW: Int,
        userH: Int,
        videoX: Int,
        videoY: Int,
        density: Float,
    ): PipSchemeGeometry {
        val headroom = (maxW - userW).coerceAtLeast(0)
        val fullSpanThreshold = dp(CustomPipMetrics.MICRO_EXPAND_FULL_SPAN_THRESHOLD_DP, density)
        val isFullSpan = headroom <= fullSpanThreshold
        val expandedW = if (isFullSpan) {
            userW
        } else {
            val minTarget = dp(CustomPipMetrics.MICRO_EXPAND_MIN_TARGET_DP, density)
            val desiredBoost = max(
                (userW * CustomPipMetrics.MICRO_EXPAND_RATIO).roundToInt(),
                (minTarget - userW).coerceAtLeast(0),
            ).coerceAtLeast(1)
            val smoothRatio = (headroom.toFloat() / (desiredBoost * 1.25f)).coerceIn(0f, 1f)
            val actualBoost = min(headroom, (desiredBoost * (0.35f + 0.65f * smoothRatio)).roundToInt())
            min(maxW, userW + actualBoost)
        }
        val expandedH = videoHeightFor(expandedW).coerceAtMost(safeBounds.height())
        val collapsedRect = Rect(videoX, videoY, videoX + userW, videoY + userH)
        val rawExpandedX = videoX - (expandedW - userW) / 2
        val rawExpandedY = videoY - (expandedH - userH) / 2
        val expandedX = clampCoordinate(rawExpandedX, safeBounds.left, safeBounds.right - expandedW)
        val expandedY = clampCoordinate(rawExpandedY, safeBounds.top, safeBounds.bottom - expandedH)
        val expandedRect = Rect(expandedX, expandedY, expandedX + expandedW, expandedY + expandedH)

        return PipSchemeGeometry(
            style = CustomPictureInPictureStyle.MICRO_EXPAND_HUD,
            collapsedWindowRect = collapsedRect,
            expandedWindowRect = expandedRect,
            unionWindowRect = unionRect(collapsedRect, expandedRect),
            collapsedVideoWidth = userW,
            collapsedVideoHeight = userH,
            expandedVideoWidth = expandedW,
            expandedVideoHeight = expandedH,
            isMicroExpandFullSpan = isFullSpan,
        )
    }

    private fun computeDetachedIsland(
        safeBounds: Rect,
        videoW: Int,
        videoH: Int,
        videoX: Int,
        videoY: Int,
        density: Float,
    ): PipSchemeGeometry {
        val islandH = dp(CustomPipMetrics.ISLAND_HORIZONTAL_HEIGHT_DP, density)
        val sidePillW = dp(CustomPipMetrics.ISLAND_SIDE_WIDTH_DP, density)
        val gap = dp(CustomPipMetrics.ISLAND_GAP_DP, density)
        val verticalExtra = islandH + gap
        val horizontalExtra = sidePillW + gap
        val collapsedRect = Rect(videoX, videoY, videoX + videoW, videoY + videoH)

        if (videoH + verticalExtra <= safeBounds.height()) {
            val spaceBelow = safeBounds.bottom - (videoY + videoH)
            val spaceAbove = videoY - safeBounds.top
            val isFlipUp = spaceBelow < verticalExtra && spaceAbove >= spaceBelow
            if (isFlipUp) {
                val topY = (videoY - verticalExtra).coerceAtLeast(safeBounds.top)
                val adjustedVideoY = topY + verticalExtra
                val expandedRect = Rect(videoX, topY, videoX + videoW, adjustedVideoY + videoH)
                return PipSchemeGeometry(
                    style = CustomPictureInPictureStyle.DETACHED_ISLAND,
                    collapsedWindowRect = collapsedRect,
                    expandedWindowRect = expandedRect,
                    unionWindowRect = unionRect(collapsedRect, expandedRect),
                    collapsedVideoWidth = videoW,
                    collapsedVideoHeight = videoH,
                    expandedVideoWidth = videoW,
                    expandedVideoHeight = videoH,
                    detachedPlacement = DetachedIslandPlacement.ABOVE,
                    detachedVideoOffsetX = 0,
                    detachedVideoOffsetY = verticalExtra,
                    detachedIslandOffsetX = 0,
                    detachedIslandOffsetY = 0,
                )
            }
            val topY = clampCoordinate(videoY, safeBounds.top, safeBounds.bottom - (videoH + verticalExtra))
            val expandedRect = Rect(videoX, topY, videoX + videoW, topY + videoH + verticalExtra)
            return PipSchemeGeometry(
                style = CustomPictureInPictureStyle.DETACHED_ISLAND,
                collapsedWindowRect = collapsedRect,
                expandedWindowRect = expandedRect,
                unionWindowRect = unionRect(collapsedRect, expandedRect),
                collapsedVideoWidth = videoW,
                collapsedVideoHeight = videoH,
                expandedVideoWidth = videoW,
                expandedVideoHeight = videoH,
                detachedPlacement = DetachedIslandPlacement.BELOW,
                detachedVideoOffsetX = 0,
                detachedVideoOffsetY = 0,
                detachedIslandOffsetX = 0,
                detachedIslandOffsetY = videoH + gap,
            )
        }

        if (videoW + horizontalExtra <= safeBounds.width()) {
            val spaceRight = safeBounds.right - (videoX + videoW)
            val spaceLeft = videoX - safeBounds.left
            val isFlipLeft = spaceRight < horizontalExtra && spaceLeft >= spaceRight
            if (isFlipLeft) {
                val leftX = (videoX - horizontalExtra).coerceAtLeast(safeBounds.left)
                val adjustedVideoX = leftX + horizontalExtra
                val expandedRect = Rect(leftX, videoY, adjustedVideoX + videoW, videoY + videoH)
                return PipSchemeGeometry(
                    style = CustomPictureInPictureStyle.DETACHED_ISLAND,
                    collapsedWindowRect = collapsedRect,
                    expandedWindowRect = expandedRect,
                    unionWindowRect = unionRect(collapsedRect, expandedRect),
                    collapsedVideoWidth = videoW,
                    collapsedVideoHeight = videoH,
                    expandedVideoWidth = videoW,
                    expandedVideoHeight = videoH,
                    detachedPlacement = DetachedIslandPlacement.LEFT,
                    detachedVideoOffsetX = horizontalExtra,
                    detachedVideoOffsetY = 0,
                    detachedIslandOffsetX = 0,
                    detachedIslandOffsetY = 0,
                )
            }
            val leftX = clampCoordinate(videoX, safeBounds.left, safeBounds.right - (videoW + horizontalExtra))
            val expandedRect = Rect(leftX, videoY, leftX + videoW + horizontalExtra, videoY + videoH)
            return PipSchemeGeometry(
                style = CustomPictureInPictureStyle.DETACHED_ISLAND,
                collapsedWindowRect = collapsedRect,
                expandedWindowRect = expandedRect,
                unionWindowRect = unionRect(collapsedRect, expandedRect),
                collapsedVideoWidth = videoW,
                collapsedVideoHeight = videoH,
                expandedVideoWidth = videoW,
                expandedVideoHeight = videoH,
                detachedPlacement = DetachedIslandPlacement.RIGHT,
                detachedVideoOffsetX = 0,
                detachedVideoOffsetY = 0,
                detachedIslandOffsetX = videoW + gap,
                detachedIslandOffsetY = 0,
            )
        }

        // 横屏同时满高且满宽时退回画面内嵌胶囊，确保控件始终可见可点。
        return PipSchemeGeometry(
            style = CustomPictureInPictureStyle.DETACHED_ISLAND,
            collapsedWindowRect = collapsedRect,
            expandedWindowRect = Rect(collapsedRect),
            unionWindowRect = Rect(collapsedRect),
            collapsedVideoWidth = videoW,
            collapsedVideoHeight = videoH,
            expandedVideoWidth = videoW,
            expandedVideoHeight = videoH,
            detachedPlacement = DetachedIslandPlacement.EMBEDDED,
        )
    }

    private fun computeSplitShutter(
        safeBounds: Rect,
        maxW: Int,
        userW: Int,
        userH: Int,
        videoX: Int,
        videoY: Int,
        density: Float,
    ): PipSchemeGeometry {
        val topWingH = dp(CustomPipMetrics.SHUTTER_TOP_HEIGHT_DP, density)
        val totalWingsH = dp(CustomPipMetrics.SHUTTER_TOTAL_WINGS_DP, density)
        val minVideoH = dp(CustomPipMetrics.SHUTTER_MIN_VIDEO_HEIGHT_DP, density)
        val expandMinW = dp(CustomPipMetrics.SHUTTER_EXPAND_MIN_WIDTH_DP, density)

        val maxVideoHForShutter = (safeBounds.height() - totalWingsH).coerceAtLeast(minVideoH)
        val maxWForShutter = min(
            maxW,
            floor(maxVideoHForShutter * CustomPipMetrics.VIDEO_ASPECT).toInt(),
        ).coerceAtLeast(dp(CustomPipMetrics.MIN_VIDEO_WIDTH_DP, density))
        val expandedW = min(maxWForShutter, max(userW, min(expandMinW, maxWForShutter)))
        val expandedVideoH = videoHeightFor(expandedW).coerceAtMost(maxVideoHForShutter)
        val expandedTotalH = (expandedVideoH + totalWingsH).coerceAtMost(safeBounds.height())

        val collapsedRect = Rect(videoX, videoY, videoX + userW, videoY + userH)
        val rawExpandedX = videoX - (expandedW - userW) / 2
        val rawExpandedY = videoY - topWingH - (expandedVideoH - userH) / 2
        val expandedX = clampCoordinate(rawExpandedX, safeBounds.left, safeBounds.right - expandedW)
        val expandedY = clampCoordinate(rawExpandedY, safeBounds.top, safeBounds.bottom - expandedTotalH)
        val expandedRect = Rect(expandedX, expandedY, expandedX + expandedW, expandedY + expandedTotalH)

        return PipSchemeGeometry(
            style = CustomPictureInPictureStyle.SPLIT_SHUTTER,
            collapsedWindowRect = collapsedRect,
            expandedWindowRect = expandedRect,
            unionWindowRect = unionRect(collapsedRect, expandedRect),
            collapsedVideoWidth = userW,
            collapsedVideoHeight = userH,
            expandedVideoWidth = expandedW,
            expandedVideoHeight = expandedVideoH,
        )
    }

    fun videoHeightFor(widthPx: Int): Int = (widthPx / CustomPipMetrics.VIDEO_ASPECT).roundToInt().coerceAtLeast(1)

    private fun unionRect(
        first: Rect,
        second: Rect,
    ): Rect = Rect(
        min(first.left, second.left),
        min(first.top, second.top),
        max(first.right, second.right),
        max(first.bottom, second.bottom),
    )

    private fun clampCoordinate(
        value: Int,
        minValue: Int,
        maxValue: Int,
    ): Int {
        if (maxValue < minValue) return minValue
        return value.coerceIn(minValue, maxValue)
    }

    private fun dp(
        value: Int,
        density: Float,
    ): Int = (value * density).roundToInt()
}
