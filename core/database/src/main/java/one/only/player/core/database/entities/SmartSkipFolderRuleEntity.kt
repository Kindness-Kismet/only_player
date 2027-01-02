package one.only.player.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// 文件夹默认片头片尾规则，路径列按 NOCASE 比较以兼容外部存储大小写变化。
@Entity(tableName = "smart_skip_folder_rule")
data class SmartSkipFolderRuleEntity(
    @PrimaryKey
    @ColumnInfo(name = "folder_path", collate = ColumnInfo.NOCASE)
    val folderPath: String,
    @ColumnInfo(name = "intro_duration_ms")
    val introDurationMs: Long = 0L,
    @ColumnInfo(name = "outro_duration_ms")
    val outroDurationMs: Long = 0L,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L,
)
