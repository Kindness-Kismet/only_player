package one.only.player.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import one.only.player.core.database.dao.DirectoryDao
import one.only.player.core.database.dao.FavoriteItemDao
import one.only.player.core.database.dao.MediumDao
import one.only.player.core.database.dao.MediumStateDao
import one.only.player.core.database.dao.PlaybackMarkDao
import one.only.player.core.database.dao.PlaylistDao
import one.only.player.core.database.dao.RemoteServerDao
import one.only.player.core.database.dao.SmartSkipDao
import one.only.player.core.database.dao.SubtitleCalibrationDao
import one.only.player.core.database.entities.AudioStreamInfoEntity
import one.only.player.core.database.entities.DirectoryEntity
import one.only.player.core.database.entities.FavoriteItemEntity
import one.only.player.core.database.entities.MediumEntity
import one.only.player.core.database.entities.MediumStateEntity
import one.only.player.core.database.entities.PlaybackMarkEntity
import one.only.player.core.database.entities.PlaylistEntity
import one.only.player.core.database.entities.PlaylistItemEntity
import one.only.player.core.database.entities.RemoteServerEntity
import one.only.player.core.database.entities.SmartSkipFolderRuleEntity
import one.only.player.core.database.entities.SubtitleCalibrationEntity
import one.only.player.core.database.entities.SubtitleStreamInfoEntity
import one.only.player.core.database.entities.VideoStreamInfoEntity

@Database(
    entities = [
        DirectoryEntity::class,
        MediumEntity::class,
        MediumStateEntity::class,
        VideoStreamInfoEntity::class,
        AudioStreamInfoEntity::class,
        SubtitleStreamInfoEntity::class,
        RemoteServerEntity::class,
        FavoriteItemEntity::class,
        PlaybackMarkEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        SubtitleCalibrationEntity::class,
        SmartSkipFolderRuleEntity::class,
    ],
    version = 17,
    exportSchema = true,
)
abstract class MediaDatabase : RoomDatabase() {

    abstract fun mediumDao(): MediumDao

    abstract fun mediumStateDao(): MediumStateDao

    abstract fun directoryDao(): DirectoryDao

    abstract fun remoteServerDao(): RemoteServerDao

    abstract fun favoriteItemDao(): FavoriteItemDao

    abstract fun playbackMarkDao(): PlaybackMarkDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun subtitleCalibrationDao(): SubtitleCalibrationDao

    abstract fun smartSkipDao(): SmartSkipDao

    companion object {
        const val DATABASE_NAME = "media_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 创建 media_state 新表
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_state` (
                        `uri` TEXT NOT NULL, 
                        `playback_position` INTEGER NOT NULL DEFAULT 0, 
                        `audio_track_index` INTEGER, 
                        `subtitle_track_index` INTEGER, 
                        `playback_speed` REAL, 
                        `last_played_time` INTEGER, 
                        `external_subs` TEXT NOT NULL DEFAULT '', 
                        `video_scale` REAL NOT NULL DEFAULT 1, 
                        PRIMARY KEY(`uri`)
                    )
                    """,
                )

                // 为 uri 列创建索引
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_media_state_uri` ON `media_state` (`uri`)
                    """,
                )

                // 将 media 表数据迁移到 media_state
                db.execSQL(
                    """
                    INSERT INTO `media_state` (
                        `uri`, 
                        `playback_position`, 
                        `audio_track_index`, 
                        `subtitle_track_index`, 
                        `playback_speed`, 
                        `last_played_time`, 
                        `external_subs`, 
                        `video_scale`
                    ) 
                    SELECT 
                        `uri`, 
                        `playback_position`, 
                        `audio_track_index`, 
                        `subtitle_track_index`, 
                        `playback_speed`, 
                        `last_played_time`, 
                        `external_subs`, 
                        `video_scale` 
                    FROM `media`
                    """,
                )

                // 为新 media 结构创建临时表
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_new` (
                        `uri` TEXT NOT NULL, 
                        `path` TEXT NOT NULL, 
                        `filename` TEXT NOT NULL, 
                        `parent_path` TEXT NOT NULL, 
                        `last_modified` INTEGER NOT NULL, 
                        `size` INTEGER NOT NULL, 
                        `width` INTEGER NOT NULL, 
                        `height` INTEGER NOT NULL, 
                        `duration` INTEGER NOT NULL, 
                        `media_store_id` INTEGER NOT NULL, 
                        `format` TEXT, 
                        `thumbnail_path` TEXT, 
                        PRIMARY KEY(`uri`)
                    )
                    """,
                )

