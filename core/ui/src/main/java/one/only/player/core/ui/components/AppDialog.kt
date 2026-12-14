package one.only.player.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog as ComposeDialog
import androidx.compose.ui.window.DialogProperties
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.theme.CouiTheme
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.navigation.MiuixBackHandler
import top.yukonga.miuix.kmp.window.WindowDialog

// 弹窗控件契约
interface AppDialogComponents {
    @Composable
    fun Dialog(
        onDismissRequest: () -> Unit,
        title: String,
        content: @Composable () -> Unit,
        modifier: Modifier,
        confirmButton: @Composable (() -> Unit)?,
        dismissButton: @Composable (() -> Unit)?,
        additionalButton: @Composable (() -> Unit)?,
    )
}

internal object MiuixDialogComponents : AppDialogComponents {
    @OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Dialog(
        onDismissRequest: () -> Unit,
        title: String,
        content: @Composable () -> Unit,
        modifier: Modifier,
        confirmButton: @Composable (() -> Unit)?,
        dismissButton: @Composable (() -> Unit)?,
        additionalButton: @Composable (() -> Unit)?,
    ) {
        val dialogState = LocalAppDialogState.current
        val keyboard = LocalSoftwareKeyboardController.current
        MiuixInteractions {
            WindowDialog(
                show = dialogState?.isShown ?: true,
                modifier = modifier
                    .semantics { testTagsAsResourceId = true },
                title = title,
                onDismissRequest = onDismissRequest,
                onDismissFinished = dialogState?.onDismissFinished,
            ) {
                Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    ) {
                        content()
                    }
                    DialogButtonRow(
                        confirmButton = confirmButton,
                        dismissButton = dismissButton,
                        additionalButton = additionalButton,
                    )
                }
                MiuixBackHandler(enabled = (dialogState?.isShown ?: true) && WindowInsets.isImeVisible) {
                    keyboard?.hide()
                }
            }
        }
    }
}

internal object CouiDialogComponents : AppDialogComponents {
    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    override fun Dialog(
        onDismissRequest: () -> Unit,
        title: String,
        content: @Composable () -> Unit,
        modifier: Modifier,
        confirmButton: @Composable (() -> Unit)?,
        dismissButton: @Composable (() -> Unit)?,
        additionalButton: @Composable (() -> Unit)?,
    ) {
        val dialogState = LocalAppDialogState.current
        val isShown = dialogState?.isShown ?: true
        LaunchedEffect(isShown) {
            if (isShown) return@LaunchedEffect
            val state = dialogState ?: return@LaunchedEffect
            state.onDismissFinished()
        }
        if (!isShown) return
        ComposeDialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = modifier
                    .semantics { testTagsAsResourceId = true }
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(CouiDialogDefaults.shape)
                    .background(CouiTheme.colorScheme.surface)
                    .padding(20.dp),
            ) {
                AppText(text = title, role = AppTextRole.TITLE4)
                Spacer(Modifier.height(8.dp))
                content()
                DialogButtonRow(
                    confirmButton = confirmButton,
                    dismissButton = dismissButton,
                    additionalButton = additionalButton,
                )
            }
        }
    }
}

internal object Material3DialogComponents : AppDialogComponents {
    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    override fun Dialog(
        onDismissRequest: () -> Unit,
        title: String,
        content: @Composable () -> Unit,
        modifier: Modifier,
        confirmButton: @Composable (() -> Unit)?,
        dismissButton: @Composable (() -> Unit)?,
        additionalButton: @Composable (() -> Unit)?,
    ) {
        val dialogState = LocalAppDialogState.current
        val isShown = dialogState?.isShown ?: true
        LaunchedEffect(isShown) {
            if (isShown) return@LaunchedEffect
            val state = dialogState ?: return@LaunchedEffect
            state.onDismissFinished()
        }
        if (!isShown) return
        ComposeDialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = modifier
                    .semantics { testTagsAsResourceId = true }
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .imePadding()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(24.dp),
            ) {
                AppText(text = title, role = AppTextRole.HEADLINE2)
                Spacer(Modifier.height(16.dp))
                content()
                Material3DialogButtonRow(
                    confirmButton = confirmButton,
                    dismissButton = dismissButton,
                    additionalButton = additionalButton,
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    confirmButton: @Composable (() -> Unit)? = null,
    dismissButton: @Composable (() -> Unit)? = null,
    additionalButton: @Composable (() -> Unit)? = null,
) {
    val dialogState = LocalAppDialogState.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isShown = dialogState?.isShown ?: true

    LaunchedEffect(isShown) {
        if (!isShown) keyboard?.hide()
    }

    LocalAppComponents.current.dialog.Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        content = content,
        modifier = modifier,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        additionalButton = additionalButton,
    )
}

@Composable
fun DoneCancelDialog(
    title: String,
    onDoneClick: () -> Unit,
    onDismissClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    AppDialog(
        title = title,
        confirmButton = { DoneButton(onClick = onDoneClick) },
        dismissButton = { CancelButton(onClick = onDismissClick) },
        onDismissRequest = onDismissClick,
        content = content,
    )
}

// Material3 基本对话框动作区：右对齐排列，按钮保持自身宽度
@Composable
private fun Material3DialogButtonRow(
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)?,
    additionalButton: @Composable (() -> Unit)?,
) {
    val buttons = listOfNotNull(additionalButton, dismissButton, confirmButton)
    if (buttons.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        buttons.forEachIndexed { index, button ->
            if (index > 0) Spacer(Modifier.width(8.dp))
            button()
        }
    }
}

@Composable
private fun DialogButtonRow(
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)?,
    additionalButton: @Composable (() -> Unit)?,
) {
    val buttons = listOfNotNull(additionalButton, dismissButton, confirmButton)
    if (buttons.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        buttons.forEach { button ->
            Box(
                modifier = Modifier.weight(1f),
                propagateMinConstraints = true,
            ) {
                button()
            }
        }
    }
}

object AppDialogDefaults {
    val contentMaxHeight: Dp = 420.dp
}
