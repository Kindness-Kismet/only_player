package one.only.player.update

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit

class AppUpdateNotificationPermission(private val activity: AppCompatActivity, onGranted: () -> Unit) {
    private val launcher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) onGranted()
    }
    private val preferences by lazy { activity.getSharedPreferences("app_update_notification_permission", Context.MODE_PRIVATE) }

    fun requestOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        if (preferences.getBoolean("has_requested_permission", false)) return
        preferences.edit { putBoolean("has_requested_permission", true) }
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
