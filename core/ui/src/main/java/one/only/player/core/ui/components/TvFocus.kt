package one.only.player.core.ui.components

import android.content.res.Configuration
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import one.only.player.core.ui.navigation.LocalIsNavEntryCovered
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 当前设备是否处于电视 UI 模式，用于隔离遥控器专属焦点行为。 */
@Composable
fun isTvDevice(): Boolean {
    val uiMode = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK
    return uiMode == Configuration.UI_MODE_TYPE_TELEVISION
}

/**
 * 遥控器焦点反显，仅电视设备生效。
 *
 * Miuix 偏好组件只画按压态，不画焦点态；本 Modifier 在获焦时叠加描边与淡色底。
 * 须置于组件的 `clickable` / `combinedClickable` 之前，且与其处于同一布局节点。
 */
@Composable
fun Modifier.tvFocusRing(
    enabled: Boolean? = null,
    shape: Shape = RoundedCornerShape(14.dp),
    borderWidth: Dp = 3.dp,
    color: Color? = null,
): Modifier {
    val active = enabled ?: isTvDevice()
    if (!active) return this

    var isFocused by remember { mutableStateOf(false) }
    val ringColor = color ?: MiuixTheme.colorScheme.primary
    val fillColor = ringColor.copy(alpha = 0.16f)

    return this
        .onFocusChanged { isFocused = it.isFocused }
        .then(
            if (isFocused) {
                Modifier
                    .background(color = fillColor, shape = shape)
                    .border(width = borderWidth, color = ringColor, shape = shape)
            } else {
                Modifier
            },
        )
}

/**
 * 列表容器在电视上进入页面时把焦点落到首个可聚焦子项。
 *
 * 用 1 dp 隐形锚点先获焦再向下移动一次，避免焦点停在容器上导致几何搜索跑偏。
 * 非电视设备不添加焦点节点，也不请求焦点。
 */
@Composable
fun TvInitialFocusColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isTv = isTvDevice()
    // 锚点与底部陷阱属于 Focusability.Always，被覆盖时须主动移除，避免进入焦点搜索。
    val isCovered = LocalIsNavEntryCovered.current
    val active = isTv && !isCovered
    val anchorRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // 从子页返回时重置锚点，重新落焦到首项。
    var anchorAlive by remember(isCovered) { mutableStateOf(true) }

    if (isTv) {
        LaunchedEffect(isCovered) {
            if (isCovered) return@LaunchedEffect
            // 等首帧布局完成，`FocusRequester` 才绑定到节点
            withFrameNanos { }
            val anchorFocused = runCatching { anchorRequester.requestFocus() }.isSuccess
            if (anchorFocused) {
                withFrameNanos { }
                focusManager.moveFocus(FocusDirection.Down)
                anchorAlive = false
            }
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
    ) {
        if (active && anchorAlive) {
            Box(
                modifier = Modifier
                    .size(1.dp)
                    .focusRequester(anchorRequester)
                    .focusable(),
            )
        }
        content()
        if (active) {
            TvFocusBottomTrap()
        }
    }
}

/**
 * 列表末尾的焦点陷阱，阻止 `DPAD_DOWN` 跳出到根底栏。
 *
 * 底栏是分页的兄弟节点，滚动到底时几何搜索会越过列表命中底栏。
 * 用真实焦点目标而非 `focusProperties` 提示，落焦后立即把焦点移回最后一行。
 */
@Composable
private fun TvFocusBottomTrap() {
    val focusManager = LocalFocusManager.current
    // 焦点回调可能发生在组合应用期间，同步 `moveFocus` 会触发未应用组合的搜索异常；
    // 先记状态，顺延到组合应用完成后再移动。

    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (isFocused) {
            focusManager.moveFocus(FocusDirection.Up)
        }
    }
    Box(
        modifier = Modifier
            .size(1.dp)
            .onFocusChanged { state -> isFocused = state.isFocused }
            .focusable(),
    )
}

/**
 * 为 Miuix 数值条补上电视焦点节点与 `DPAD_LEFT` / `DPAD_RIGHT` 步进。
 *
 * `SliderPreference` 与 `Slider` 无 `FocusTarget`，遥控器遍历会跳过整行。
 * 消费左右键可短路 View 层方向键导航；上下键不消费，照常移动焦点。
 *
 * 约束：`focusable()` 为 `Focusability.Always`，须在页面被覆盖时移除节点；
 * `onPreviewKeyEvent` 须置于 `focusable()` 之后，`onValueChangeFinished` 延后一帧提交。
 */
@Composable
fun Modifier.tvSliderFocus(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
): Modifier {
    val isCovered = LocalIsNavEntryCovered.current
    if (!enabled || !isTvDevice() || isCovered) return this

    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentFinished by rememberUpdatedState(onValueChangeFinished)
    val step = remember(valueRange, steps) { tvSliderKeyStep(valueRange, steps) }
    // 长按/连按时 `value` 的重组可能滞后一帧，用 pendingValue 保证连续步进不丢。
    var pendingValue by remember { mutableFloatStateOf(Float.NaN) }
    var keyboardSteps by remember { mutableIntStateOf(0) }

    LaunchedEffect(value) { pendingValue = Float.NaN }
    LaunchedEffect(keyboardSteps) {
        if (keyboardSteps == 0) return@LaunchedEffect
        withFrameNanos { }
        currentFinished?.invoke()
    }

    return this
        .tvFocusRing()
        .focusable()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val direction = when (event.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> return@onPreviewKeyEvent false
            }
            if (step <= 0f) return@onPreviewKeyEvent true
            val start = valueRange.start
            val end = valueRange.endInclusive
            val base = if (pendingValue.isNaN()) currentValue else pendingValue
            val ticks = ((base - start) / step).roundToInt() + direction
            val next = (start + ticks * step).coerceIn(start, end)
            pendingValue = next
            if (abs(next - base) < step / 4f) return@onPreviewKeyEvent true
            currentOnValueChange(next)
            keyboardSteps++
            true
        }
}

/** 左右键每次的步进：离散刻度按 `steps` 等分；连续值取 `span/100` 向上对齐到 `1/2/5×10^n`。 */
private fun tvSliderKeyStep(range: ClosedFloatingPointRange<Float>, steps: Int): Float {
    val span = range.endInclusive - range.start
    if (span <= 0f) return 0f
    if (steps > 0) return span / (steps + 1)
    val target = span / 100f
    val magnitude = 10.0.pow(floor(log10(target.toDouble()))).toFloat()
    val normalized = target / magnitude
    val nice = when {
        normalized <= 1f -> 1f
        normalized <= 2f -> 2f
        normalized <= 5f -> 5f
        else -> 10f
    }
    return (nice * magnitude).coerceAtLeast(0.0001f)
}
