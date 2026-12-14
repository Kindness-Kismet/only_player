package one.only.player.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.designsystem.components.AppTextField

// 输入预设名称的通用弹窗，由调用方提供文案与测试标识
@Composable
fun SavePresetNameDialog(
    title: String,
    presetNameLabel: String,
    dialogTestTag: String,
    inputTestTag: String,
    confirmTestTag: String,
    onDismissRequest: () -> Unit,
    onSavePreset: (String) -> Unit,
    modifier: Modifier = Modifier,
    shouldKeepSystemBarsHidden: Boolean = false,
) {
    val name = rememberTextFieldState()
    val save = {
        if (name.text.isNotBlank()) onSavePreset(name.text.toString().trim())
    }
    AppDialog(
        modifier = modifier.testTag(dialogTestTag),
        onDismissRequest = onDismissRequest,
        title = title,
        content = {
            if (shouldKeepSystemBarsHidden) {
                KeepSystemBarsHidden()
            }
            val focusRequester = remember { FocusRequester() }
            var hasInputLayout by remember { mutableStateOf(false) }
            val isWindowFocused = LocalWindowInfo.current.isWindowFocused
            val isShown = LocalAppDialogState.current?.isShown ?: true
            LaunchedEffect(isShown, hasInputLayout, isWindowFocused) {
                if (isShown && hasInputLayout && isWindowFocused) focusRequester.requestFocus()
            }
            AppTextField(
                state = name,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onGloballyPositioned { hasInputLayout = true }
                    .testTag(inputTestTag),
                singleLine = true,
                label = presetNameLabel,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { save() },
            )
        },
        confirmButton = {
            AppTextButton(
                modifier = Modifier.testTag(confirmTestTag),
                text = stringResource(R.string.save),
                isEnabled = name.text.isNotBlank(),
                isPrimary = true,
                onClick = save,
            )
        },
        dismissButton = { CancelButton(onClick = onDismissRequest) },
    )
}

// 弹窗获得焦点时保持系统栏隐藏，避免沉浸模式被打断导致底层面板高度变化
@Composable
private fun KeepSystemBarsHidden() {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
