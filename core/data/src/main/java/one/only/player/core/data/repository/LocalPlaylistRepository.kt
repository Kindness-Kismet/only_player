package one.only.player.core.data.repository

import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.database.DatabaseTransactionRunner
import one.only.player.core.database.dao.PlaylistDao
import one.only.player.core.database.entities.PlaylistEntity
import one.only.player.core.database.entities.PlaylistItemEntity
import one.only.player.core.database.relations.PlaylistWithCount
import one.only.player.core.model.Playlist
import one.only.player.core.model.PlaylistItem
import one.only.player.core.model.StoragePath
import one.only.player.core.model.Video

class LocalPlaylistRepository @Inject constructor(
    private val dao: PlaylistDao,
    private val databaseTransactionRunner: DatabaseTransactionRunner,
) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<Playlist>> = dao.observePlaylists().map { rows ->
        rows.map(PlaylistWithCount::toModel)
    }

    override fun observeItems(playlistId: Long): Flow<List<PlaylistItem>> = dao.observeItems(playlistId).map { entities ->
        entities.map(PlaylistItemEntity::toModel)
    }

    override suspend fun getById(id: Long): Playlist? {
        val entity = dao.getById(id) ?: return null
        return entity.toModel(itemCount = dao.getItems(id).size)
    }

    override suspend fun getItems(playlistId: Long): List<PlaylistItem> = dao.getItems(playlistId).map(PlaylistItemEntity::toModel)

    override suspend fun create(title: String): Long {
        val now = System.currentTimeMillis()
        return dao.insert(
            PlaylistEntity(
                title = title.trim().ifBlank { DEFAULT_PLAYLIST_TITLE },
                createdAt = now,
                updatedAt = now,
                sortOrder = now,
            ),
        )
    }

    override suspend fun rename(
        id: Long,
        title: String,
    ) {
        val current = dao.getById(id) ?: return
        val normalizedTitle = title.trim().ifBlank { return }
        dao.update(
            current.copy(
                title = normalizedTitle,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun delete(id: Long) {
        if (id <= 0L) return
        dao.deleteItemsByPlaylist(id)
        dao.delete(id)
    }

    override suspend fun clear() {
        dao.clearItems()
        dao.clear()
    }

    override suspend fun addVideos(
        playlistId: Long,
        videos: List<Video>,
    ): Int {
        if (playlistId <= 0L) return 0
        return databaseTransactionRunner.runInTransaction {
            dao.getById(playlistId) ?: return@runInTransaction 0
            val existingItems = dao.getItems(playlistId)
            val existingUris = existingItems.mapTo(HashSet(existingItems.size)) { it.mediaUri }
            val now = System.currentTimeMillis()
            val maxExistingSortOrder = existingItems.maxOfOrNull(PlaylistItemEntity::sortOrder) ?: 0L
            var nextSortOrder = maxOf(now, maxExistingSortOrder + 1L)
            val toInsert = ArrayList<PlaylistItemEntity>()
            videos.distinctBy(Video::uriString).forEach { video ->
                if (video.uriString.isBlank() || video.isInRecycleBin) return@forEach
                if (!existingUris.add(video.uriString)) return@forEach
                toInsert.add(
                    PlaylistItemEntity(
                        playlistId = playlistId,
                        mediaUri = video.uriString,
                        mediaPath = video.path,
                        title = video.nameWithExtension,
                        sortOrder = nextSortOrder++,
                        addedAt = now,
                    ),
                )
            }
            if (toInsert.isEmpty()) return@runInTransaction 0
            val insertedIds = dao.insertItems(toInsert)
            val addedCount = insertedIds.count { it > 0L }
            if (addedCount > 0) {
                dao.touch(playlistId, System.currentTimeMillis())
            }
            addedCount
        }
    }

    override suspend fun removeItems(ids: List<Long>) {
        val safeIds = ids.distinct().filter { it > 0L }
        if (safeIds.isEmpty()) return
        databaseTransactionRunner.runInTransaction {
            safeIds.chunked(SQLITE_VARIABLE_LIMIT).forEach { chunk ->
                dao.deleteItems(chunk)
            }
        }
    }

    override suspend fun updateLocalVideoTarget(
        oldLocalUri: String,
        newLocalUri: String,
        newLocalPath: String,
        newTitle: String,
    ) {
        val items = dao.getItemsByMediaUri(oldLocalUri)
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        val duplicateIds = mutableListOf<Long>()
        val updatedItems = mutableListOf<PlaylistItemEntity>()
        val touchedPlaylists = mutableSetOf<Long>()
        items.forEach { current ->
            val duplicate = dao.findItemByPlaylistAndUri(current.playlistId, newLocalUri)
            if (duplicate != null && duplicate.id != current.id) {
                duplicateIds += current.id
                return@forEach
            }
            updatedItems += current.copy(
                mediaUri = newLocalUri,
                mediaPath = newLocalPath,
                title = newTitle,
            )
            touchedPlaylists += current.playlistId
        }
        if (duplicateIds.isNotEmpty()) {
            duplicateIds.chunked(SQLITE_VARIABLE_LIMIT).forEach { chunk ->
                dao.deleteItems(chunk)
            }
        }
        if (updatedItems.isNotEmpty()) dao.updateItems(updatedItems)
        touchedPlaylists.forEach { playlistId -> dao.touch(playlistId, now) }
    }

    override suspend fun updateLocalFolderPath(
        oldPath: String,
        newPath: String,
    ) {
        val oldStoragePath = StoragePath.of(oldPath.canonicalPathOrSelf())
        val oldPrefixLength = oldStoragePath.value.length
        val updatedItems = dao.getAllItems().mapNotNull { current ->
            val canonicalPath = StoragePath.of(current.mediaPath.canonicalPathOrSelf())
            if (!canonicalPath.isInside(oldStoragePath)) return@mapNotNull null
            current.copy(
                mediaPath = replacePathPrefix(
                    canonicalPath = canonicalPath,
                    oldPrefixLength = oldPrefixLength,
                    newPath = newPath,
                ),
            )
        }
        if (updatedItems.isNotEmpty()) {
            dao.updateItems(updatedItems)
        }
    }

    private fun replacePathPrefix(
        canonicalPath: StoragePath,
        oldPrefixLength: Int,
        newPath: String,
    ): String {
        // 大小写归一不改变长度，按前缀长度截取即可保留原路径的真实写法
        val relativePath = canonicalPath.value.drop(oldPrefixLength).trimStart(StoragePath.SEPARATOR)
        if (relativePath.isBlank()) return newPath
        return File(newPath, relativePath).path
    }

    private companion object {
        const val DEFAULT_PLAYLIST_TITLE = "Playlist"
        const val SQLITE_VARIABLE_LIMIT = 900
    }
}

private fun PlaylistWithCount.toModel(): Playlist = playlist.toModel(itemCount = itemCount, coverUri = coverUri)

private fun PlaylistEntity.toModel(
    itemCount: Int,
    coverUri: String? = null,
): Playlist = Playlist(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    sortOrder = sortOrder,
    itemCount = itemCount,
    coverUri = coverUri,
)

private fun PlaylistItemEntity.toModel(): PlaylistItem = PlaylistItem(
    id = id,
    playlistId = playlistId,
    mediaUri = mediaUri,
    mediaPath = mediaPath,
    title = title,
    sortOrder = sortOrder,
    addedAt = addedAt,
)
