package one.only.player.feature.videopicker.composables

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import one.only.player.core.common.LOCAL_NETWORK_PERMISSION
import one.only.player.core.common.needsLocalNetworkPermission
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.composables.PermissionDetailView
import one.only.player.core.ui.composables.PermissionRationaleDialog
import one.only.player.core.ui.composables.RuntimePermissionState
import one.only.player.core.ui.composables.rememberRuntimePermissionState

@Composable
fun rememberLocalNetworkPermissionState(): RuntimePermissionState = rememberRuntimePermissionState(permission = LOCAL_NETWORK_PERMISSION)

@Composable
fun RequestLocalNetworkPermissionIfNeeded(
    permissionState: RuntimePermissionState = rememberLocalNetworkPermissionState(),
) {
    if (!needsLocalNetworkPermission()) return
    LifecycleEventEffect(event = Lifecycle.Event.ON_START) {
        if (permissionState.isGranted) return@LifecycleEventEffect
        permissionState.launchPermissionRequest()
    }
}

@Composable
fun LocalNetworkPermissionMissingScreen(
    shouldShowRationale: Boolean,
    onGrantClick: () -> Unit,
) {
    AppScaffold(
        topBar = {
            AppTopAppBar(title = stringResource(R.string.cloud_servers))
        },
    ) { _ ->
        if (shouldShowRationale) {
            PermissionRationaleDialog(
                text = stringResource(id = R.string.local_network_permission_info),
                onConfirmButtonClick = onGrantClick,
            )
        } else {
            PermissionDetailView(
                text = stringResource(id = R.string.local_network_permission_settings),
            )
        }
    }
}
