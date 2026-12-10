package one.only.player.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import one.only.player.core.database.entities.AudioStreamInfoEntity
import one.only.player.core.database.entities.MediumEntity
import one.only.player.core.database.entities.SubtitleStreamInfoEntity
import one.only.player.core.database.entities.VideoStreamInfoEntity
import one.only.player.core.database.relations.MediumWithInfo

@Dao
interface MediumDao {

    @Upsert
    suspend fun upsert(medium: MediumEntity)

    @Upsert
    suspend fun upsertAll(media: List<MediumEntity>)

    @Query("SELECT * FROM media WHERE uri = :uri")
    suspend fun get(uri: String): MediumEntity?

    @Query("SELECT uri FROM media WHERE uri = :uri LIMIT 1")
    suspend fun getUri(uri: String): String?

    // 外部存储大小写不敏感，同一文件的不同写法必须命中同一行
    @Query("SELECT * FROM media WHERE path = :path COLLATE NOCASE LIMIT 1")
    suspend fun getByPath(path: String): MediumEntity?

    @Query("SELECT uri FROM media WHERE path = :path COLLATE NOCASE LIMIT 1")
    suspend fun getUriByPath(path: String): String?

    @Query("SELECT * FROM media WHERE path COLLATE NOCASE IN (:paths)")
    suspend fun getAllByPaths(paths: List<String>): List<MediumEntity>

    @Query("SELECT * FROM media WHERE uri = :uri")
    fun getAsFlow(uri: String): Flow<MediumEntity?>

    @Query("SELECT * FROM media")
    fun getAll(): Flow<List<MediumEntity>>

    @Query("SELECT * FROM media")
    suspend fun getAllOnce(): List<MediumEntity>

    @Query("SELECT * FROM media WHERE parent_path = :directoryPath COLLATE NOCASE")
    suspend fun getAllFromDirectoryOnce(directoryPath: String): List<MediumEntity>

    @Query("SELECT COUNT(*) FROM media")
    suspend fun count(): Int

    @Query("SELECT DISTINCT parent_path FROM media")
    suspend fun getDistinctParentPaths(): List<String>

    @Query("SELECT uri FROM media WHERE duration <= 0 OR width <= 0 OR height <= 0")
    suspend fun getUrisNeedingMetadata(): List<String>

    @Transaction
    @Query("SELECT * FROM media WHERE uri = :uri")
    suspend fun getWithInfo(uri: String): MediumWithInfo?

    @Transaction
    @Query("SELECT * FROM media")
    fun getAllWithInfo(): Flow<List<MediumWithInfo>>

    @Transaction
    @Query("SELECT * FROM media WHERE parent_path = :directoryPath COLLATE NOCASE")
    fun getAllWithInfoFromDirectory(directoryPath: String): Flow<List<MediumWithInfo>>

    @Transaction
    @Query(
        """
        SELECT media.* FROM media
        INNER JOIN media_state ON media.uri = media_state.uri
        WHERE media_state.is_in_recycle_bin = 1
        """,
    )
    fun getRecycleBinWithInfo(): Flow<List<MediumWithInfo>>

    @Transaction
    @Query(
        """
        SELECT media.* FROM media
        INNER JOIN media_state ON media.uri = media_state.uri
        WHERE media_state.last_played_time IS NOT NULL AND media_state.is_in_recycle_bin = 0
        ORDER BY media_state.last_played_time DESC
        """,
    )
    fun getWatchHistoryWithInfo(): Flow<List<MediumWithInfo>>

    @Query("DELETE FROM media WHERE uri in (:uris)")
    suspend fun delete(uris: List<String>)

    @Upsert
    fun upsertVideoStreamInfo(videoStreamInfoEntity: VideoStreamInfoEntity)

    @Upsert
    fun upsertAudioStreamInfo(audioStreamInfoEntity: AudioStreamInfoEntity)

    @Upsert
    fun upsertSubtitleStreamInfo(subtitleStreamInfoEntity: SubtitleStreamInfoEntity)

    @Query(
        """
        UPDATE media
        SET duration = CASE WHEN duration <= 0 AND :duration > 0 THEN :duration ELSE duration END,
            width = CASE WHEN width <= 0 AND :width > 0 THEN :width ELSE width END,
            height = CASE WHEN height <= 0 AND :height > 0 THEN :height ELSE height END,
            format = COALESCE(format, :format)
        WHERE uri = :uri AND path = :path AND last_modified = :modified AND size = :size
        """,
    )
    suspend fun updateMetadataIfUnchanged(
        uri: String,
        path: String,
        modified: Long,
        size: Long,
        duration: Long,
        width: Int,
        height: Int,
        format: String?,
    ): Int

    @Upsert
    suspend fun upsertVideoStreams(streams: List<VideoStreamInfoEntity>)

    @Upsert
    suspend fun upsertAudioStreams(streams: List<AudioStreamInfoEntity>)

    @Upsert
    suspend fun upsertSubtitleStreams(streams: List<SubtitleStreamInfoEntity>)

    @Transaction
    suspend fun updateMediaInfoWithStreams(updates: List<MediaMetadataUpdate>) {
        if (updates.isEmpty()) return
        val matchedVideoStreams = ArrayList<VideoStreamInfoEntity>(updates.size)
        val matchedAudioStreams = ArrayList<AudioStreamInfoEntity>(updates.size * 2)
        val matchedSubtitleStreams = ArrayList<SubtitleStreamInfoEntity>(updates.size * 2)
        for (update in updates) {
            val updatedRows = updateMetadataIfUnchanged(
                uri = update.uriString,
                path = update.path,
                modified = update.modified,
                size = update.size,
                duration = update.duration,
                width = update.width,
                height = update.height,
                format = update.format,
            )
            if (updatedRows > 0) {
                update.videoStream?.let(matchedVideoStreams::add)
                matchedAudioStreams.addAll(update.audioStreams)
                matchedSubtitleStreams.addAll(update.subtitleStreams)
            }
        }
        if (matchedVideoStreams.isNotEmpty()) upsertVideoStreams(matchedVideoStreams)
        if (matchedAudioStreams.isNotEmpty()) upsertAudioStreams(matchedAudioStreams)
        if (matchedSubtitleStreams.isNotEmpty()) upsertSubtitleStreams(matchedSubtitleStreams)
    }
}

data class MediaMetadataUpdate(
    val uriString: String,
    val path: String,
    val modified: Long,
    val size: Long,
    val duration: Long,
    val width: Int,
    val height: Int,
    val format: String?,
    val videoStream: VideoStreamInfoEntity?,
    val audioStreams: List<AudioStreamInfoEntity>,
    val subtitleStreams: List<SubtitleStreamInfoEntity>,
)
