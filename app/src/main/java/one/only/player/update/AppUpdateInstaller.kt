package one.only.player.update

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.only.player.MainActivity
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.data.repository.AppUpdateDownloadRepository
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.ui.R
import one.only.player.core.ui.extensions.messageResource
import one.only.player.feature.player.PlayerUpdatePreparation

@Singleton
class AppUpdateInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AppUpdateDownloadRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : Application.ActivityLifecycleCallbacks {
    private val handler = Handler(Looper.getMainLooper())
    private var resumedActivity: WeakReference<ComponentActivity>? = null
    private var permissionActivity: WeakReference<ComponentActivity>? = null
    private var isRequestingInstallation = false
    private var lastFailure: String? = null

    fun initialize(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.update_notification_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        scope.launch {
            repository.state.collect { handler.post(::handleDownloadState) }
        }
    }

    fun requestInstallation() {
        if (isRequestingInstallation || !repository.state.value.isReadyToInstall) return
        val activity = foregroundActivity()
        if (activity == null) {
            showNotification(isFailure = false)
            return
        }
        isRequestingInstallation = true
        activity.lifecycleScope.launch {
            try {
                val file = repository.prepareInstallation() ?: return@launch
                if (foregroundActivity() !== activity) {
                    showNotification(isFailure = false)
                    return@launch
                }
                repository.acknowledgeInstallationRequest()
                if (foregroundActivity() !== activity) {
                    showNotification(isFailure = false)
                    return@launch
                }
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
                if (!context.packageManager.canRequestPackageInstalls()) {
                    permissionActivity = WeakReference(activity)
                    activity.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
                    )
                    return@launch
                }
                PlayerUpdatePreparation.prepare()
                if (foregroundActivity() !== activity) {
                    showNotification(isFailure = false)
                    return@launch
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.updatefileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val installer = requireNotNull(context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY)) {
                    "System package installer is unavailable"
                }
                intent.component = ComponentName(installer.activityInfo.packageName, installer.activityInfo.name)
                activity.startActivity(intent)
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                permissionActivity = null
                Logger.error(TAG, "Failed to request update installation", exception)
                Toast.makeText(context, R.string.update_install_error, Toast.LENGTH_LONG).show()
            } finally {
                isRequestingInstallation = false
            }
        }
    }

    private fun handleDownloadState() {
        val current = repository.state.value
        when (current.status) {
            AppUpdateDownloadStatus.IDLE -> NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            AppUpdateDownloadStatus.READY_TO_INSTALL -> {
                lastFailure = null
                if (current.shouldRequestInstallation) requestInstallation()
            }
            AppUpdateDownloadStatus.FAILED -> {
                val failureIdentity = "${current.info?.latestVersion}:${current.failure}"
                if (lastFailure != failureIdentity && current.info != null) showNotification(isFailure = true)
                lastFailure = failureIdentity
            }
            AppUpdateDownloadStatus.DOWNLOADING, AppUpdateDownloadStatus.VERIFYING -> lastFailure = null
        }
    }

    private fun foregroundActivity(): ComponentActivity? = resumedActivity?.get()?.takeIf {
        !it.isFinishing && !it.isDestroyed && it.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }

    private fun showNotification(isFailure: Boolean) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val current = repository.state.value
        val title = context.getString(R.string.update_notification_title, current.info?.latestVersion.orEmpty())
        val message = if (isFailure) current.failure?.messageResource() ?: R.string.update_download_error else R.string.update_notification_ready
        val intent = Intent(context, MainActivity::class.java).apply {
            action = if (isFailure) ACTION_SHOW_UPDATE else ACTION_INSTALL_UPDATE
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentIntent = PendingIntent.getActivity(context, NOTIFICATION_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(context.getString(message))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(message)))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (exception: SecurityException) {
            Logger.error(TAG, "Update notification permission was denied", exception)
        }
    }

    override fun onActivityResumed(activity: Activity) {
        val host = activity as? ComponentActivity ?: return
        resumedActivity = WeakReference(host)
        scope.launch {
            repository.refresh()
            handler.post {
                if (foregroundActivity() !== host) return@post
                if (permissionActivity?.get() === host) {
                    permissionActivity = null
                    if (context.packageManager.canRequestPackageInstalls()) {
                        requestInstallation()
                    } else {
                        Toast.makeText(context, R.string.update_install_permission, Toast.LENGTH_LONG).show()
                    }
                } else {
                    handleDownloadState()
                }
            }
        }
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumedActivity?.get() === activity) resumedActivity = null
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (resumedActivity?.get() === activity) resumedActivity = null
        if (permissionActivity?.get() === activity) permissionActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    companion object {
        const val ACTION_INSTALL_UPDATE = "one.only.player.action.INSTALL_UPDATE"
        const val ACTION_SHOW_UPDATE = "one.only.player.action.SHOW_UPDATE"
        private const val CHANNEL_ID = "app_updates"
        private const val NOTIFICATION_ID = 2401
        private const val TAG = "AppUpdateInstaller"
    }
}
