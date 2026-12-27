package one.only.player.core.datastore.datasource

import androidx.datastore.core.DataStore
import javax.inject.Inject
import javax.inject.Singleton
import one.only.player.core.model.AppUpdateDownloadState

@Singleton
class AppUpdateDownloadDataSource @Inject constructor(
    private val dataStore: DataStore<AppUpdateDownloadState>,
) {
    val state = dataStore.data

    suspend fun save(state: AppUpdateDownloadState) {
        dataStore.updateData { state.copy(downloadedBytes = 0L) }
    }
}
