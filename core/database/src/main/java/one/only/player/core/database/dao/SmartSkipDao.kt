package one.only.player.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import one.only.player.core.database.entities.SmartSkipDetectionEntity
import one.only.player.core.database.entities.SmartSkipFolderRuleEntity

@Dao
interface SmartSkipDao {

    @Query("SELECT * FROM smart_skip_folder_rule WHERE folder_path = :folderPath COLLATE NOCASE LIMIT 1")
    fun observeFolderRule(folderPath: String): Flow<SmartSkipFolderRuleEntity?>

    @Query("SELECT * FROM smart_skip_folder_rule WHERE folder_path = :folderPath COLLATE NOCASE LIMIT 1")
    suspend fun getFolderRule(folderPath: String): SmartSkipFolderRuleEntity?

    @Upsert
    suspend fun upsertFolderRule(rule: SmartSkipFolderRuleEntity)

    @Query("DELETE FROM smart_skip_folder_rule WHERE folder_path = :folderPath COLLATE NOCASE")
    suspend fun deleteFolderRule(folderPath: String)

    @Query("SELECT * FROM smart_skip_detection WHERE media_uri = :mediaUri LIMIT 1")
    fun observeDetection(mediaUri: String): Flow<SmartSkipDetectionEntity?>

    @Query("SELECT * FROM smart_skip_detection WHERE media_uri = :mediaUri LIMIT 1")
    suspend fun getDetection(mediaUri: String): SmartSkipDetectionEntity?

    @Upsert
    suspend fun upsertDetection(detection: SmartSkipDetectionEntity)

    @Upsert
    suspend fun upsertDetections(detections: List<SmartSkipDetectionEntity>)

    @Query("DELETE FROM smart_skip_detection WHERE media_uri IN (:mediaUris)")
    suspend fun deleteDetectionsByUris(mediaUris: List<String>)
}
