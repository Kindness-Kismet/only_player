package one.only.player.feature.player.service.audio

import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.toPrivateLogSummary
import one.only.player.feature.player.engine.media3.LabeledAudioExtractorsFactory
import one.only.player.feature.player.extensions.ExternalAudioTrack
import one.only.player.feature.player.extensions.addedAudioTracks
import one.only.player.feature.player.extensions.audioTrackIndex
import one.only.player.feature.player.extensions.copy
import one.only.player.feature.player.extensions.externalAudioTrackId
import one.only.player.feature.player.extensions.replaceCurrentMediaSourceItem
import one.only.player.feature.player.extensions.switchTrack
import one.only.player.feature.player.service.CustomCommands

internal data class PendingExternalAudioSelection(
    val mediaId: String,
    val audioTrackId: String?,
)

@OptIn(UnstableApi::class)
internal fun mergeExternalAudioSources(
    videoSource: MediaSource,
    externalAudioTracks: List<ExternalAudioTrack>,
    createDataSourceFactory: (Uri, Map<String, String>) -> DataSource.Factory,
): MediaSource {
    if (externalAudioTracks.isEmpty()) return videoSource
    val audioSources = externalAudioTracks.map { track ->
        val audioUri = track.uri.toUri()
        val dataSourceFactory = createDataSourceFactory(audioUri, emptyMap())
        val extractorsFactory = LabeledAudioExtractorsFactory(
            delegate = DefaultExtractorsFactory(),
            externalAudioId = track.id,
            externalAudioLabel = track.label,
        )
        DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .createMediaSource(MediaItem.fromUri(audioUri))
    }
    // 对齐周期起点并保留原时长，较短的外挂音频下主视频时间线保持完整。
    return MergingMediaSource(
        true,
        false,
        videoSource,
        *audioSources.toTypedArray(),
    )
}

@OptIn(UnstableApi::class)
internal fun selectPendingExternalAudioIfAvailable(
    player: Player,
    tracks: Tracks,
    pendingSelection: PendingExternalAudioSelection?,
    onCleared: () -> Unit,
): Boolean {
    val selection = pendingSelection ?: return false
    if (player.currentMediaItem?.mediaId != selection.mediaId) return false
    val supportedAudioTracks = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
    val targetIndex = if (selection.audioTrackId == null) {
        if (supportedAudioTracks.isNotEmpty()) 0 else -1
    } else {
        supportedAudioTracks
            .indexOfFirst { group ->
                val rawId = group.getTrackFormat(0).id
                rawId != null && ExternalAudioTrack(selection.audioTrackId, "", "").matchesTrackId(rawId)
            }
            .takeIf { it >= 0 } ?: return false
    }
    onCleared()
    player.switchTrack(C.TRACK_TYPE_AUDIO, targetIndex)
    return true
}

@OptIn(UnstableApi::class)
internal fun handleAddAudioTrackCommand(
    tag: String,
    args: Bundle,
    player: Player?,
    onPendingSelection: (PendingExternalAudioSelection) -> Unit,
): SessionResult {
    val uriString = args.getString(CustomCommands.AUDIO_TRACK_URI_KEY)
    if (uriString.isNullOrBlank()) {
        Logger.info(tag, "Add audio track rejected: empty uri")
        return SessionResult(SessionError.ERROR_BAD_VALUE)
    }
    val activePlayer = player ?: run {
        Logger.info(tag, "Add audio track rejected: player unavailable")
        return SessionResult(SessionError.ERROR_BAD_VALUE)
    }
    val currentMediaItem = activePlayer.currentMediaItem ?: run {
        Logger.info(tag, "Add audio track rejected: current media item unavailable")
        return SessionResult(SessionError.ERROR_BAD_VALUE)
    }
    if (currentMediaItem.mediaId != args.getString(CustomCommands.AUDIO_MEDIA_ID_KEY)) {
        return SessionResult(SessionError.ERROR_BAD_VALUE)
    }

    val audioUri = uriString.toUri()
    val trackId = ExternalAudioTrack.idForUri(audioUri.toString())
    val fallbackLabel = audioUri.lastPathSegment.orEmpty()
    val label = args.getString(CustomCommands.AUDIO_TRACK_LABEL_KEY)?.takeIf(String::isNotBlank) ?: fallbackLabel
    val existingTracks = currentMediaItem.mediaMetadata.addedAudioTracks
    val audioTrack = ExternalAudioTrack(id = trackId, uri = audioUri.toString(), label = label)
    onPendingSelection(PendingExternalAudioSelection(currentMediaItem.mediaId, trackId))

    if (existingTracks.any { it.id == trackId }) {
        selectPendingExternalAudioIfAvailable(
            player = activePlayer,
            tracks = activePlayer.currentTracks,
            pendingSelection = PendingExternalAudioSelection(currentMediaItem.mediaId, trackId),
            onCleared = {},
        )
        return SessionResult(SessionResult.RESULT_SUCCESS)
    }

    val updatedMediaItem = currentMediaItem.copy(
        positionMs = activePlayer.currentPosition,
        audioTrackIndex = null,
        addedAudioTracks = existingTracks + audioTrack,
    )
    activePlayer.replaceCurrentMediaSourceItem(updatedMediaItem)
    Logger.info(tag, "Added external audio track: audio=${audioUri.toPrivateLogSummary()}")
    return SessionResult(SessionResult.RESULT_SUCCESS)
}

@OptIn(UnstableApi::class)
internal fun handleRemoveAudioTrackCommand(
    tag: String,
    args: Bundle,
    player: Player?,
    onPendingSelection: (PendingExternalAudioSelection?) -> Unit,
): SessionResult {
    val trackId = args.getString(CustomCommands.AUDIO_TRACK_ID_KEY)
        ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
    val activePlayer = player ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
    val currentMediaItem = activePlayer.currentMediaItem ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
    if (currentMediaItem.mediaId != args.getString(CustomCommands.AUDIO_MEDIA_ID_KEY)) {
        return SessionResult(SessionError.ERROR_BAD_VALUE)
    }
    val existingTracks = currentMediaItem.mediaMetadata.addedAudioTracks
    if (existingTracks.none { it.id == trackId }) {
        return SessionResult(SessionError.ERROR_BAD_VALUE)
    }

    val remainingTracks = existingTracks.filterNot { it.id == trackId }
    val remainingIds = remainingTracks.map(ExternalAudioTrack::id)
    val audioTracks = activePlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
    val selectedTrack = audioTracks.firstOrNull { it.isSelected }
    val selectedExternalId = selectedTrack?.externalAudioTrackId(existingTracks.map(ExternalAudioTrack::id))
    val nextSelectionId = when {
        selectedExternalId == trackId -> null
        selectedExternalId != null && selectedExternalId in remainingIds -> selectedExternalId
        else -> null
    }
    onPendingSelection(
        if (selectedExternalId == trackId || nextSelectionId != null) {
            PendingExternalAudioSelection(currentMediaItem.mediaId, nextSelectionId)
        } else {
            null
        },
    )
    val updatedMediaItem = currentMediaItem.copy(
        positionMs = activePlayer.currentPosition,
        audioTrackIndex = if (selectedExternalId == trackId) 0 else currentMediaItem.mediaMetadata.audioTrackIndex,
        addedAudioTracks = remainingTracks,
    )
    activePlayer.replaceCurrentMediaSourceItem(updatedMediaItem)
    Logger.info(tag, "Removed external audio track id=${trackId.take(40)}")
    return SessionResult(SessionResult.RESULT_SUCCESS)
}
