package one.only.player.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "media",
    indices = [
        Index(value = ["path"]),
        Index(value = ["parent_path"]),
    ],
)
data class MediumEntity(
    @PrimaryKey
    @ColumnInfo(name = "uri")
    val uriString: String,
    @ColumnInfo(name = "path", collate = ColumnInfo.NOCASE) val path: String,
    @ColumnInfo(name = "filename") val name: String,
    @ColumnInfo(name = "parent_path", collate = ColumnInfo.NOCASE) val parentPath: String,
    @ColumnInfo(name = "last_modified") val modified: Long,
    @ColumnInfo(name = "size") val size: Long,
    @ColumnInfo(name = "width") val width: Int,
    @ColumnInfo(name = "height") val height: Int,
    @ColumnInfo(name = "duration") val duration: Long,
    @ColumnInfo(name = "media_store_id") val mediaStoreId: Long,

    // 媒体补充信息
    @ColumnInfo(name = "format") val format: String? = null,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
)
