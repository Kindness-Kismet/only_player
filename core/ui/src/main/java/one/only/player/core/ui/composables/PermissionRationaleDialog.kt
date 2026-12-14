package one.only.player.core.ui.composables

import android.Manifest
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.designsystem.components.AppSurface
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.preview.DayNightPreview
import one.only.player.core.ui.theme.OnlyPlayerTheme

@Composable
fun PermissionRationaleDialog(
    text: String,
    modifier: Modifier = Modifier,
    onConfirmButtonClick: () -> Unit,
) {
    AppDialog(
        onDismissRequest = {},
        modifier = modifier,
        title = stringResource(R.string.permission_request),
        content = {
            AppText(text = text)
        },
        confirmButton = {
            AppTextButton(
                modifier = Modifier.testTag("btn_permission_grant"),
                text = stringResource(R.string.grant_permission),
                onClick = onConfirmButtonClick,
                isPrimary = true,
            )
        },
    )
}

@DayNightPreview
@Composable
fun PermissionRationaleDialogPreview() {
    OnlyPlayerTheme {
        AppSurface {
            PermissionRationaleDialog(
                text = stringResource(
                    id = R.string.permission_info,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                ),
                onConfirmButtonClick = {},
            )
        }
    }
}
