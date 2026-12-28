package one.only.player.core.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import one.only.player.core.ui.components.isTvDevice

/** 当前导航条目是否已被上层页面覆盖。 */
val LocalIsNavEntryCovered = staticCompositionLocalOf { false }

/**
 * 屏蔽被覆盖页面的焦点参与，仅电视设备启用。
 *
 * 将 `LocalInputModeManager` 切成 [InputMode.Touch]，使 `clickable` 等
 * `Focusability.SystemDefined` 节点退出焦点搜索，只在可见页面落焦。
 *
 * `Modifier.focusable()` 属于 `Focusability.Always`，需自行读取
 * [LocalIsNavEntryCovered] 关闭，例如根壳层的内容容器。
 */
@Composable
internal fun NavEntryFocusShield(
    isCovered: Boolean,
    content: @Composable () -> Unit,
) {
    if (!isTvDevice()) {
        content()
        return
    }
    val hostInputModeManager = LocalInputModeManager.current
    val shield = remember(hostInputModeManager) { CoveredEntryInputModeManager(hostInputModeManager) }
    SideEffect { shield.isCovered = isCovered }
    CompositionLocalProvider(
        LocalInputModeManager provides shield,
        LocalIsNavEntryCovered provides isCovered,
        content = content,
    )
}

private class CoveredEntryInputModeManager(
    private val delegate: InputModeManager,
) : InputModeManager {
    // 快照状态：`inputMode` 在焦点搜索时读取，覆盖状态变化后需触发失效与重估。
    var isCovered by mutableStateOf(false)

    override val inputMode: InputMode
        get() = if (isCovered) InputMode.Touch else delegate.inputMode

    override fun requestInputMode(inputMode: InputMode): Boolean = delegate.requestInputMode(inputMode)
}
