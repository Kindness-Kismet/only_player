package one.only.player.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.unit.IntSize
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberVolumeAndBrightnessGestureState(
    volumeState: VolumeState,
    brightnessState: BrightnessState,
    isVolumeGestureEnabled: Boolean,
    isBrightnessGestureEnabled: Boolean,
    volumeGestureSensitivity: Float,
    brightnessGestureSensitivity: Float,
): VolumeAndBrightnessGestureState {
    val coroutineScope = rememberCoroutineScope()
    val volumeAndBrightnessGestureState = remember(volumeState, brightnessState) {
        VolumeAndBrightnessGestureState(
            volumeState = volumeState,
            brightnessState = brightnessState,
            isVolumeGestureEnabled = isVolumeGestureEnabled,
            isBrightnessGestureEnabled = isBrightnessGestureEnabled,
            volumeGestureSensitivity = volumeGestureSensitivity,
            brightnessGestureSensitivity = brightnessGestureSensitivity,
            coroutineScope = coroutineScope,
        )
    }
    return volumeAndBrightnessGestureState
}

@Stable
class VolumeAndBrightnessGestureState(
    private val volumeState: VolumeState,
    private val brightnessState: BrightnessState,
    private val isVolumeGestureEnabled: Boolean = true,
    private val isBrightnessGestureEnabled: Boolean = true,
    private val volumeGestureSensitivity: Float,
    private val brightnessGestureSensitivity: Float,
    private val coroutineScope: CoroutineScope,
) {
    var activeGesture: VerticalGesture? by mutableStateOf(null)
        private set

    var isDragging: Boolean by mutableStateOf(false)
        private set

    var volumeChangePercentage: Int by mutableIntStateOf(0)
        private set

    var brightnessChangePercentage: Int by mutableIntStateOf(0)
        private set

    private var startingY = 0f
    private var startVolumePercentage = 0
    private var startBrightnessPercentage = 0
    private var job: Job? = null

    fun onDragStart(offset: Offset, size: IntSize) {
        val viewCenterX = size.width / 2
        job?.cancel()
        val active = when {
            offset.x < viewCenterX -> VerticalGesture.BRIGHTNESS.takeIf { isBrightnessGestureEnabled }
            else -> VerticalGesture.VOLUME.takeIf { isVolumeGestureEnabled }
        }
        activeGesture = active
        isDragging = active != null
        startingY = offset.y
        startVolumePercentage = volumeState.volumePercentage
        startBrightnessPercentage = brightnessState.brightnessPercentage
    }

    fun onDrag(change: PointerInputChange, dragAmount: Float) {
        val activeGesture = activeGesture ?: return
        if (change.isConsumed) return

        when (activeGesture) {
            VerticalGesture.VOLUME -> {
                val maxVolumePercentage = volumeState.maxVolumePercentage
                val volumeChange = (startingY - change.position.y) * (volumeGestureSensitivity / 10)
                val newVolume = startVolumePercentage + volumeChange.toInt()
                volumeChangePercentage = (newVolume - startVolumePercentage).coerceIn(
                    minimumValue = 0 - startVolumePercentage,
                    maximumValue = maxVolumePercentage - startVolumePercentage,
                )
                brightnessChangePercentage = 0
                volumeState.updateVolumePercentage(newVolume)
            }

            VerticalGesture.BRIGHTNESS -> {
                val brightnessChange = (startingY - change.position.y) * (brightnessGestureSensitivity / 10)
                val newBrightness = startBrightnessPercentage + brightnessChange.toInt()
                brightnessChangePercentage = (newBrightness - startBrightnessPercentage).coerceIn(
                    minimumValue = 0 - startBrightnessPercentage,
                    maximumValue = MAX_BRIGHTNESS_PERCENTAGE - startBrightnessPercentage,
                )
                volumeChangePercentage = 0
                brightnessState.updateBrightnessPercentage(newBrightness)
            }
        }
    }

    fun onDragEnd() {
        isDragging = false
        startingY = 0f
        startVolumePercentage = 0
        startBrightnessPercentage = 0
        scheduleAutoHide()
    }

    fun onDirectDragStart(gesture: VerticalGesture) {
        job?.cancel()
        activeGesture = gesture
        isDragging = true
        volumeChangePercentage = 0
        brightnessChangePercentage = 0
    }

    fun onDirectValueChange(gesture: VerticalGesture, targetPercentage: Int) {
        job?.cancel()
        activeGesture = gesture
        isDragging = true
        when (gesture) {
            VerticalGesture.VOLUME -> {
                volumeState.updateVolumePercentage(targetPercentage)
            }

            VerticalGesture.BRIGHTNESS -> {
                brightnessState.updateBrightnessPercentage(targetPercentage)
            }
        }
    }

    fun onDirectDragEnd() {
        isDragging = false
        scheduleAutoHide()
    }

    fun dismiss() {
        job?.cancel()
        job = null
        activeGesture = null
        isDragging = false
        startingY = 0f
        startVolumePercentage = 0
        startBrightnessPercentage = 0
        volumeChangePercentage = 0
        brightnessChangePercentage = 0
    }

    private fun scheduleAutoHide() {
        job?.cancel()
        job = coroutineScope.launch {
            delay(AUTO_HIDE_DELAY)
            activeGesture = null
            volumeChangePercentage = 0
            brightnessChangePercentage = 0
        }
    }

    companion object {
        private const val MAX_BRIGHTNESS_PERCENTAGE = 100
        private val AUTO_HIDE_DELAY = 1.8.seconds
    }
}

enum class VerticalGesture {
    VOLUME,
    BRIGHTNESS,
}
