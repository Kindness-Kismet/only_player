package one.only.player.feature.player.cast

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.Logger
import one.only.player.core.common.di.ApplicationScope

// 统一管理 DLNA 设备发现、本地流媒体代理与远端播控状态机。
@Singleton
class CastSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val mediaServer = LocalMediaHttpServer(context)
    private val discovery = DlnaDiscovery(context)
    private val soapClient = DlnaSoapClient()

    private val _state = MutableStateFlow(CastSessionState())
    val state: StateFlow<CastSessionState> = _state.asStateFlow()

    private var discoveryJob: Job? = null
    private var connectJob: Job? = null
    private var pollingJob: Job? = null
    private var volumeJob: Job? = null
    private var lastSource: CastMediaSource? = null

    fun startDiscovery() {
        discoveryJob?.cancel()
        _state.update { it.copy(isScanning = true, errorReason = null) }
        discoveryJob = applicationScope.launch(ioDispatcher) {
            try {
                discovery.discover { device ->
                    addOrUpdateDiscoveredDevice(device)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "DLNA device discovery failed", exception)
            } finally {
                _state.update { it.copy(isScanning = false) }
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        _state.update { it.copy(isScanning = false) }
    }

    fun connectToManualAddress(
        rawAddress: String,
        source: CastMediaSource,
        startPositionMs: Long,
    ) {
        if (rawAddress.isBlank()) {
            _state.update { it.copy(errorReason = CastErrorReason.INVALID_ADDRESS) }
            return
        }
        connectJob?.cancel()
        pollingJob?.cancel()
        lastSource = source
        _state.update {
            it.copy(
                phase = CastPhase.CONNECTING,
                errorReason = null,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = source.durationMs.coerceAtLeast(0L),
            )
        }
        connectJob = applicationScope.launch(ioDispatcher) {
            var resolvedDevice: CastDevice? = null
            try {
                val device = discovery.probeDevice(rawAddress)
                resolvedDevice = device
                addOrUpdateDiscoveredDevice(device)
                _state.update { it.copy(activeDevice = device) }
                establishSession(
                    device = device,
                    source = source,
                    startPositionMs = startPositionMs,
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IllegalArgumentException) {
                Logger.error(TAG, "Invalid manual DLNA device address", exception)
                _state.update {
                    it.copy(
                        phase = CastPhase.IDLE,
                        errorReason = CastErrorReason.INVALID_ADDRESS,
                    )
                }
            } catch (exception: Exception) {
                Logger.error(TAG, "Manual DLNA probe failed", exception)
                _state.update {
                    it.copy(
                        phase = CastPhase.ERROR,
                        activeDevice = resolvedDevice ?: it.activeDevice,
                        errorReason = resolveErrorReason(exception),
                    )
                }
            }
        }
    }

    fun connectToDevice(
        device: CastDevice,
        source: CastMediaSource,
        startPositionMs: Long,
    ) {
        connectJob?.cancel()
        pollingJob?.cancel()
        lastSource = source
        _state.update {
            it.copy(
                phase = CastPhase.CONNECTING,
                activeDevice = device,
                errorReason = null,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = source.durationMs.coerceAtLeast(0L),
            )
        }
        connectJob = applicationScope.launch(ioDispatcher) {
            try {
                establishSession(
                    device = device,
                    source = source,
                    startPositionMs = startPositionMs,
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to start DLNA casting to ${device.host}", exception)
                val reason = resolveErrorReason(exception)
                _state.update {
                    it.copy(
                        phase = CastPhase.ERROR,
                        activeDevice = device,
                        errorReason = reason,
                    )
                }
            }
        }
    }

    fun retryConnection(fallbackSource: CastMediaSource? = null) {
        val current = _state.value
        val device = current.activeDevice ?: current.lastConnectedDevice ?: return
        val source = fallbackSource ?: lastSource ?: return
        connectToDevice(
            device = device,
            source = source,
            startPositionMs = current.positionMs,
        )
    }

    fun pushMedia(
        source: CastMediaSource,
        startPositionMs: Long = 0L,
    ) {
        val device = _state.value.activeDevice ?: return
        if (!_state.value.isCastingActive) return
        connectToDevice(
            device = device,
            source = source,
            startPositionMs = startPositionMs,
        )
    }

    fun play() {
        val device = _state.value.activeDevice ?: return
        if (!_state.value.isCastingActive) return
        _state.update { it.copy(transportState = CastTransportState.PLAYING) }
        launchControlAction("Play") { soapClient.play(device) }
    }

    fun pause() {
        val device = _state.value.activeDevice ?: return
        if (!_state.value.isCastingActive) return
        _state.update { it.copy(transportState = CastTransportState.PAUSED) }
        launchControlAction("Pause") { soapClient.pause(device) }
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else play()
    }

    fun seekTo(positionMs: Long) {
        val device = _state.value.activeDevice ?: return
        if (!_state.value.isCastingActive) return
        val clamped = clampPosition(positionMs, _state.value.durationMs)
        _state.update { it.copy(positionMs = clamped) }
        launchControlAction("Seek") { soapClient.seek(device, clamped) }
    }

    fun setTvVolume(volume: Int) {
        val device = _state.value.activeDevice ?: return
        if (!_state.value.isCastingActive) return
        val clamped = volume.coerceIn(0, 100)
        _state.update {
            it.copy(
                tvVolume = clamped,
                isTvMuted = clamped == 0,
            )
        }
        volumeJob?.cancel()
        volumeJob = applicationScope.launch(ioDispatcher) {
            // 滑动调节 TV 音量时做轻量防抖，高频 SOAP 请求合并后发送。
            delay(VOLUME_THROTTLE_MS)
            runCatching { soapClient.setVolume(device, clamped) }
                .onFailure { Logger.error(TAG, "Failed to set TV volume=$clamped", it) }
        }
    }

    fun stepTvVolume(delta: Int) {
        val target = (_state.value.tvVolume + delta).coerceIn(0, 100)
        setTvVolume(target)
    }

    fun setTvMuted(isMuted: Boolean) {
        val device = _state.value.activeDevice ?: return
        if (!_state.value.isCastingActive) return
        _state.update { it.copy(isTvMuted = isMuted) }
        launchControlAction("SetMute") { soapClient.setMute(device, isMuted) }
    }

    fun toggleTvMuted() {
        setTvMuted(!_state.value.isTvMuted)
    }

    fun clearError() {
        _state.update { it.copy(errorReason = null) }
    }

    fun disconnect(): Long {
        connectJob?.cancel()
        connectJob = null
        pollingJob?.cancel()
        pollingJob = null
        volumeJob?.cancel()
        volumeJob = null

        val snapshot = _state.value
        val device = snapshot.activeDevice
        val resumePositionMs = snapshot.positionMs.coerceAtLeast(0L)

        _state.update {
            it.copy(
                phase = CastPhase.IDLE,
                activeDevice = null,
                transportState = CastTransportState.STOPPED,
                errorReason = null,
                servedMediaUrl = null,
                localServerPort = 0,
            )
        }

        applicationScope.launch(ioDispatcher) {
            if (device != null) {
                runCatching { soapClient.stop(device) }
                    .onFailure { Logger.debug(TAG, "DLNA Stop during disconnect failed: ${it.message}") }
            }
            mediaServer.stop()
        }
        return resumePositionMs
    }

    fun debugSnapshot(): String {
        val current = _state.value
        return buildString {
            append("phase=").append(current.phase.name)
            append(",scanning=").append(current.isScanning)
            append(",devices=").append(current.devices.size)
            append(",device=").append(current.activeDevice?.friendlyName.orEmpty())
            append(",host=").append(current.activeDevice?.host.orEmpty())
            append(",transport=").append(current.transportState.name)
            append(",posMs=").append(current.positionMs)
            append(",durMs=").append(current.durationMs)
            append(",vol=").append(current.tvVolume)
            append(",muted=").append(current.isTvMuted)
            append(",port=").append(current.localServerPort)
            append(",error=").append(current.errorReason?.name.orEmpty())
        }
    }

    private suspend fun establishSession(
        device: CastDevice,
        source: CastMediaSource,
        startPositionMs: Long,
    ) = withContext(ioDispatcher) {
        val published = mediaServer.publish(source)
        soapClient.setAvTransportUri(
            device = device,
            mediaUrl = published.url,
            title = source.title,
            mimeType = published.mimeType,
            durationMs = source.durationMs,
        )
        soapClient.play(device)
        if (startPositionMs >= MIN_INITIAL_SEEK_MS) {
            runCatching { soapClient.seek(device, startPositionMs) }
                .onFailure { Logger.debug(TAG, "Initial cast seek skipped: ${it.message}") }
        }

        val remoteVolume = runCatching { soapClient.getVolume(device) }.getOrNull()
        val remoteMuted = runCatching { soapClient.getMute(device) }.getOrNull()

        _state.update {
            it.copy(
                phase = CastPhase.ACTIVE,
                activeDevice = device,
                lastConnectedDevice = device,
                transportState = CastTransportState.PLAYING,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = source.durationMs.coerceAtLeast(0L),
                tvVolume = remoteVolume ?: it.tvVolume,
                isTvMuted = remoteMuted ?: false,
                errorReason = null,
                servedMediaUrl = published.url,
                localServerPort = published.port,
            )
        }
        startPolling(device)
    }

    private fun startPolling(device: CastDevice) {
        pollingJob?.cancel()
        pollingJob = applicationScope.launch(ioDispatcher) {
            var consecutiveFailures = 0
            while (isActive && _state.value.isCastingActive && _state.value.activeDevice?.id == device.id) {
                delay(POLL_INTERVAL_MS)
                val pollResult = runCatching {
                    val positionInfo = soapClient.getPositionInfo(device)
                    val transportState = soapClient.getTransportState(device)
                    positionInfo to transportState
                }
                if (pollResult.isSuccess) {
                    consecutiveFailures = 0
                    val (positionInfo, transportState) = pollResult.getOrThrow()
                    _state.update { current ->
                        if (!current.isCastingActive) return@update current
                        // 本地已知时长优先保留，部分电视返回的占位时长由本地值覆盖，进度条保持准确。
                        val resolvedDurationMs = current.durationMs.takeIf { it > 0L }
                            ?: positionInfo.durationMs.takeIf { it > 0L }
                            ?: 0L
                        val rawPositionMs = positionInfo.positionMs.takeIf { it > 0L } ?: current.positionMs
                        val resolvedPositionMs = if (resolvedDurationMs > 0L) {
                            rawPositionMs.coerceIn(0L, resolvedDurationMs)
                        } else {
                            rawPositionMs
                        }
                        current.copy(
                            transportState = transportState,
                            positionMs = resolvedPositionMs,
                            durationMs = resolvedDurationMs,
                        )
                    }
                    continue
                }

                consecutiveFailures++
                Logger.debug(TAG, "DLNA poll failure #$consecutiveFailures: ${pollResult.exceptionOrNull()?.message}")
                if (consecutiveFailures >= MAX_POLL_FAILURES) {
                    _state.update {
                        if (!it.isCastingActive) return@update it
                        it.copy(
                            phase = CastPhase.ERROR,
                            errorReason = CastErrorReason.CONNECT_FAILED,
                        )
                    }
                    break
                }
            }
        }
    }

    private fun launchControlAction(
        actionName: String,
        block: () -> Unit,
    ) {
        applicationScope.launch(ioDispatcher) {
            runCatching(block).onFailure { exception ->
                Logger.error(TAG, "DLNA $actionName failed", exception)
            }
        }
    }

    private fun addOrUpdateDiscoveredDevice(device: CastDevice) {
        _state.update { current ->
            val filtered = current.devices.filterNot { it.id == device.id || it.locationUrl == device.locationUrl }
            val updated = buildList {
                val lastId = current.lastConnectedDevice?.id
                if (device.id == lastId) {
                    add(device)
                    addAll(filtered)
                } else {
                    addAll(filtered)
                    add(device)
                }
            }
            current.copy(devices = updated)
        }
    }

    private fun resolveErrorReason(exception: Throwable): CastErrorReason {
        val message = exception.message.orEmpty()
        return when {
            message.contains("No active local IPv4", ignoreCase = true) -> CastErrorReason.NO_NETWORK
            message.contains("Unable to open", ignoreCase = true) -> CastErrorReason.MEDIA_UNAVAILABLE
            exception is IOException -> CastErrorReason.CONNECT_FAILED
            else -> CastErrorReason.CONNECT_FAILED
        }
    }

    private fun clampPosition(
        positionMs: Long,
        durationMs: Long,
    ): Long {
        val nonNegative = positionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return nonNegative
        return nonNegative.coerceAtMost(durationMs)
    }

    companion object {
        private const val TAG = "CastSessionManager"
        private const val POLL_INTERVAL_MS = 1_000L
        private const val VOLUME_THROTTLE_MS = 100L
        private const val MIN_INITIAL_SEEK_MS = 1_500L
        private const val MAX_POLL_FAILURES = 3
    }
}
