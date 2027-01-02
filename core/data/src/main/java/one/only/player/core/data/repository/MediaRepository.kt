package one.only.player.core.data.repository

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import one.only.player.core.data.models.RemotePlaybackInfo
import one.only.player.core.data.models.VideoState
import one.only.player.core.model.Folder
import one.only.player.core.model.StoragePath
import one.only.player.core.model.SubtitleCalibration
import one.only.player.core.model.Video

data class FolderSummary(
    val path: StoragePath,
    val modified: Long,
    val total: Int,
    val recycled: Int,
    val totalBytes: Long = 0L,
    val recycledBytes: Long = 0L,
)

interface MediaRepository {
    fun getVideosFlow(): Flow<List<Video>>
    fun getVideosFlowFromFolderPath(folderPath: String): Flow<List<Video>>
    suspend fun getVideosFromFolderOnce(folderPath: String): List<Video> = emptyList()
    fun getRecycleBinVideosFlow(): Flow<List<Video>>
    fun getWatchHistoryVideosFlow(): Flow<List<Video>>
    fun getRemoteWatchHistoryVideosFlow(): Flow<List<Video>>
    fun getFoldersFlow(): Flow<List<Folder>>
    fun observeFolderSummaries(): Flow<List<FolderSummary>>
    fun getFolderDirectoriesFlow(): Flow<List<Folder>> = getFoldersFlow()
    fun getCachedFolderDirectories(): List<Folder>? = null

    suspend fun getVideoByUri(uri: String): Video?
    suspend fun getVideoState(uri: String): VideoState?
    suspend fun getVideoState(uris: List<String>): VideoState?
    suspend fun getCanonicalMediaUri(uri: String): String
    fun getRemotePlaybackStatesFlow(stateKeys: List<String>): Flow<Map<String, RemotePlaybackInfo>>

    suspend fun updateMediumLastPlayedTime(uri: String, lastPlayedTime: Long)
    suspend fun clearMediumLastPlayedTime(uri: String)
    suspend fun clearAllLastPlayedTimes()
    suspend fun updateMediumPosition(uri: String, position: Long)
    suspend fun markVideosAsPlayed(uris: List<String>)
    suspend fun markVideosAsUnplayed(uris: List<String>)
    suspend fun updateMediumPlaybackSpeed(uri: String, playbackSpeed: Float)
    suspend fun updateMediumAudioTrack(uri: String, audioTrackIndex: Int)
    suspend fun updateMediumSubtitleTrack(uri: String, subtitleTrackKey: String)
    suspend fun updateMediumZoom(uri: String, zoom: Float)
    suspend fun addExternalSubtitleToMedium(uri: String, subtitleUri: Uri)
    suspend fun updateExternalSubs(uri: String, externalSubs: List<Uri>)
    suspend fun updateSubtitleDelay(uri: String, delay: Long)
    suspend fun updateSubtitleSpeed(uri: String, speed: Float)

    suspend fun getOrCreateSubtitleCalibration(
        uri: String,
        subtitleKey: String,
        trackIndex: Int,
    ): SubtitleCalibration

    suspend fun saveSubtitleCalibration(
        uri: String,
        subtitleKey: String,
        calibration: SubtitleCalibration,
    )

    suspend fun moveVideosToRecycleBin(uris: List<String>): List<String>
    suspend fun moveVideosToFolder(
        uris: List<String>,
        targetFolderPath: String,
        shouldCancel: () -> Boolean = { false },
        onProgress: (MediaMoveProgress) -> Unit = {},
    ): MediaMoveSummary

    suspend fun moveFoldersToFolder(
        folderPaths: List<String>,
        targetFolderPath: String,
        shouldCancel: () -> Boolean = { false },
        onProgress: (MediaMoveProgress) -> Unit = {},
    ): MediaMoveSummary
    suspend fun restoreVideosFromRecycleBin(uris: List<String>): List<String>
}

data class MediaMoveSummary(
    val movedCount: Int = 0,
    val partiallyMovedCount: Int = 0,
    val failedCount: Int = 0,
    val canceledCount: Int = 0,
) {
    operator fun plus(other: MediaMoveSummary): MediaMoveSummary = MediaMoveSummary(
        movedCount = movedCount + other.movedCount,
        partiallyMovedCount = partiallyMovedCount + other.partiallyMovedCount,
        failedCount = failedCount + other.failedCount,
        canceledCount = canceledCount + other.canceledCount,
    )
}

data class MediaMoveProgress(
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val currentName: String? = null,
    val copiedBytes: Long = 0,
    val totalBytes: Long = 0,
)
