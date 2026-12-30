package one.only.player.feature.player.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import one.only.player.core.ui.components.CometProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val LOCAL_STALL_DELAY_MS = 300L
private const val NETWORK_STALL_DELAY_MS = 250L
private const val POST_SEEK_DELAY_MS = 400L
private const val POST_SEEK_WINDOW_MS = 800L
private const val COLD_START_DELAY_MS = 450L
private const val MIN_DISPLAY_MS = 400L
private const val COALESCE_WINDOW_MS = 200L
private const val COALESCE_REOPEN_DELAY_MS = 80L

private const val ENTER_DURATION_MS = 220
private const val EXIT_DURATION_MS = 180
private const val MORPH_DURATION_MS = 260

private val STANDALONE_RING_SIZE = 44.dp
private val CENTER_OUTER_RING_SIZE = 74.dp
private val CENTER_REPLACE_RING_SIZE = 40.dp

/** 播放器缓冲指示器展示形态，无底托强调色彗星环在控制器显隐间平滑缩放。 */
internal enum class PlayerBufferingPresentation {
    /** 无控制器或非居中播放键场景（如经典底栏）：44dp 强调色彗星环。 */
    STANDALONE,

    /** 居中极简控制器展开（外环包裹）：74dp 强调色彗星环包裹暂停图标。 */
    CENTERED_OUTER_RING,

    /** 居中极简控制器展开（替换图标）：40dp 强调色彗星环居中替代图标。 */
    CENTERED_REPLACE_ICON,
}

/** 分场景防闪烁缓冲可见性状态机：拖动抑制、宽限延迟、慢起播兜底、最短稳停与短间隔防重闪。 */
@Composable
internal fun rememberPlayerBufferingVisible(
    isBuffering: Boolean,
    hasRenderedFirstFrame: Boolean,
    isNetworkSource: Boolean,
    isSeeking: Boolean,
    isSeekInFlight: Boolean,
    isDebugForcedVisible: Boolean = false,
): Boolean {
    var isVisible by remember { mutableStateOf(false) }
    var shownAtMs by remember { mutableLongStateOf(0L) }
    var hiddenAtMs by remember { mutableLongStateOf(0L) }
    var wasSeeking by remember { mutableStateOf(false) }
    var lastSeekEndedAtMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isSeeking) {
        if (wasSeeking && !isSeeking) {
            lastSeekEndedAtMs = SystemClock.elapsedRealtime()
        }
        wasSeeking = isSeeking
    }

    LaunchedEffect(
        isBuffering,
        hasRenderedFirstFrame,
        isNetworkSource,
        isSeeking,
        isSeekInFlight,
        isDebugForcedVisible,
    ) {
        if (isDebugForcedVisible) {
            if (!isVisible) {
                shownAtMs = SystemClock.elapsedRealtime()
            }
            isVisible = true
            return@LaunchedEffect
        }
        if (isSeeking) {
            if (isVisible) {
                hiddenAtMs = SystemClock.elapsedRealtime()
            }
            isVisible = false
            return@LaunchedEffect
        }
        if (isBuffering) {
            if (isVisible) return@LaunchedEffect
            val now = SystemClock.elapsedRealtime()
            val delayMs = when {
                hiddenAtMs > 0L && now - hiddenAtMs < COALESCE_WINDOW_MS -> COALESCE_REOPEN_DELAY_MS
                !hasRenderedFirstFrame -> COLD_START_DELAY_MS
                isSeekInFlight || (lastSeekEndedAtMs > 0L && now - lastSeekEndedAtMs < POST_SEEK_WINDOW_MS) -> POST_SEEK_DELAY_MS
                isNetworkSource -> NETWORK_STALL_DELAY_MS
                else -> LOCAL_STALL_DELAY_MS
            }
            delay(delayMs)
            shownAtMs = SystemClock.elapsedRealtime()
            isVisible = true
            return@LaunchedEffect
        }
        if (!isVisible) return@LaunchedEffect
        val remainingMs = (MIN_DISPLAY_MS - (SystemClock.elapsedRealtime() - shownAtMs)).coerceAtLeast(0L)
        if (remainingMs > 0L) {
            delay(remainingMs)
        }
        isVisible = false
        hiddenAtMs = SystemClock.elapsedRealtime()
    }

    return isVisible
}

/** 统一同心彗星环浮层：控制器显隐时复用同一实例平滑形变，保持旋转相位连续不断。 */
@Composable
internal fun PlayerBufferingOverlay(
    visible: Boolean,
    presentation: PlayerBufferingPresentation,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = tween(durationMillis = ENTER_DURATION_MS, easing = LinearOutSlowInEasing),
        ) + scaleIn(
            initialScale = 0.88f,
            animationSpec = tween(durationMillis = ENTER_DURATION_MS, easing = LinearOutSlowInEasing),
        ),
        exit = fadeOut(
            animationSpec = tween(durationMillis = EXIT_DURATION_MS, easing = FastOutLinearInEasing),
        ) + scaleOut(
            targetScale = 0.92f,
            animationSpec = tween(durationMillis = EXIT_DURATION_MS, easing = FastOutLinearInEasing),
        ),
        modifier = modifier,
    ) {
        val accentColor = MiuixTheme.colorScheme.primary
        val trackColor = accentColor.copy(alpha = 0.20f)
        val ringSize by animateDpAsState(
            targetValue = when (presentation) {
                PlayerBufferingPresentation.STANDALONE -> STANDALONE_RING_SIZE
                PlayerBufferingPresentation.CENTERED_OUTER_RING -> CENTER_OUTER_RING_SIZE
                PlayerBufferingPresentation.CENTERED_REPLACE_ICON -> CENTER_REPLACE_RING_SIZE
            },
            animationSpec = tween(durationMillis = MORPH_DURATION_MS, easing = FastOutSlowInEasing),
            label = "buffering_ring_size",
        )
        val ringStrokeWidth by animateDpAsState(
            targetValue = when (presentation) {
                PlayerBufferingPresentation.STANDALONE -> 3.8.dp
                PlayerBufferingPresentation.CENTERED_OUTER_RING -> 3.4.dp
                PlayerBufferingPresentation.CENTERED_REPLACE_ICON -> 3.6.dp
            },
            animationSpec = tween(durationMillis = MORPH_DURATION_MS, easing = FastOutSlowInEasing),
            label = "buffering_ring_stroke",
        )
        val indicatorTag = when (presentation) {
            PlayerBufferingPresentation.CENTERED_OUTER_RING -> "indicator_buffering_center_ring"
            PlayerBufferingPresentation.CENTERED_REPLACE_ICON -> "indicator_buffering_center_replace"
            PlayerBufferingPresentation.STANDALONE -> "indicator_buffering_standalone"
        }

        Box(
            modifier = Modifier.testTag(indicatorTag),
            contentAlignment = Alignment.Center,
        ) {
            CometProgressIndicator(
                size = ringSize,
                color = accentColor,
                trackColor = trackColor,
                strokeWidth = ringStrokeWidth,
            )
        }
    }
}
