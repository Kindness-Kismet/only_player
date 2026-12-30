package one.only.player.feature.player.service.playback

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import one.only.player.core.common.PlaybackProgressLog
import one.only.player.core.common.extensions.getFilenameFromUri
import one.only.player.core.common.extensions.getPath
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.model.PlayerPreferences
import one.only.player.feature.player.extensions.addedSubtitleIds
import one.only.player.feature.player.extensions.audioTrackIndex
import one.only.player.feature.player.extensions.isExplicitPlaybackQueue
import one.only.player.feature.player.extensions.localParentPath
import one.only.player.feature.player.extensions.positionMs
import one.only.player.feature.player.extensions.remoteDirectoryPath
import one.only.player.feature.player.extensions.remoteFilePath
import one.only.player.feature.player.extensions.remoteProtocol
import one.only.player.feature.player.extensions.remoteServerId
import one.only.player.feature.player.extensions.requestHeaders
import one.only.player.feature.player.extensions.setExtras
import one.only.player.feature.player.extensions.subtitleDelayMilliseconds
import one.only.player.feature.player.extensions.subtitleSpeed
import one.only.player.feature.player.extensions.subtitleTrackKey
import one.only.player.feature.player.extensions.videoZoom
import one.only.player.feature.player.service.subtitle.ExternalSubtitleLoader

internal class PlaybackMetadataLoader(
    private val context: Context,
    private val mediaRepository: MediaRepository,
    private val playbackStateCoordinator: PlaybackStateCoordinator,
    private val externalSubtitleLoader: ExternalSubtitleLoader,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val loadPermits = Semaphore(8)

    suspend fun load(
        mediaItems: List<MediaItem>,
        preferences: PlayerPreferences,
        artworkUri: Uri,
        isVideoEffectsAvailable: Boolean,
        shouldPreparePlayback: Boolean,
    ): List<MediaItem> = withContext(ioDispatcher) {
        mediaItems.map { mediaItem ->
            async {
                loadItem(mediaItem, preferences, artworkUri, isVideoEffectsAvailable, shouldPreparePlayback)
            }
        }.awaitAll()
    }

    private suspend fun loadItem(
        mediaItem: MediaItem,
        preferences: PlayerPreferences,
        artworkUri: Uri,
        isVideoEffectsAvailable: Boolean,
        shouldPreparePlayback: Boolean,
    ): MediaItem = loadPermits.withPermit {
        val uri = mediaItem.mediaId.toUri()
        val playbackStateUri = playbackStateCoordinator.resolvePlaybackStateUri(mediaItem)
        val primaryState = mediaRepository.getVideoState(playbackStateUri)
        val fallbackState = playbackStateCoordinator.playbackStateCandidates(mediaItem)
            .firstOrNull { it != playbackStateUri }
            ?.let { mediaRepository.getVideoState(it) }
        playbackStateCoordinator.migrateFallbackStateToPlaybackStateUri(playbackStateUri, primaryState, fallbackState)
        val state = playbackStateCoordinator.mergeVideoState(primaryState, fallbackState)
        PlaybackProgressLog.event(
            "metadata.selected",
            "mediaId=${PlaybackProgressLog.mediaId(mediaItem.mediaId)} stateId=${PlaybackProgressLog.mediaId(playbackStateUri)} " +
                "primaryPositionMs=${primaryState?.position} fallbackPositionMs=${fallbackState?.position} " +
                "metadataPositionMs=${mediaItem.mediaMetadata.positionMs} " +
                "selectedPositionMs=${mediaItem.mediaMetadata.positionMs ?: state?.position} " +
                "resume=${preferences.resume} shouldPreparePlayback=$shouldPreparePlayback",
        )
        val video = mediaRepository.getVideoByUri(playbackStateUri)
        val metadata = mediaItem.mediaMetadata
        val externalSubs = state?.externalSubs.orEmpty()
        // 候选队列只读取数据库元数据，文件探测与字幕转换留到实际播放时执行。
        val restoredConfigs = if (shouldPreparePlayback) {
            externalSubtitleLoader.buildConfigurations(externalSubs, preferences.subtitleTextEncoding)
        } else {
            emptyList()
        }
        // 起播关键路径跳过 MediaMetadataRetriever，未收录时长的远端与本地流由 ExoPlayer 首帧回调补齐。
        val durationMs = metadata.durationMs ?: video?.duration?.takeIf { it > 0L }
        val mediaPath = video?.path ?: context.getPath(uri) ?: uri.path
        val isLocalUri = uri.scheme == ContentResolver.SCHEME_FILE || uri.scheme == ContentResolver.SCHEME_CONTENT
        mediaItem.buildUpon()
            .setSubtitleConfigurations(
                externalSubtitleLoader.mergeConfigurations(
                    existing = mediaItem.localConfiguration?.subtitleConfigurations.orEmpty(),
                    incoming = restoredConfigs,
                ),
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(metadata.title ?: video?.nameWithExtension ?: context.getFilenameFromUri(uri))
                    .setArtworkUri(artworkUri)
                    .setDurationMs(durationMs)
                    .setExtras(
                        positionMs = metadata.positionMs ?: state?.position,
                        videoScale = metadata.videoZoom ?: state?.videoScale,
                        audioTrackIndex = metadata.audioTrackIndex ?: state?.audioTrackIndex,
                        subtitleTrackKey = metadata.subtitleTrackKey ?: state?.subtitleTrackKey,
                        subtitleDelayMilliseconds = metadata.subtitleDelayMilliseconds ?: state?.subtitleDelayMilliseconds,
                        subtitleSpeed = metadata.subtitleSpeed ?: state?.subtitleSpeed,
                        addedSubtitleIds = (metadata.addedSubtitleIds + externalSubs.map(Uri::toString)).distinct(),
                        videoWidth = video?.width,
                        videoHeight = video?.height,
                        isApproximateSeekEnabled = isLocalUri && mediaPath?.endsWith(".mkv", ignoreCase = true) == true,
                        isVideoEffectsAvailable = isVideoEffectsAvailable,
                        requestHeaders = metadata.requestHeaders,
                        remoteServerId = metadata.remoteServerId,
                        remoteFilePath = metadata.remoteFilePath,
                        remoteProtocol = metadata.remoteProtocol,
                        localParentPath = metadata.localParentPath ?: video?.parentPath,
                        remoteDirectoryPath = metadata.remoteDirectoryPath,
                        isExplicitPlaybackQueue = metadata.isExplicitPlaybackQueue,
                    )
                    .build(),
            )
            .build()
    }
}
