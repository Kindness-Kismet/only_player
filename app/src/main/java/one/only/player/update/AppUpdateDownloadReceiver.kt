package one.only.player.update

import android.app.DownloadManager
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
class AppUpdateDownloadReceiver : BroadcastReceiver() {
    @Inject
    lateinit var repository: AppUpdateDownloadRepository

    @Inject
    @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // 广播只触发复核，任务结果与安装包均由 Repository 查询校验。
        val pendingResult = goAsync()
        scope.launch {
            try {
                repository.refresh()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
