package one.only.player.settings.screens.about

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.data.repository.AppUpdateChecker
import one.only.player.core.data.repository.AppUpdateResult
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.AppUpdateInfo
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.UpdateChannel

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val appUpdateChecker: AppUpdateChecker,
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
        if (_uiState.value.shouldCheckForUpdatesOnStartup) {
            startupCheckJob = viewModelScope.launch {
                // 首屏绘制后再检查，避免与冷启动争抢资源。
                delay(STARTUP_CHECK_DELAY_MS)
                if (_uiState.value.shouldCheckForUpdatesOnStartup) checkForUpdates()
            }
        }
    }

    fun onEvent(event: AppUpdateUiEvent) {
        when (event) {
            AppUpdateUiEvent.CheckForUpdates -> {
                startupCheckJob?.cancel()
                checkForUpdates()
            }
            AppUpdateUiEvent.ToggleCheckOnStartup -> toggleCheckOnStartup()
            is AppUpdateUiEvent.SetUpdateChannel -> setUpdateChannel(event.channel)
        }
    }

    fun dismissUpdate() {
        _uiState.update { it.copy(updateDialogInfo = null) }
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

    private fun checkForUpdates() {
        val state = _uiState.value
        when (val result = state.updateState) {
            UpdateState.Checking -> return
            is UpdateState.UpdateAvailable -> {
                _uiState.update { it.copy(updateDialogInfo = result.info) }
                return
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
                    updateDialogInfo = (result as? UpdateState.UpdateAvailable)?.info,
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
    data object ToggleCheckOnStartup : AppUpdateUiEvent
    data class SetUpdateChannel(val channel: UpdateChannel) : AppUpdateUiEvent
}
