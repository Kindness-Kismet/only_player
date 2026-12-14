package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.CancelButton
import one.only.player.core.ui.components.DoneButton
import one.only.player.core.ui.designsystem.components.AppTextField

@Composable
fun RenameDialog(
    name: String,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit,
) {
    val mediaName = rememberTextFieldState(name)
    val focusRequester = remember { FocusRequester() }
    AppDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.rename_to),
        content = {
            AppTextField(
                state = mediaName,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = {
            DoneButton(
                isEnabled = mediaName.text.isNotBlank(),
                onClick = { onDone(mediaName.text.toString()) },
            )
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
    )

    LaunchedEffect(key1 = Unit) {
        // 延迟请求焦点，避免旋转后 FocusRequester 未初始化
        delay(200.milliseconds)
        focusRequester.requestFocus()
    }
}
