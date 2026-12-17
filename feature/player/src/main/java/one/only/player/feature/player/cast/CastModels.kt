package one.only.player.feature.player.cast

import android.net.Uri
import androidx.compose.runtime.Stable

enum class CastPhase {
    IDLE,
    CONNECTING,
    ACTIVE,
    ERROR,
}

enum class CastTransportState {
    STOPPED,
    PLAYING,
    PAUSED,
    BUFFERING,
}

enum class CastErrorReason {
    CONNECT_FAILED,
    INVALID_ADDRESS,
    NO_NETWORK,
    MEDIA_UNAVAILABLE,
}

@Stable
data class CastDevice(
    val id: String,
    val friendlyName: String,
    val modelName: String,
    val host: String,
    val locationUrl: String,
    val avTransportControlUrl: String,
    val renderingControlUrl: String?,
)

data class CastMediaSource(
    val uri: Uri,
    val title: String,
    val mimeType: String? = null,
    val durationMs: Long = 0L,
)

@Stable
data class CastSessionState(
    val isScanning: Boolean = false,
    val devices: List<CastDevice> = emptyList(),
    val phase: CastPhase = CastPhase.IDLE,
    val activeDevice: CastDevice? = null,
    val lastConnectedDevice: CastDevice? = null,
    val transportState: CastTransportState = CastTransportState.STOPPED,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val tvVolume: Int = DEFAULT_TV_VOLUME,
    val isTvMuted: Boolean = false,
    val errorReason: CastErrorReason? = null,
    val servedMediaUrl: String? = null,
    val localServerPort: Int = 0,
) {
    val isCastingActive: Boolean
        get() = phase == CastPhase.ACTIVE

    val isConnecting: Boolean
        get() = phase == CastPhase.CONNECTING

    val isRemoteControlled: Boolean
        get() = phase == CastPhase.ACTIVE || phase == CastPhase.CONNECTING

    val isPlaying: Boolean
        get() = transportState == CastTransportState.PLAYING

    val isBuffering: Boolean
        get() = transportState == CastTransportState.BUFFERING

    companion object {
        const val DEFAULT_TV_VOLUME = 50
    }
}
