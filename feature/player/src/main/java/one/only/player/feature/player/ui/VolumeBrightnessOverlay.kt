package one.only.player.feature.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import one.only.player.core.model.VolumeBrightnessBarStyle
import one.only.player.core.ui.components.VolumeBrightnessIndicator
import one.only.player.core.ui.components.VolumeBrightnessIndicatorKind
import one.only.player.feature.player.state.VerticalGesture

@Composable
internal fun VolumeBrightnessOverlay(
    style: VolumeBrightnessBarStyle,
    activeGesture: VerticalGesture?,
    isDragging: Boolean,
    volumePercentage: Int,
    maxVolumePercentage: Int,
    brightnessPercentage: Int,
    onDirectDragStart: (VerticalGesture) -> Unit,
    onDirectValueChange: (VerticalGesture, Int) -> Unit,
    onDirectDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (style) {
        VolumeBrightnessBarStyle.TOP_PILL,
        VolumeBrightnessBarStyle.MD3_EXPRESSIVE,
        -> TopCenteredVolumeBrightnessOverlay(
            style = style,
            activeGesture = activeGesture,
            isDragging = isDragging,
            volumePercentage = volumePercentage,
            maxVolumePercentage = maxVolumePercentage,
            brightnessPercentage = brightnessPercentage,
            onDirectDragStart = onDirectDragStart,
            onDirectValueChange = onDirectValueChange,
            onDirectDragEnd = onDirectDragEnd,
            modifier = modifier,
        )

        VolumeBrightnessBarStyle.MECHANICAL_DIAL -> EdgeDialVolumeBrightnessOverlay(
            activeGesture = activeGesture,
            isDragging = isDragging,
            volumePercentage = volumePercentage,
            maxVolumePercentage = maxVolumePercentage,
            brightnessPercentage = brightnessPercentage,
            onDirectDragStart = onDirectDragStart,
            onDirectValueChange = onDirectValueChange,
            onDirectDragEnd = onDirectDragEnd,
            modifier = modifier,
        )
    }
}

@Composable
private fun TopCenteredVolumeBrightnessOverlay(
    style: VolumeBrightnessBarStyle,
    activeGesture: VerticalGesture?,
    isDragging: Boolean,
    volumePercentage: Int,
    maxVolumePercentage: Int,
    brightnessPercentage: Int,
    onDirectDragStart: (VerticalGesture) -> Unit,
    onDirectValueChange: (VerticalGesture, Int) -> Unit,
    onDirectDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 退出动画期间保留最后一次手势类型，避免淡出瞬间图标与数值跳变。
    var lastGesture by remember { mutableStateOf(VerticalGesture.VOLUME) }
    if (activeGesture != null) {
        lastGesture = activeGesture
    }
    val kind = when (lastGesture) {
        VerticalGesture.VOLUME -> VolumeBrightnessIndicatorKind.VOLUME
        VerticalGesture.BRIGHTNESS -> VolumeBrightnessIndicatorKind.BRIGHTNESS
    }
    val value = if (kind == VolumeBrightnessIndicatorKind.VOLUME) volumePercentage else brightnessPercentage
    val maxValue = if (kind == VolumeBrightnessIndicatorKind.VOLUME) maxVolumePercentage else 100

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = 18.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = activeGesture != null,
            enter = fadeIn(tween(170)) +
                slideInVertically(tween(200)) { -it / 3 } +
                scaleIn(tween(200), initialScale = 0.94f),
            exit = fadeOut(tween(160)) +
                slideOutVertically(tween(160)) { -it / 3 } +
                scaleOut(tween(160), targetScale = 0.95f),
        ) {
            VolumeBrightnessIndicator(
                style = style,
                kind = kind,
                value = value,
                maxValue = maxValue,
                isDragging = isDragging,
                onDragStart = { onDirectDragStart(lastGesture) },
                onValueChange = { target -> onDirectValueChange(lastGesture, target) },
                onDragEnd = onDirectDragEnd,
            )
        }
    }
}

@Composable
private fun EdgeDialVolumeBrightnessOverlay(
    activeGesture: VerticalGesture?,
    isDragging: Boolean,
    volumePercentage: Int,
    maxVolumePercentage: Int,
    brightnessPercentage: Int,
    onDirectDragStart: (VerticalGesture) -> Unit,
    onDirectValueChange: (VerticalGesture, Int) -> Unit,
    onDirectDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeHorizontalInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val isLeftDetached = safeHorizontalInsets.getLeft(density, layoutDirection) > 0
    val isRightDetached = safeHorizontalInsets.getRight(density, layoutDirection) > 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(safeHorizontalInsets),
    ) {
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.CenterStart),
            visible = activeGesture == VerticalGesture.VOLUME,
            enter = fadeIn(tween(160)) + slideInHorizontally(tween(200)) { -it / 2 },
            exit = fadeOut(tween(150)) + slideOutHorizontally(tween(160)) { -it / 2 },
        ) {
            VolumeBrightnessIndicator(
                style = VolumeBrightnessBarStyle.MECHANICAL_DIAL,
                kind = VolumeBrightnessIndicatorKind.VOLUME,
                value = volumePercentage,
                maxValue = maxVolumePercentage,
                isDragging = isDragging,
                isDetachedFromEdge = isLeftDetached,
                onDragStart = { onDirectDragStart(VerticalGesture.VOLUME) },
                onValueChange = { target -> onDirectValueChange(VerticalGesture.VOLUME, target) },
                onDragEnd = onDirectDragEnd,
            )
        }

        AnimatedVisibility(
            modifier = Modifier.align(Alignment.CenterEnd),
            visible = activeGesture == VerticalGesture.BRIGHTNESS,
            enter = fadeIn(tween(160)) + slideInHorizontally(tween(200)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutHorizontally(tween(160)) { it / 2 },
        ) {
            VolumeBrightnessIndicator(
                style = VolumeBrightnessBarStyle.MECHANICAL_DIAL,
                kind = VolumeBrightnessIndicatorKind.BRIGHTNESS,
                value = brightnessPercentage,
                maxValue = 100,
                isDragging = isDragging,
                isDetachedFromEdge = isRightDetached,
                onDragStart = { onDirectDragStart(VerticalGesture.BRIGHTNESS) },
                onValueChange = { target -> onDirectValueChange(VerticalGesture.BRIGHTNESS, target) },
                onDragEnd = onDirectDragEnd,
            )
        }
    }
}
