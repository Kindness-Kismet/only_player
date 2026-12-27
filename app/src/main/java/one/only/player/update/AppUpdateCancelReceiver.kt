package one.only.player.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.data.repository.AppUpdateDownloadRepository

@AndroidEntryPoint
class AppUpdateCancelReceiver : BroadcastReceiver() {
    @Inject
    lateinit var repository: AppUpdateDownloadRepository

    @Inject
    @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val downloadId = intent.data?.schemeSpecificPart?.toLongOrNull()?.takeIf { it >= 0L } ?: return
        val result = goAsync()
        scope.launch {
            try {
                repository.cancelDownload(downloadId)
            } finally {
                result.finish()
            }
        }
    }
}
