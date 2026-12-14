package one.only.player.core.ui.composables

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Stable
class RuntimePermissionState internal constructor(
    val permission: String,
) {
    var isGranted by mutableStateOf(false)
        internal set

    var shouldShowRationale by mutableStateOf(false)
        internal set

    internal var launchPermissionRequestState: () -> Unit = {}

    fun launchPermissionRequest() {
        launchPermissionRequestState()
    }
}

@Composable
fun rememberRuntimePermissionState(
    permission: String,
    onPermissionResult: (Boolean) -> Unit = {},
): RuntimePermissionState {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val state = remember(permission) { RuntimePermissionState(permission = permission) }
    val latestOnPermissionResult by rememberUpdatedState(onPermissionResult)
    val refreshState = {
        state.isGranted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        state.shouldShowRationale = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, permission)
        } ?: false
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        state.isGranted = isGranted
        state.shouldShowRationale = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, permission)
        } ?: false
        latestOnPermissionResult(isGranted)
    }

    state.launchPermissionRequestState = { launcher.launch(permission) }
    refreshState()

    LifecycleEventEffect(event = Lifecycle.Event.ON_RESUME) {
        refreshState()
    }

    return state
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
