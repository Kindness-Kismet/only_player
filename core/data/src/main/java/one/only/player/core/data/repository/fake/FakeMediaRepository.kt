package one.only.player.core.data.repository.fake

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import one.only.player.core.data.models.RemotePlaybackInfo
import one.only.player.core.data.models.VideoState
import one.only.player.core.data.repository.FolderSummary
import one.only.player.core.data.repository.MediaMoveProgress
import one.only.player.core.data.repository.MediaMoveSummary
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.isRemotePlaybackStateKey
import one.only.player.core.model.Folder
import one.only.player.core.model.StoragePath
import one.only.player.core.model.SubtitleCalibration
import one.only.player.core.model.Video

class FakeMediaRepository : MediaRepository {

    val videos = mutableListOf<Video>()
    val directories = mutableListOf<Folder>()
    private val recycleBinUris = mutableSetOf<String>()
    private val originalPaths = mutableMapOf<String, String>()

    override fun getVideosFlow(): Flow<List<Video>> = flowOf(
        videos.map { video ->
            video.copy(isInRecycleBin = video.uriString in recycleBinUris)
        },
    )

    override fun getVideosFlowFromFolderPath(folderPath: String): Flow<List<Video>> = flowOf(
        videos.filter { it.parentPath == folderPath }.map { video ->
            video.copy(isInRecycleBin = video.uriString in recycleBinUris)
        },
    )

    override fun getRecycleBinVideosFlow(): Flow<List<Video>> = flowOf(
        videos.filter { it.uriString in recycleBinUris }.map { it.copy(isInRecycleBin = true) },
    )

    override fun getWatchHistoryVideosFlow(): Flow<List<Video>> = flowOf(
        videos.filter { video ->
            video.uriString !in recycleBinUris && (video.lastPlayedAt?.time ?: 0L) > 0L
        }.sortedByDescending { it.lastPlayedAt?.time ?: 0L },
    )

    override fun getRemoteWatchHistoryVideosFlow(): Flow<List<Video>> = flowOf(
        videos.filter { video -> video.uriString.isRemotePlaybackStateKey() && (video.lastPlayedAt?.time ?: 0L) > 0L },
    )

    override fun observeFolderSummaries(): Flow<List<FolderSummary>> = flowOf(
        directories.sortedByDescending { it.dateModified }.map { folder ->
            FolderSummary(
                path = StoragePath.of(folder.path),
                modified = folder.dateModified,
                total = folder.mediaList.size,
                recycled = folder.mediaList.count { it.uriString in recycleBinUris },
                totalBytes = folder.mediaList.sumOf { it.size },
                recycledBytes = folder.mediaList.filter { it.uriString in recycleBinUris }.sumOf { it.size },
            )
        },
    )

    override fun getFoldersFlow(): Flow<List<Folder>> = flowOf(
        directories.map { folder ->
            folder.copy(
                mediaList = folder.mediaList.map { video ->
                    video.copy(isInRecycleBin = video.uriString in recycleBinUris)
                },
            )
        },
    )

    override fun getFolderDirectoriesFlow(): Flow<List<Folder>> = flowOf(
        directories.map { folder -> folder.copy(mediaList = emptyList()) },
    )

    override fun getCachedFolderDirectories(): List<Folder> = directories.map { folder ->
        folder.copy(mediaList = emptyList())
    }

    override suspend fun getVideoByUri(uri: String): Video? = videos.find { video ->
        video.uriString == uri || video.path == uri
    }

    override suspend fun getVideoState(uri: String): VideoState? = null

    override suspend fun getVideoState(uris: List<String>): VideoState? = null

    override suspend fun getCanonicalMediaUri(uri: String): String {
        if (uri.isRemotePlaybackStateKey()) return uri
        return videos.find { video ->
            video.uriString == uri || video.path == uri
        }?.uriString ?: uri
    }

    override fun getRemotePlaybackStatesFlow(stateKeys: List<String>): Flow<Map<String, RemotePlaybackInfo>> = flowOf(emptyMap())

    override suspend fun updateMediumLastPlayedTime(uri: String, lastPlayedTime: Long) {
    }

    override suspend fun clearMediumLastPlayedTime(uri: String) {
    }

    override suspend fun clearAllLastPlayedTimes() {
    }

    override suspend fun updateMediumPosition(uri: String, position: Long) {
    }

    override suspend fun markVideosAsPlayed(uris: List<String>) {
    }

    override suspend fun markVideosAsUnplayed(uris: List<String>) {
    }

    override suspend fun updateMediumPlaybackSpeed(uri: String, playbackSpeed: Float) {
    }

    override suspend fun updateMediumAudioTrack(uri: String, audioTrackIndex: Int) {
    }

    override suspend fun updateMediumSubtitleTrack(uri: String, subtitleTrackKey: String) {
    }

    override suspend fun updateMediumZoom(uri: String, zoom: Float) {
    }

    override suspend fun addExternalSubtitleToMedium(uri: String, subtitleUri: Uri) {
    }

    override suspend fun updateExternalSubs(uri: String, externalSubs: List<Uri>) {
    }

    override suspend fun updateSubtitleDelay(uri: String, delay: Long) {
    }

    override suspend fun updateSubtitleSpeed(uri: String, speed: Float) {
    }

    override suspend fun getOrCreateSubtitleCalibration(
        uri: String,
        subtitleKey: String,
        trackIndex: Int,
    ): SubtitleCalibration = SubtitleCalibration.Default

    override suspend fun saveSubtitleCalibration(
        uri: String,
        subtitleKey: String,
        calibration: SubtitleCalibration,
    ) {
    }

    override suspend fun moveVideosToRecycleBin(uris: List<String>): List<String> {
        val movedUris = mutableListOf<String>()
        uris.forEach { uri ->
            val video = videos.find { it.uriString == uri } ?: return@forEach
            originalPaths.putIfAbsent(uri, video.path)
            movedUris += uri
        }
        recycleBinUris.addAll(uris)
        return movedUris
    }

    override suspend fun moveVideosToFolder(
        uris: List<String>,
        targetFolderPath: String,
        shouldCancel: () -> Boolean,
        onProgress: (MediaMoveProgress) -> Unit,
    ): MediaMoveSummary {
        val count = uris.distinct().size
        onProgress(MediaMoveProgress(completedCount = count, totalCount = count))
        return MediaMoveSummary(movedCount = count)
    }

    override suspend fun moveFoldersToFolder(
        folderPaths: List<String>,
        targetFolderPath: String,
        shouldCancel: () -> Boolean,
        onProgress: (MediaMoveProgress) -> Unit,
    ): MediaMoveSummary {
        val count = folderPaths.distinct().size
        onProgress(MediaMoveProgress(completedCount = count, totalCount = count))
        return MediaMoveSummary(movedCount = count)
    }

    override suspend fun restoreVideosFromRecycleBin(uris: List<String>): List<String> {
        recycleBinUris.removeAll(uris.toSet())
        uris.forEach(originalPaths::remove)
        return uris
    }
}