                // 将旧 media 表数据迁移到新表
                db.execSQL(
                    """
                    INSERT INTO `media_new` (
                        `uri`, 
                        `path`, 
                        `filename`, 
                        `parent_path`, 
                        `last_modified`, 
                        `size`, 
                        `width`, 
                        `height`, 
                        `duration`, 
                        `media_store_id`, 
                        `format`, 
                        `thumbnail_path`
                    ) 
                    SELECT 
                        `uri`, 
                        `path`, 
                        `filename`, 
                        `parent_path`, 
                        `last_modified`, 
                        `size`, 
                        `width`, 
                        `height`, 
                        `duration`, 
                        `media_store_id`, 
                        `format`, 
                        `thumbnail_path` 
                    FROM `media`
                    """,
                )

                // 删除旧 media 表
                db.execSQL("DROP TABLE `media`")

                // 将 media_new 重命名为 media
                db.execSQL("ALTER TABLE `media_new` RENAME TO `media`")

                // 重建 media 表索引
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_media_uri` ON `media` (`uri`)
                    """,
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_media_path` ON `media` (`path`)
                    """,
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 删除 path 唯一索引
                db.execSQL("DROP INDEX IF EXISTS `index_media_path`")

                // 以非唯一约束重建 path 索引
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_media_path` ON `media` (`path`)
                    """,
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media_state` ADD COLUMN `subtitle_delay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `media_state` ADD COLUMN `subtitle_speed` REAL NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media_state` ADD COLUMN `is_in_recycle_bin` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media_state` ADD COLUMN `original_path` TEXT")
                db.execSQL("ALTER TABLE `media_state` ADD COLUMN `original_parent_path` TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media_state` ADD COLUMN `original_file_name` TEXT")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `remote_server` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `protocol` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `port` INTEGER,
                        `path` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `password` TEXT NOT NULL,
                        `is_proxy_enabled` INTEGER NOT NULL DEFAULT 0,
                        `proxy_host` TEXT NOT NULL DEFAULT '',
                        `proxy_port` INTEGER
                    )
                    """,
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorite_item` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `parent_id` INTEGER,
                        `target_type` TEXT NOT NULL,
                        `target_key` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `local_uri` TEXT,
                        `local_path` TEXT,
                        `remote_server_id` INTEGER,
                        `remote_protocol` TEXT,
                        `remote_path` TEXT,
                        `remote_server_name` TEXT,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL
                    )
                    """,
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_favorite_item_target_key` ON `favorite_item` (`target_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_item_parent_id` ON `favorite_item` (`parent_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_item_target_type` ON `favorite_item` (`target_type`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playback_mark` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `media_uri` TEXT NOT NULL,
                        `position_ms` INTEGER NOT NULL,
                        `duration_ms` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL
                    )
                    """,
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_mark_media_uri_position_ms` ON `playback_mark` (`media_uri`, `position_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_mark_created_at` ON `playback_mark` (`created_at`)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_parent_path` ON `media` (`parent_path`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_directories_parent_path` ON `directories` (`parent_path`)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `playlist_item`")
                db.execSQL("DROP TABLE IF EXISTS `playlist`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL
                    )
                    """,
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_item` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `playlist_id` INTEGER NOT NULL,
                        `media_uri` TEXT NOT NULL,
                        `media_path` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `added_at` INTEGER NOT NULL
                    )
                    """,
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_item_playlist_id_media_uri` ON `playlist_item` (`playlist_id`, `media_uri`)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlist_id` ON `playlist_item` (`playlist_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_media_uri` ON `playlist_item` (`media_uri`)")
            }
        }

        // 目录路径列改用 NOCASE 比较，主键唯一性随之对大小写不敏感
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 仅大小写不同的旧目录行在新主键下会冲突，保留最早的一条；目录是派生数据，刷新会补全
                db.execSQL(
                    """
                    DELETE FROM `directories` WHERE rowid NOT IN (
                        SELECT MIN(rowid) FROM `directories` GROUP BY `path` COLLATE NOCASE
                    )
                    """,
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `directories_new` (
                        `path` TEXT NOT NULL COLLATE NOCASE,
                        `filename` TEXT NOT NULL,
                        `last_modified` INTEGER NOT NULL,
                        `parent_path` TEXT COLLATE NOCASE,
                        PRIMARY KEY(`path`)
                    )
                    """,
                )
                db.execSQL(
                    "INSERT INTO `directories_new` (`path`, `filename`, `last_modified`, `parent_path`) " +
                        "SELECT `path`, `filename`, `last_modified`, `parent_path` FROM `directories`",
                )
                db.execSQL("DROP TABLE `directories`")
                db.execSQL("ALTER TABLE `directories_new` RENAME TO `directories`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_directories_parent_path` ON `directories` (`parent_path`)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 重建父表前保存字幕校准，已有校准值由此避开外键级联清除。
                db.execSQL("CREATE TEMP TABLE subtitle_calibration_backup AS SELECT * FROM subtitle_calibration")
                db.execSQL(
                    """
                    CREATE TABLE media_state_new (
                        uri TEXT NOT NULL PRIMARY KEY,
                        playback_position INTEGER NOT NULL,
                        audio_track_index INTEGER,
                        subtitle_track_key TEXT,
                        playback_speed REAL,
                        last_played_time INTEGER,
                        external_subs TEXT NOT NULL,
                        video_scale REAL NOT NULL,
                        subtitle_delay INTEGER NOT NULL,
                        subtitle_speed REAL NOT NULL,
                        is_in_recycle_bin INTEGER NOT NULL,
                        original_path TEXT,
                        original_parent_path TEXT,
                        original_file_name TEXT
                    )
                    """,
                )
                db.execSQL(
                    """
                    INSERT INTO media_state_new
                    SELECT uri, playback_position, audio_track_index, NULL, playback_speed,
                        last_played_time, external_subs, video_scale, subtitle_delay, subtitle_speed,
                        is_in_recycle_bin, original_path, original_parent_path, original_file_name
                    FROM media_state
                    """,
                )
                db.execSQL("DROP TABLE media_state")
                db.execSQL("ALTER TABLE media_state_new RENAME TO media_state")
                db.execSQL("CREATE UNIQUE INDEX index_media_state_uri ON media_state(uri)")
                db.execSQL("INSERT OR REPLACE INTO subtitle_calibration SELECT * FROM subtitle_calibration_backup")
                db.execSQL("DROP TABLE subtitle_calibration_backup")
            }
        }

        // 旧校准值只由原选中轨道继承一次，其他字幕与重置结果保持原样
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subtitle_calibration` (
                        `media_uri` TEXT NOT NULL,
                        `subtitle_key` TEXT NOT NULL,
                        `delay_ms` INTEGER NOT NULL,
                        `speed` REAL NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`media_uri`, `subtitle_key`),
                        FOREIGN KEY(`media_uri`) REFERENCES `media_state`(`uri`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """,
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_subtitle_calibration_media_uri` ON `subtitle_calibration` (`media_uri`)",
                )
                db.execSQL(
                    """
                    INSERT INTO subtitle_calibration (media_uri, subtitle_key, delay_ms, speed, updated_at)
                    SELECT uri,
                        CASE WHEN subtitle_track_index >= 0 THEN 'legacy:' || subtitle_track_index ELSE 'legacy' END,
                        subtitle_delay, subtitle_speed, 0
                    FROM media_state WHERE subtitle_delay != 0 OR subtitle_speed != 1
                    """,
                )
            }
        }

        // media 路径列补齐 NOCASE 排序规则以命中索引，补充查询索引并清理重复主键索引。
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TEMP TABLE video_stream_info_backup AS SELECT * FROM video_stream_info")
                db.execSQL("CREATE TEMP TABLE audio_stream_info_backup AS SELECT * FROM audio_stream_info")
                db.execSQL("CREATE TEMP TABLE subtitle_stream_info_backup AS SELECT * FROM subtitle_stream_info")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_new` (
                        `uri` TEXT NOT NULL,
                        `path` TEXT NOT NULL COLLATE NOCASE,
                        `filename` TEXT NOT NULL,
                        `parent_path` TEXT NOT NULL COLLATE NOCASE,
                        `last_modified` INTEGER NOT NULL,
                        `size` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `duration` INTEGER NOT NULL,
                        `media_store_id` INTEGER NOT NULL,
                        `format` TEXT,
                        `thumbnail_path` TEXT,
                        PRIMARY KEY(`uri`)
                    )
                    """,
                )
                db.execSQL(
                    """
                    INSERT INTO `media_new` (
                        `uri`, `path`, `filename`, `parent_path`, `last_modified`,
                        `size`, `width`, `height`, `duration`, `media_store_id`,
                        `format`, `thumbnail_path`
                    )
                    SELECT
                        `uri`, `path`, `filename`, `parent_path`, `last_modified`,
                        `size`, `width`, `height`, `duration`, `media_store_id`,
                        `format`, `thumbnail_path`
                    FROM `media`
                    """,
                )
                db.execSQL("DROP TABLE `media`")
                db.execSQL("ALTER TABLE `media_new` RENAME TO `media`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_path` ON `media` (`path`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_parent_path` ON `media` (`parent_path`)")
                db.execSQL("INSERT OR REPLACE INTO `video_stream_info` SELECT * FROM video_stream_info_backup")
                db.execSQL("INSERT OR REPLACE INTO `audio_stream_info` SELECT * FROM audio_stream_info_backup")
                db.execSQL("INSERT OR REPLACE INTO `subtitle_stream_info` SELECT * FROM subtitle_stream_info_backup")
                db.execSQL("DROP TABLE video_stream_info_backup")
                db.execSQL("DROP TABLE audio_stream_info_backup")
                db.execSQL("DROP TABLE subtitle_stream_info_backup")

                db.execSQL("DROP INDEX IF EXISTS `index_media_state_uri`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_state_last_played_time` ON `media_state` (`last_played_time`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_state_is_in_recycle_bin` ON `media_state` (`is_in_recycle_bin`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_item_target_type_local_uri` ON `favorite_item` (`target_type`, `local_uri`)")
                db.execSQL("DROP INDEX IF EXISTS `index_playlist_item_playlist_id`")
            }
        }

        // 新增智能跳过文件夹默认规则与单集检测结果缓存表。
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_skip_folder_rule` (
                        `folder_path` TEXT NOT NULL COLLATE NOCASE,
                        `intro_duration_ms` INTEGER NOT NULL,
                        `outro_duration_ms` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`folder_path`)
                    )
                    """,
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_skip_detection` (
                        `media_uri` TEXT NOT NULL,
                        `file_last_modified` INTEGER NOT NULL,
                        `file_size` INTEGER NOT NULL,
                        `intro_start_ms` INTEGER,
                        `intro_end_ms` INTEGER,
                        `outro_start_ms` INTEGER,
                        `outro_end_ms` INTEGER,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`media_uri`)
                    )
                    """,
                )
            }
        }

        // 移除音频指纹自动识别后清理不再使用的检测缓存表。
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `smart_skip_detection`")
            }
        }
    }
}
