package one.only.player.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import one.only.player.core.database.entities.MediumStateEntity

@Dao
interface MediumStateDao {

    @Upsert
    suspend fun upsert(mediumState: MediumStateEntity)

    @Transaction
    suspend fun update(
        uri: String,
        transform: (MediumStateEntity) -> MediumStateEntity,
    ) {
        upsert(transform(get(uri) ?: MediumStateEntity(uriString = uri)))
    }

    @Upsert
    suspend fun upsertAll(mediaStates: List<MediumStateEntity>)

    @Query("SELECT * FROM media_state WHERE uri = :uri")
    suspend fun get(uri: String): MediumStateEntity?

    @Query("SELECT * FROM media_state WHERE uri = :uri")
    fun getAsFlow(uri: String): Flow<MediumStateEntity?>

    @Query("SELECT * FROM media_state WHERE uri in (:uris)")
    suspend fun getAll(uris: List<String>): List<MediumStateEntity>

    @Query("SELECT * FROM media_state WHERE uri in (:uris)")
    fun getAllAsFlow(uris: List<String>): Flow<List<MediumStateEntity>>

    @Query("SELECT * FROM media_state")
    fun getAll(): Flow<List<MediumStateEntity>>

    // 观看历史按 URI 前缀过滤；前缀含 LIKE 通配符时由调用方保证转义
    @Query("SELECT * FROM media_state WHERE uri LIKE :uriPattern AND last_played_time IS NOT NULL ORDER BY last_played_time DESC")
    fun getWatchHistoryByUriPattern(uriPattern: String): Flow<List<MediumStateEntity>>

    @Query("SELECT external_subs FROM media_state WHERE external_subs != ''")
    suspend fun getNonEmptyExternalSubs(): List<String>

    @Query("DELETE FROM media_state WHERE uri in (:uris)")
    suspend fun delete(uris: List<String>)

    @Query("UPDATE media_state SET last_played_time = NULL WHERE uri = :uri")
    suspend fun clearLastPlayedTime(uri: String)

    @Query("UPDATE media_state SET last_played_time = NULL")
    suspend fun clearAllLastPlayedTimes()
}
