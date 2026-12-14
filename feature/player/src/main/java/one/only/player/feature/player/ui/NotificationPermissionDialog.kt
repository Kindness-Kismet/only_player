package one.only.player.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton

@Composable
internal fun NotificationPermissionDialog(
    onOpenSettings: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    AppDialog(
        modifier = Modifier.testTag("dialog_notification_permission"),
        title = stringResource(R.string.playback_notifications),
        onDismissRequest = onDismissRequest,
        content = {
            AppText(text = stringResource(R.string.playback_notifications_settings))
        },
        confirmButton = {
            AppTextButton(
                modifier = Modifier.testTag("btn_notification_settings"),
                text = stringResource(R.string.open_settings),
                isPrimary = true,
                onClick = onOpenSettings,
            )
        },
        dismissButton = {
            AppTextButton(
                modifier = Modifier.testTag("btn_notification_continue"),
                text = stringResource(R.string.continue_playback),
                onClick = onDismissRequest,
            )
        },
    )
}
