package one.only.player.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// 缓存单集音频指纹识别出的片头片尾区间，并记录文件元信息以判断失效。
@Entity(tableName = "smart_skip_detection")
data class SmartSkipDetectionEntity(
    @PrimaryKey
    @ColumnInfo(name = "media_uri")
    val mediaUri: String,
    @ColumnInfo(name = "file_last_modified")
    val fileLastModified: Long,
    @ColumnInfo(name = "file_size")
    val fileSize: Long,
    @ColumnInfo(name = "intro_start_ms")
    val introStartMs: Long?,
    @ColumnInfo(name = "intro_end_ms")
    val introEndMs: Long?,
    @ColumnInfo(name = "outro_start_ms")
    val outroStartMs: Long?,
    @ColumnInfo(name = "outro_end_ms")
    val outroEndMs: Long?,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
