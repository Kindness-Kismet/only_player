package one.only.player.feature.player.service.subtitle

import androidx.media3.common.C
import androidx.media3.common.Tracks
import one.only.player.feature.player.extensions.SUBTITLE_DISABLED_KEY
import one.only.player.feature.player.extensions.externalSubtitleIds
import one.only.player.feature.player.extensions.subtitleKey
import one.only.player.feature.player.extensions.switchTrack
import one.only.player.feature.player.service.SmartTrackFilter
import one.only.player.feature.player.service.externalSubtitleIdSet

internal class SubtitleTrackSelector(
    private val preferredLanguageProvider: () -> String,
) {

    fun switchToRememberedOrBestSubtitleTrack(
        player: androidx.media3.common.Player,
        textTracks: List<Tracks.Group>,
        rememberedSubtitleKey: String?,
        shouldFallbackToBest: Boolean,
    ): Boolean {
        if (rememberedSubtitleKey == SUBTITLE_DISABLED_KEY) {
            player.switchTrack(C.TRACK_TYPE_TEXT, -1)
            return true
        }
        val externalIds = player.externalSubtitleIds()
        val rememberedIndex = textTracks.indices.firstOrNull { index ->
            textTracks[index].subtitleKey(externalIds, index) == rememberedSubtitleKey
        }
        val index = rememberedIndex ?: if (shouldFallbackToBest && textTracks.isNotEmpty()) {
            SmartTrackFilter.findBestSubtitleTrackIndex(
                textTracks = textTracks,
                externalSubtitleIds = player.externalSubtitleIdSet(),
                preferredSubtitleLanguage = preferredLanguageProvider(),
            )
        } else {
            return false
        }
        player.switchTrack(C.TRACK_TYPE_TEXT, index)
        return true
    }

    fun supportedTextTracks(tracks: Tracks): List<Tracks.Group> = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && it.isSupported }
}
