package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.CancelButton
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 点击云端视频后的服务器连接过渡弹窗，避免网络未就绪时直接跳转黑屏播放器
@Composable
internal fun RemoteServerConnectingDialog(
    serverLabel: String?,
    onCancel: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onCancel,
        title = stringResource(R.string.history_connecting_dialog_title),
        content = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Text(
                    text = if (serverLabel.isNullOrBlank()) {
                        stringResource(R.string.history_connecting_server)
                    } else {
                        stringResource(R.string.history_connecting_server_detail, serverLabel)
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        },
        confirmButton = null,
        dismissButton = { CancelButton(onClick = onCancel) },
        modifier = Modifier.testTag("dialog_remote_server_connecting"),
    )
}
