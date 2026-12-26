package one.only.player.settings.screens.about

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.data.repository.AppUpdateChecker
import one.only.player.core.data.repository.AppUpdateDownloadRepository
import one.only.player.core.data.repository.AppUpdateResult
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.model.AppUpdateInfo
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.UpdateChannel

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val appUpdateChecker: AppUpdateChecker,
    private val downloadRepository: AppUpdateDownloadRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val preferences = preferencesRepository.applicationPreferences
    private val _uiState = MutableStateFlow(
        preferences.value.let {
            AppUpdateUiState(
                shouldCheckForUpdatesOnStartup = it.shouldCheckForUpdatesOnStartup,
                updateChannel = it.updateChannel,
            )
        },
    )
    val uiState = _uiState.asStateFlow()

    private var startupCheckJob: Job? = null
    private var updateCheckJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.collect(::syncPreferences)
        }
        viewModelScope.launch {
            downloadRepository.state.collect { download ->
                val downloadInfo = download.info
                _uiState.update { state ->
                    val didFinish = state.downloadState.info != null && download.status == AppUpdateDownloadStatus.IDLE
                    state.copy(
                        downloadState = download,
                        updateState = when {
                            downloadInfo != null -> UpdateState.UpdateAvailable(downloadInfo)
                            didFinish -> UpdateState.Idle
                            else -> state.updateState
                        },
                        updateDialogInfo = when {
                            didFinish -> null
                            download.status == AppUpdateDownloadStatus.FAILED && (state.downloadState.isBusy || state.isStartingDownload) -> download.info
                            else -> state.updateDialogInfo
                        },
                    )
                }
            }
        }
        if (_uiState.value.shouldCheckForUpdatesOnStartup) {
            startupCheckJob = viewModelScope.launch {
                // 首屏绘制后再检查，给冷启动留出资源。
                delay(STARTUP_CHECK_DELAY_MS)
                if (_uiState.value.shouldCheckForUpdatesOnStartup) checkForUpdates(isStartupCheck = true)
            }
        }
    }

    fun onEvent(event: AppUpdateUiEvent) {
        when (event) {
            AppUpdateUiEvent.CheckForUpdates -> {
                startupCheckJob?.cancel()
                checkForUpdates()
            }
            AppUpdateUiEvent.DownloadUpdate -> downloadUpdate()
            AppUpdateUiEvent.IgnoreUpdate -> ignoreUpdate()
            AppUpdateUiEvent.ToggleCheckOnStartup -> toggleCheckOnStartup()
            is AppUpdateUiEvent.SetUpdateChannel -> setUpdateChannel(event.channel)
        }
    }

    fun dismissUpdate() {
        _uiState.update { it.copy(updateDialogInfo = null) }
    }

    suspend fun refreshDownload() = downloadRepository.refresh()

    fun showDownloadedUpdate() {
        downloadRepository.state.value.info?.let { info ->
            _uiState.update { it.copy(updateDialogInfo = info) }
        }
    }

    private fun downloadUpdate() {
        val state = _uiState.value
        if (state.isStartingDownload || state.downloadState.isBusy || state.downloadState.isReadyToInstall) return
        val info = state.updateDialogInfo ?: return
        _uiState.update { it.copy(updateDialogInfo = null, isStartingDownload = true) }
        applicationScope.launch {
            try {
                preferencesRepository.updateApplicationPreferences {
                    if (it.ignoredUpdateVersion == info.latestVersion) it.copy(ignoredUpdateVersion = null) else it
                }
                downloadRepository.startDownload(info)
            } finally {
                _uiState.update { it.copy(isStartingDownload = false) }
            }
        }
    }

    private fun ignoreUpdate() {
        val version = _uiState.value.updateDialogInfo?.latestVersion ?: return
        dismissUpdate()
        applicationScope.launch {
            if (downloadRepository.state.value.info?.latestVersion == version) {
                downloadRepository.acknowledgeInstallationRequest()
            }
            preferencesRepository.updateApplicationPreferences { it.copy(ignoredUpdateVersion = version) }
        }
    }

    private fun syncPreferences(preferences: ApplicationPreferences) {
        val hasChannelChanged = _uiState.value.updateChannel != preferences.updateChannel
        if (hasChannelChanged) updateCheckJob?.cancel()
        _uiState.update { state ->
            state.copy(
                shouldCheckForUpdatesOnStartup = preferences.shouldCheckForUpdatesOnStartup,
                updateChannel = preferences.updateChannel,
                updateState = if (hasChannelChanged) UpdateState.Idle else state.updateState,
                updateDialogInfo = if (hasChannelChanged) null else state.updateDialogInfo,
            )
        }
    }

    private fun checkForUpdates(isStartupCheck: Boolean = false) {
        if (updateCheckJob?.isActive == true) return
        val state = _uiState.value
        val download = downloadRepository.state.value
        if (download.info != null && (download.isBusy || download.isReadyToInstall)) {
            if (!isStartupCheck) _uiState.update { it.copy(updateDialogInfo = download.info) }
            return
        }
        when (val result = state.updateState) {
            UpdateState.Checking -> return
            is UpdateState.UpdateAvailable -> {
                if (download.status != AppUpdateDownloadStatus.FAILED) {
                    if (!isStartupCheck || preferences.value.ignoredUpdateVersion != result.info.latestVersion) {
                        _uiState.update { it.copy(updateDialogInfo = result.info) }
                    }
                    return
                }
            }
            UpdateState.Idle, UpdateState.UpToDate, UpdateState.Error -> Unit
        }
        _uiState.update { it.copy(updateState = UpdateState.Checking) }

        updateCheckJob = viewModelScope.launch {
            val versionName = withContext(ioDispatcher) {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }
            val result = when (val checkResult = appUpdateChecker.checkForUpdate(versionName, state.updateChannel)) {
                is AppUpdateResult.Available -> UpdateState.UpdateAvailable(checkResult.info)
                AppUpdateResult.UpToDate -> UpdateState.UpToDate
                AppUpdateResult.Failed -> UpdateState.Error
            }
            _uiState.update {
                it.copy(
                    updateState = result,
                    updateDialogInfo = (result as? UpdateState.UpdateAvailable)?.info?.takeUnless { info ->
                        isStartupCheck && preferences.value.ignoredUpdateVersion == info.latestVersion
                    },
                )
            }
        }
    }

    private fun toggleCheckOnStartup() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(shouldCheckForUpdatesOnStartup = !it.shouldCheckForUpdatesOnStartup)
            }
        }
    }

    private fun setUpdateChannel(channel: UpdateChannel) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(updateChannel = channel)
            }
        }
    }

    private companion object {
        const val STARTUP_CHECK_DELAY_MS = 2_000L
    }
}

@Stable
data class AppUpdateUiState(
    val updateState: UpdateState = UpdateState.Idle,
    val shouldCheckForUpdatesOnStartup: Boolean = false,
    val updateChannel: UpdateChannel = UpdateChannel.STABLE,
    val updateDialogInfo: AppUpdateInfo? = null,
    val downloadState: AppUpdateDownloadState = AppUpdateDownloadState(),
    val isStartingDownload: Boolean = false,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateState
    data object Error : UpdateState
}

sealed interface AppUpdateUiEvent {
    data object CheckForUpdates : AppUpdateUiEvent
    data object DownloadUpdate : AppUpdateUiEvent
    data object IgnoreUpdate : AppUpdateUiEvent
    data object ToggleCheckOnStartup : AppUpdateUiEvent
    data class SetUpdateChannel(val channel: UpdateChannel) : AppUpdateUiEvent
}
