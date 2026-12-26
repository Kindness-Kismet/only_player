package one.only.player.core.data.repository

import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.common.hasManageExternalStorageAccess
import one.only.player.core.datastore.datasource.AppPreferencesDataSource
import one.only.player.core.datastore.datasource.PlayerPreferencesDataSource
import one.only.player.core.media.extensions.excludeNoMediaPaths
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SettingsBackup

class LocalPreferencesRepository @Inject constructor(
    private val appPreferencesDataSource: AppPreferencesDataSource,
    private val playerPreferencesDataSource: PlayerPreferencesDataSource,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : PreferencesRepository {

    override val applicationPreferences: StateFlow<ApplicationPreferences> =
        appPreferencesDataSource.preferences
            .map(::sanitizeApplicationPreferences)
            .flowOn(ioDispatcher)
            .stateIn(
                scope = applicationScope,
                started = SharingStarted.Eagerly,
                initialValue = sanitizeBootstrapPreferences(appPreferencesDataSource.bootstrapPreferences),
            )

    override val playerPreferences: StateFlow<PlayerPreferences> =
        playerPreferencesDataSource.preferences.stateIn(
            scope = applicationScope,
            started = SharingStarted.Eagerly,
            initialValue = playerPreferencesDataSource.bootstrapPreferences,
        )

    override suspend fun updateApplicationPreferences(
        transform: suspend (ApplicationPreferences) -> ApplicationPreferences,
    ) {
        appPreferencesDataSource.update { currentPreferences ->
            val sanitizedCurrentPreferences = sanitizeApplicationPreferences(currentPreferences)
            sanitizeApplicationPreferences(transform(sanitizedCurrentPreferences))
        }
    }

    override suspend fun updatePlayerPreferences(
        transform: suspend (PlayerPreferences) -> PlayerPreferences,
    ) {
        playerPreferencesDataSource.update(transform)
    }

    override suspend fun exportSettings(): SettingsBackup = SettingsBackup(
        applicationPreferences = applicationPreferences.value,
        playerPreferences = playerPreferences.value,
    )

    override suspend fun importSettings(settingsBackup: SettingsBackup) {
        appPreferencesDataSource.update {
            sanitizeApplicationPreferences(settingsBackup.applicationPreferences)
        }
        playerPreferencesDataSource.update { settingsBackup.playerPreferences }
    }

    override suspend fun resetPreferences() {
        appPreferencesDataSource.update { ApplicationPreferences() }
        playerPreferencesDataSource.update { PlayerPreferences() }
    }

    // 启动初值直接返回，阻塞磁盘遍历留给后台 IO 流完成 .nomedia 过滤。
    private fun sanitizeBootstrapPreferences(preferences: ApplicationPreferences): ApplicationPreferences {
        if (hasManageExternalStorageAccess()) return preferences
        if (!preferences.shouldIgnoreNoMediaFiles && !preferences.isRecycleBinEnabled) return preferences
        return preferences.copy(
            shouldIgnoreNoMediaFiles = false,
            isRecycleBinEnabled = false,
        )
    }

    private fun sanitizeApplicationPreferences(preferences: ApplicationPreferences): ApplicationPreferences {
        val sanitizedPreferences = sanitizeBootstrapPreferences(preferences)
        if (sanitizedPreferences.shouldIgnoreNoMediaFiles) {
            return sanitizedPreferences
        }
        if (sanitizedPreferences.manualVideoPaths.isEmpty() && sanitizedPreferences.pendingExternalVideoPaths.isEmpty()) {
            return sanitizedPreferences
        }

        val visibleManualPaths = sanitizedPreferences.manualVideoPaths.excludeNoMediaPaths()
        val visiblePendingPaths = sanitizedPreferences.pendingExternalVideoPaths.excludeNoMediaPaths()
        if (visibleManualPaths.size == sanitizedPreferences.manualVideoPaths.size &&
            visiblePendingPaths.size == sanitizedPreferences.pendingExternalVideoPaths.size
        ) {
            return sanitizedPreferences
        }

        return sanitizedPreferences.copy(
            manualVideoPaths = visibleManualPaths,
            pendingExternalVideoPaths = visiblePendingPaths,
        )
    }
}
