package one.only.player.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import one.only.player.core.database.entities.DirectoryEntity
import one.only.player.core.database.relations.DirectoryWithMedia

@Dao
interface DirectoryDao {

    @Upsert
    suspend fun upsert(directory: DirectoryEntity)

    @Upsert
    suspend fun upsertAll(directories: List<DirectoryEntity>)

    @Query("SELECT * FROM directories")
    fun getAll(): Flow<List<DirectoryEntity>>

    @Query("SELECT * FROM directories")
    suspend fun getAllOnce(): List<DirectoryEntity>

    @Query("SELECT * FROM directories WHERE path IN (:paths)")
    suspend fun getAllByPaths(paths: List<String>): List<DirectoryEntity>

    // 首页只取目录摘要，不为统计卡片加载整个媒体库的音轨和字幕。
    @Query(
        """
        SELECT d.path, d.last_modified AS modified, COUNT(*) AS total,
               SUM(CASE WHEN s.is_in_recycle_bin = 1 THEN 1 ELSE 0 END) AS recycled,
               COALESCE(SUM(m.size), 0) AS totalBytes,
               COALESCE(SUM(CASE WHEN s.is_in_recycle_bin = 1 THEN m.size ELSE 0 END), 0) AS recycledBytes
        FROM directories d JOIN media m ON m.parent_path = d.path
        LEFT JOIN media_state s ON s.uri = m.uri
        GROUP BY d.path ORDER BY d.last_modified DESC, d.path
        """,
    )
    fun observeVideoCounts(): Flow<List<DirectoryVideoCount>>

    @Transaction
    @Query("SELECT * FROM directories")
    fun getAllWithMedia(): Flow<List<DirectoryWithMedia>>

    @Query("DELETE FROM directories WHERE path in (:paths)")
    suspend fun delete(paths: List<String>)
}

data class DirectoryVideoCount(
    val path: String,
    val modified: Long,
    val total: Int,
    val recycled: Int,
    val totalBytes: Long = 0L,
    val recycledBytes: Long = 0L,
)
