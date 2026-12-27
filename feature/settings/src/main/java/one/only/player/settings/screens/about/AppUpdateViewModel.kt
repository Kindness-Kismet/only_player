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
                _uiState.update { it.copy(downloadState = download) }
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
            AppUpdateUiEvent.ShowDownloadedUpdate -> showDownloadedUpdate()
            AppUpdateUiEvent.DownloadUpdate -> downloadUpdate()
            is AppUpdateUiEvent.CancelDownload -> applicationScope.launch { downloadRepository.cancelDownload(event.downloadId) }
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
        val download = downloadRepository.state.value
        if (state.isStartingDownload || download.isBusy) return
        val info = state.updateDialogInfo ?: return
        val ready = download.takeIf { it.isReadyToInstall }
        if (ready?.matchesPackage(info) == true) return
        _uiState.update { it.copy(isStartingDownload = true, updateState = UpdateState.Idle) }
        applicationScope.launch {
            try {
                preferencesRepository.updateApplicationPreferences {
                    if (it.ignoredUpdateVersion == info.latestVersion) it.copy(ignoredUpdateVersion = null) else it
                }
                downloadRepository.startDownload(info, replaceReady = ready?.info)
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
        if (updateCheckJob?.isActive == true || _uiState.value.isStartingDownload) return
        val channel = _uiState.value.updateChannel
        val download = downloadRepository.state.value
        if (download.isBusy) {
            if (!isStartupCheck) showDownloadedUpdate()
            return
        }
        _uiState.update { it.copy(updateState = UpdateState.Checking, updateDialogInfo = if (isStartupCheck) it.updateDialogInfo else null) }

        updateCheckJob = viewModelScope.launch {
            downloadRepository.refresh(shouldClearFailure = !isStartupCheck)
            val versionName = withContext(ioDispatcher) {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }
            val result = when (val checkResult = appUpdateChecker.checkForUpdate(versionName, channel)) {
                is AppUpdateResult.Available -> UpdateState.UpdateAvailable(checkResult.info)
                AppUpdateResult.UpToDate -> UpdateState.UpToDate
                AppUpdateResult.Failed -> UpdateState.Error
            }
            _uiState.update { state ->
                val ready = state.downloadState.takeIf { it.isReadyToInstall }
                val candidate = (result as? UpdateState.UpdateAvailable)?.info
                val shouldShow = candidate != null &&
                    !state.downloadState.isBusy &&
                    !state.isStartingDownload &&
                    (!isStartupCheck || (preferences.value.ignoredUpdateVersion != candidate.latestVersion && ready?.matchesPackage(candidate) != true))
                state.copy(
                    updateState = result,
                    updateDialogInfo = state.updateDialogInfo ?: candidate.takeIf { shouldShow },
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
    data object ShowDownloadedUpdate : AppUpdateUiEvent
    data object DownloadUpdate : AppUpdateUiEvent
    data class CancelDownload(val downloadId: Long) : AppUpdateUiEvent
    data object IgnoreUpdate : AppUpdateUiEvent
    data object ToggleCheckOnStartup : AppUpdateUiEvent
    data class SetUpdateChannel(val channel: UpdateChannel) : AppUpdateUiEvent
}
