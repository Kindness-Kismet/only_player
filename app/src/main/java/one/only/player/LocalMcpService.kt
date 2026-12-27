package one.only.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import one.only.player.core.data.mcp.LocalMcpServerManager
import one.only.player.core.model.LocalMcpServerState
import one.only.player.core.ui.R

@AndroidEntryPoint
class LocalMcpService : Service() {
    @Inject
    lateinit var manager: LocalMcpServerManager

    private val scope = MainScope()
    private var notificationJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        manager.setEnabled(true)
        if (notificationJob == null) {
            notificationJob = scope.launch {
                manager.state.collect { state -> startForeground(NOTIFICATION_ID, notification(state)) }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (rootIntent?.component?.className == MainActivity::class.java.name) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        manager.setEnabled(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun notification(state: LocalMcpServerState): Notification {
        val stop = PendingIntent.getService(
            this,
            NOTIFICATION_ID,
            Intent(this, LocalMcpService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val status = when (state) {
            LocalMcpServerState.Stopped -> getString(R.string.mcp_status_starting)
            is LocalMcpServerState.Running -> getString(R.string.mcp_status_running, state.lanUrls.firstOrNull() ?: state.loopbackUrl)
            is LocalMcpServerState.Error -> getString(R.string.mcp_status_error, state.port.toString())
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(getString(R.string.mcp_local_section))
            .setContentText(status)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setDeleteIntent(stop)
            .addAction(0, getString(R.string.mcp_stop), stop)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "local_mcp"
        private const val NOTIFICATION_ID = 2402
        private const val ACTION_START = "one.only.player.mcp.START"
        private const val ACTION_STOP = "one.only.player.mcp.STOP"

        fun setEnabled(context: Context, enabled: Boolean) {
            val intent = Intent(context, LocalMcpService::class.java)
            if (!enabled) {
                context.stopService(intent)
                return
            }
            val notifications = context.getSystemService(NotificationManager::class.java)
            notifications.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.mcp_local_section), NotificationManager.IMPORTANCE_LOW),
            )
            if (!notifications.areNotificationsEnabled() || notifications.getNotificationChannel(CHANNEL_ID).importance == NotificationManager.IMPORTANCE_NONE) {
                Toast.makeText(context, R.string.mcp_notifications_required, Toast.LENGTH_LONG).show()
                return
            }
            context.startForegroundService(intent.setAction(ACTION_START))
        }
    }
}
