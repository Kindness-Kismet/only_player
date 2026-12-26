package one.only.player.feature.player.input

import android.view.KeyEvent

class PlayerKeyboardController(
    private val isControlsVisible: () -> Boolean = { false },
    private val isShortcutsOverlayVisible: () -> Boolean = { false },
    private val onShowControlsForFocus: () -> Unit = {},
    private val onHideControls: () -> Unit = {},
    private val onKeepControlsVisible: () -> Unit = {},
    private val onSeekBackward: () -> Unit,
    private val onSeekForward: () -> Unit,
    private val onIncreaseVolume: () -> Unit,
    private val onDecreaseVolume: () -> Unit,
    private val onToggleMute: () -> Unit = {},
    private val onTogglePlayPause: () -> Unit,
    private val onPlay: () -> Unit = onTogglePlayPause,
    private val onPause: () -> Unit = onTogglePlayPause,
    private val onStopPlayback: () -> Unit = onPause,
    private val onSeekPrevious: () -> Unit = {},
    private val onSeekNext: () -> Unit = {},
    private val onOpenMenu: () -> Unit = {},
    private val onOpenVideoInfo: () -> Unit = {},
    private val onOpenSubtitles: () -> Unit = {},
    private val onOpenAudioTracks: () -> Unit = {},
    private val onToggleLock: () -> Unit = {},
    private val onToggleShortcutsOverlay: () -> Unit = {},
    private val onDismissShortcutsOverlay: () -> Unit = {},
    private val onStartTemporarySpeed: () -> Boolean,
    private val onStopTemporarySpeed: () -> Unit,
) {

    private var isLeftKeyPressed = false
    private var isRightKeyPressed = false
    private var isSpaceKeyPressed = false
    private var hasSpaceLongPressStarted = false
    private var isSpaceTemporarySpeedActive = false

    fun handleKeyEvent(event: KeyEvent): Boolean = handleKeyEvent(
        action = event.action,
        keyCode = event.keyCode,
        repeatCount = event.repeatCount,
        isCanceled = event.isCanceled,
    )

    internal fun handleKeyEvent(
        action: Int,
        keyCode: Int,
        repeatCount: Int,
        isCanceled: Boolean = false,
    ): Boolean {
        if (isShortcutsOverlayVisible()) {
            return handleShortcutsOverlayKey(action = action, keyCode = keyCode, isCanceled = isCanceled)
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> handleDirectionalSeekKey(
                action = action,
                repeatCount = repeatCount,
                isCanceled = isCanceled,
                isForward = false,
            )

            KeyEvent.KEYCODE_DPAD_RIGHT -> handleDirectionalSeekKey(
                action = action,
                repeatCount = repeatCount,
                isCanceled = isCanceled,
                isForward = true,
            )

            KeyEvent.KEYCODE_DPAD_UP -> handleDirectionalVolumeKey(action = action, onActionDown = onIncreaseVolume)
            KeyEvent.KEYCODE_DPAD_DOWN -> handleDirectionalVolumeKey(action = action, onActionDown = onDecreaseVolume)

            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_TAB,
            -> handleFocusActivationKey(action = action, isCanceled = isCanceled)

            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE,
            -> handleBackOrEscapeKey(action = action, isCanceled = isCanceled)

            KeyEvent.KEYCODE_SPACE -> handleSpaceKey(
                action = action,
                repeatCount = repeatCount,
                isCanceled = isCanceled,
            )

            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_K,
            -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onTogglePlayPause)

            KeyEvent.KEYCODE_MEDIA_PLAY -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onPlay)
            KeyEvent.KEYCODE_MEDIA_PAUSE -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onPause)
            KeyEvent.KEYCODE_MEDIA_STOP -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onStopPlayback)
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> handleRepeatableActionKey(action = action, onTrigger = onSeekForward)
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_J,
            -> handleRepeatableActionKey(action = action, onTrigger = onSeekBackward)

            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_N,
            -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onSeekNext)

            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_P,
            -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onSeekPrevious)

            KeyEvent.KEYCODE_MENU -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onOpenMenu)
            KeyEvent.KEYCODE_INFO -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onOpenVideoInfo)
            KeyEvent.KEYCODE_CAPTIONS,
            KeyEvent.KEYCODE_C,
            -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onOpenSubtitles)

            KeyEvent.KEYCODE_A -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onOpenAudioTracks)
            KeyEvent.KEYCODE_M -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onToggleMute)
            KeyEvent.KEYCODE_L -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onToggleLock)
            KeyEvent.KEYCODE_H,
            KeyEvent.KEYCODE_F1,
            KeyEvent.KEYCODE_SLASH,
            -> handleSingleActionKey(action = action, isCanceled = isCanceled, onTrigger = onToggleShortcutsOverlay)

            else -> false
        }
    }

    private fun handleShortcutsOverlayKey(
        action: Int,
        keyCode: Int,
        isCanceled: Boolean,
    ): Boolean {
        val isDismissKey = keyCode in setOf(
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_H,
            KeyEvent.KEYCODE_F1,
            KeyEvent.KEYCODE_SLASH,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE,
        )
        if (!isDismissKey) return true
        if (action == KeyEvent.ACTION_UP && !isCanceled) {
            onDismissShortcutsOverlay()
        }
        return true
    }

    // 控制栏展开时把方向键交还 Compose 焦点系统，仅刷新自动隐藏计时；收起时直接快进/快退。
    private fun handleDirectionalSeekKey(
        action: Int,
        repeatCount: Int,
        isCanceled: Boolean,
        isForward: Boolean,
    ): Boolean {
        if (isControlsVisible()) {
            if (action == KeyEvent.ACTION_DOWN) onKeepControlsVisible()
            return false
        }
        return when (action) {
            KeyEvent.ACTION_DOWN -> {
                if (isForward) isRightKeyPressed = true else isLeftKeyPressed = true
                if (repeatCount > 0) {
                    if (isForward) onSeekForward() else onSeekBackward()
                }
                true
            }

            KeyEvent.ACTION_UP -> {
                val wasPressed = if (isForward) isRightKeyPressed else isLeftKeyPressed
                if (isForward) isRightKeyPressed = false else isLeftKeyPressed = false
                if (wasPressed && !isCanceled) {
                    if (isForward) onSeekForward() else onSeekBackward()
                }
                true
            }

            else -> false
        }
    }

    private fun handleDirectionalVolumeKey(
        action: Int,
        onActionDown: () -> Unit,
    ): Boolean {
        if (isControlsVisible()) {
            if (action == KeyEvent.ACTION_DOWN) onKeepControlsVisible()
            return false
        }
        return when (action) {
            KeyEvent.ACTION_DOWN -> {
                onActionDown()
                true
            }

            KeyEvent.ACTION_UP -> true
            else -> false
        }
    }

    private fun handleFocusActivationKey(
        action: Int,
        isCanceled: Boolean,
    ): Boolean {
        if (isControlsVisible()) {
            if (action == KeyEvent.ACTION_DOWN) onKeepControlsVisible()
            return false
        }
        return when (action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> {
                if (!isCanceled) onShowControlsForFocus()
                true
            }

            else -> false
        }
    }

    private fun handleBackOrEscapeKey(
        action: Int,
        isCanceled: Boolean,
    ): Boolean {
        if (!isControlsVisible()) return false
        return when (action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> {
                if (!isCanceled) onHideControls()
                true
            }

            else -> false
        }
    }

    private fun handleSpaceKey(
        action: Int,
        repeatCount: Int,
        isCanceled: Boolean,
    ): Boolean = when (action) {
        KeyEvent.ACTION_DOWN -> {
            isSpaceKeyPressed = true
            if (repeatCount > 0 && !hasSpaceLongPressStarted) {
                val didStartTemporarySpeed = onStartTemporarySpeed()
                hasSpaceLongPressStarted = didStartTemporarySpeed
                isSpaceTemporarySpeedActive = didStartTemporarySpeed
            }
            true
        }

        KeyEvent.ACTION_UP -> {
            val shouldTogglePlayback = isSpaceKeyPressed && !hasSpaceLongPressStarted && !isCanceled
            if (isSpaceTemporarySpeedActive) {
                onStopTemporarySpeed()
            }
            resetSpaceKeyState()
            if (shouldTogglePlayback) {
                onTogglePlayPause()
            }
            true
        }

        else -> false
    }

    private fun handleSingleActionKey(
        action: Int,
        isCanceled: Boolean,
        onTrigger: () -> Unit,
    ): Boolean = when (action) {
        KeyEvent.ACTION_DOWN -> true
        KeyEvent.ACTION_UP -> {
            if (!isCanceled) onTrigger()
            true
        }

        else -> false
    }

    private fun handleRepeatableActionKey(
        action: Int,
        onTrigger: () -> Unit,
    ): Boolean = when (action) {
        KeyEvent.ACTION_DOWN -> {
            onTrigger()
            true
        }

        KeyEvent.ACTION_UP -> true
        else -> false
    }

    private fun resetSpaceKeyState() {
        isSpaceKeyPressed = false
        hasSpaceLongPressStarted = false
        isSpaceTemporarySpeedActive = false
    }
}
