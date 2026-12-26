package one.only.player.feature.player.extensions

import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi

internal const val SUBTITLE_DISABLED_KEY = "disabled"

// 轨道组对应的外挂字幕 id；内嵌轨道返回 null
@UnstableApi
internal fun Tracks.Group.externalSubtitleId(externalSubtitleIds: Collection<String>): String? = getTrackFormat(0).id.toExternalSubtitleId(externalSubtitleIds)

// 轨道组对应的外挂音轨 id；内嵌轨道返回 null
@UnstableApi
internal fun Tracks.Group.externalAudioTrackId(externalAudioTrackIds: Collection<String>): String? {
    val rawId = getTrackFormat(0).id ?: return null
    val normalizedId = rawId.withoutTrackPeriodPrefix()
    return externalAudioTrackIds.firstOrNull { candidate ->
        normalizedId == candidate || normalizedId.startsWith("$candidate:")
    }
}

@UnstableApi
internal fun Tracks.Group.subtitleKey(externalSubtitleIds: Collection<String>, index: Int): String {
    externalSubtitleId(externalSubtitleIds)?.let { return it }
    val format = getTrackFormat(0)
    return format.id?.withoutTrackPeriodPrefix()?.let { "embedded:id:$it" }
        ?: "embedded:index:$index:0"
}
