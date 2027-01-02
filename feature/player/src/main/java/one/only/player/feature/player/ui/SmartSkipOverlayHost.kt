package one.only.player.feature.player.ui

import android.os.Bundle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import one.only.player.feature.player.PlayerDebugCommandBridge
import one.only.player.feature.player.state.AbLoopState
import one.only.player.feature.player.state.SmartSkipState

// 方案 C 右下角智能跳过撤销胶囊宿主，随控制栏显隐自适应避让底部高度。
@Composable
internal fun BoxScope.SmartSkipUndoOverlayHost(
    smartSkipState: SmartSkipState,
    isControlsVisible: Boolean,
    isControlsLocked: Boolean,
    isMenuVisible: Boolean,
    isPortrait: Boolean,
) {
    val prompt = smartSkipState.undoPrompt
    val shouldShow = prompt != null && !isMenuVisible
    val bottomPadding = when {
        isControlsVisible && !isControlsLocked -> if (isPortrait) 136.dp else 112.dp
        else -> 28.dp
    }
    AnimatedVisibility(
        visible = shouldShow,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = bottomPadding),
    ) {
        if (prompt != null) {
            SmartSkipUndoPill(
                prompt = prompt,
                onUndo = smartSkipState::undoLastSkip,
            )
        }
    }
}

// 集中处理 A-B 循环与智能跳过调试动作，控制 MediaPlayerScreen 文件行数。
internal fun handleLoopAndSmartSkipDebugAction(
    action: String,
    extras: Bundle?,
    isCastingActive: Boolean,
    durationMs: Long,
    positionMs: Long,
    abLoopState: AbLoopState,
    smartSkipState: SmartSkipState,
    onOpenSmartSkipPanel: () -> Unit,
    onDismissOverlay: () -> Unit,
    onShowControls: () -> Unit,
): Boolean? = when (action) {
    PlayerDebugCommandBridge.ACTION_AB_LOOP_ENABLE -> {
        if (isCastingActive) return false
        val didEnable = abLoopState.activate(durationMs = durationMs, currentPositionMs = positionMs)
        if (!didEnable) return false
        onDismissOverlay()
        onShowControls()
        extras?.putString("value", abLoopState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_AB_LOOP_DISABLE -> {
        abLoopState.deactivate()
        extras?.putString("value", abLoopState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_AB_LOOP_SET -> {
        if (isCastingActive) return false
        val raw = extras?.getString("value") ?: return false
        val params = mutableMapOf<String, String>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=", limit = 2)
            if (parts.size != 2) return false
            val key = parts[0].trim().lowercase()
            if (key !in setOf("start", "end", "collapsed") || key in params) return false
            params[key] = parts[1].trim()
        }
        val targetStart = params["start"]?.let { it.toLongOrNull() ?: return false } ?: abLoopState.startMs
        val targetEnd = params["end"]?.let { it.toLongOrNull() ?: return false } ?: abLoopState.endMs
        val isTargetCollapsed = params["collapsed"]?.let { it.toBooleanStrictOrNull() ?: return false }
        if (targetStart < 0L || targetEnd <= targetStart) return false
        val didSet = abLoopState.setRange(
            newStartMs = targetStart,
            newEndMs = targetEnd,
            durationMs = durationMs,
            isCollapsed = isTargetCollapsed,
        )
        if (!didSet) return false
        onDismissOverlay()
        onShowControls()
        extras?.putString("value", abLoopState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_AB_LOOP_STATE -> {
        extras?.putString("value", abLoopState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_AB_LOOP_COLLAPSE -> {
        if (!abLoopState.isActive) return false
        val isTargetCollapsed = extras?.getString("value")?.let { it.trim().toBooleanStrictOrNull() ?: return false }
            ?: !abLoopState.isCollapsed
        if (isTargetCollapsed) abLoopState.confirm() else abLoopState.updateCollapsed(false)
        onShowControls()
        extras?.putString("value", abLoopState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_SHOW_SMART_SKIP -> {
        onOpenSmartSkipPanel()
        extras?.putString("value", smartSkipState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_SMART_SKIP_STATE -> {
        extras?.putString("value", smartSkipState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_SMART_SKIP_SET_FOLDER -> {
        val raw = extras?.getString("value")?.trim().orEmpty()
        if (raw.equals("clear", ignoreCase = true)) {
            smartSkipState.clearFolderRule()
            extras?.putString("value", smartSkipState.debugSnapshot())
            return true
        }
        val params = mutableMapOf<String, Long>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=", limit = 2)
            if (parts.size != 2) return false
            val key = parts[0].trim().lowercase()
            if (key !in setOf("intro", "outro") || key in params) return false
            params[key] = parts[1].trim().toLongOrNull() ?: return false
        }
        smartSkipState.updateFolderRule(
            introDurationMs = params["intro"] ?: smartSkipState.currentFolderRuleIntroMs,
            outroDurationMs = params["outro"] ?: smartSkipState.currentFolderRuleOutroMs,
        )
        extras?.putString("value", smartSkipState.debugSnapshot())
        true
    }

    PlayerDebugCommandBridge.ACTION_SMART_SKIP_UNDO -> {
        val didUndo = smartSkipState.undoLastSkip()
        extras?.putString("value", smartSkipState.debugSnapshot())
        didUndo
    }

    PlayerDebugCommandBridge.ACTION_SMART_SKIP_SET_SESSION -> {
        val raw = extras?.getString("value")?.trim().orEmpty()
        if (raw.equals("clear", ignoreCase = true)) {
            smartSkipState.resetSessionOverride()
            extras?.putString("value", smartSkipState.debugSnapshot())
            return true
        }
        val params = mutableMapOf<String, Long>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=", limit = 2)
            if (parts.size != 2) return false
            val key = parts[0].trim().lowercase()
            if (key !in setOf("intro", "outro") || key in params) return false
            params[key] = parts[1].trim().toLongOrNull() ?: return false
        }
        smartSkipState.updateSessionCustomDurations(
            introDurationMs = params["intro"] ?: smartSkipState.currentIntroDurationForEdit(),
            outroDurationMs = params["outro"] ?: smartSkipState.currentOutroDurationForEdit(),
        )
        extras?.putString("value", smartSkipState.debugSnapshot())
        true
    }

    else -> null
}
