package one.only.player.core.data.models

import android.net.Uri

data class VideoState(
    val path: String,
    val position: Long?,
    val audioTrackIndex: Int?,
    val subtitleTrackKey: String?,
    val playbackSpeed: Float?,
    val externalSubs: List<Uri>,
    val videoScale: Float,
    val subtitleDelayMilliseconds: Long,
    val subtitleSpeed: Float,
)
