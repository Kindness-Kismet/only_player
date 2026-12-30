package one.only.player.core.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

const val DEFAULT_LOADING_SHOW_DELAY_MILLIS = 250L
const val DEFAULT_LOADING_MIN_DISPLAY_MILLIS = 500L

/** 页面级加载展示阶段，兼顾秒开不闪与出现后稳停。 */
enum class LoadingDisplayState {
    /** 延迟宽限期：暂不显示圆环，避免快请求一闪而过。 */
    HOLD,

    /** 展示加载圆环，并保证最短停留时长。 */
    LOADING,

    /** 可展示实际内容、空态或错误态。 */
    CONTENT,
}

/**
 * 两段式防闪烁加载状态：
 * - 耗时 < [showDelayMillis] 时直接进入 [LoadingDisplayState.CONTENT]，不出现圆环也不额外等待；
 * - 超过 [showDelayMillis] 后展示圆环，且至少保持 [minDisplayMillis] 再切出。
 */
@Composable
fun rememberDelayedLoadingState(
    isLoading: Boolean,
    showDelayMillis: Long = DEFAULT_LOADING_SHOW_DELAY_MILLIS,
    minDisplayMillis: Long = DEFAULT_LOADING_MIN_DISPLAY_MILLIS,
): LoadingDisplayState {
    var displayState by remember {
        mutableStateOf(if (isLoading) LoadingDisplayState.HOLD else LoadingDisplayState.CONTENT)
    }
    var shownAtMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isLoading, showDelayMillis, minDisplayMillis) {
        if (isLoading) {
            when (displayState) {
                LoadingDisplayState.LOADING -> return@LaunchedEffect
                LoadingDisplayState.CONTENT, LoadingDisplayState.HOLD -> {
                    displayState = LoadingDisplayState.HOLD
                    if (showDelayMillis > 0L) {
                        delay(showDelayMillis)
                    }
                    shownAtMillis = SystemClock.elapsedRealtime()
                    displayState = LoadingDisplayState.LOADING
                }
            }
            return@LaunchedEffect
        }

        when (displayState) {
            LoadingDisplayState.CONTENT -> return@LaunchedEffect
            LoadingDisplayState.HOLD -> {
                displayState = LoadingDisplayState.CONTENT
            }
            LoadingDisplayState.LOADING -> {
                val elapsedMillis = SystemClock.elapsedRealtime() - shownAtMillis
                val remainingMillis = (minDisplayMillis - elapsedMillis).coerceAtLeast(0L)
                if (remainingMillis > 0L) {
                    delay(remainingMillis)
                }
                displayState = LoadingDisplayState.CONTENT
            }
        }
    }

    return displayState
}

/** 统一的页面级加载态：Miuix 圆环 + 可选说明文字，视觉重心与 [MediaMessageState] 对齐。 */
@Composable
fun AppLoadingState(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    message: String? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    bottomVisualBalancePadding: Dp = 56.dp,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            // 底部留白与空态/失败态保持一致，切换时重心不跳动。
            .padding(
                start = 28.dp,
                top = 24.dp,
                end = 28.dp,
                bottom = bottomVisualBalancePadding,
            ),
        verticalArrangement = verticalArrangement,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CometProgressIndicator(
            size = 34.dp,
            strokeWidth = 3.5.dp,
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
