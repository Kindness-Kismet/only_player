package one.only.player.core.domain

import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.Folder
import one.only.player.core.model.Sort
import one.only.player.core.model.StoragePath
import one.only.player.core.model.resolveSort

class GetPopularFoldersUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) {

    operator fun invoke(limit: Int = 5): Flow<List<Folder>> = combine(
        mediaRepository.getFoldersFlow(),
        preferencesRepository.applicationPreferences.distinctUntilChangedBy {
            PopularFoldersPreferencesKey(
                excludeFolders = it.excludeFolders,
                isRecycleBinEnabled = it.isRecycleBinEnabled,
                sortBy = it.sortBy,
                sortOrder = it.sortOrder,
            )
        },
    ) { folders, preferences ->
        val hasExclusions = preferences.excludeFolders.isNotEmpty()
        val rankedFolders = ArrayList<RankedFolder>(folders.size)

        for (folder in folders) {
            if (hasExclusions && preferences.isPathExcluded(StoragePath.of(folder.path))) {
                continue
            }
            val visibleMedia = if (preferences.isRecycleBinEnabled) {
                folder.mediaList.filterNot { it.isInRecycleBin }
            } else {
                folder.mediaList
            }
            if (visibleMedia.isEmpty()) continue

            var playedCount = 0
            var latestPlayedTime = 0L
            for (video in visibleMedia) {
                val playedTime = video.lastPlayedAt?.time ?: continue
                playedCount++
                if (playedTime > latestPlayedTime) {
                    latestPlayedTime = playedTime
                }
            }
            val visibleFolder = if (visibleMedia === folder.mediaList) folder else folder.copy(mediaList = visibleMedia)
            rankedFolders.add(
                RankedFolder(
                    folder = visibleFolder,
                    playedCount = playedCount,
                    latestPlayedTime = latestPlayedTime,
                    mediaCount = visibleMedia.size,
                ),
            )
        }

        val folderTieBreaker = preferences.resolveSort().folderComparator()
        rankedFolders.sortWith(
            RANKED_FOLDER_COMPARATOR.thenComparator { first, second ->
                folderTieBreaker.compare(first.folder, second.folder)
            },
        )
        rankedFolders.take(limit).map(RankedFolder::folder)
    }.flowOn(defaultDispatcher)

    private data class PopularFoldersPreferencesKey(
        val excludeFolders: List<StoragePath>,
        val isRecycleBinEnabled: Boolean,
        val sortBy: Sort.By,
        val sortOrder: Sort.Order,
    )

    private data class RankedFolder(
        val folder: Folder,
        val playedCount: Int,
        val latestPlayedTime: Long,
        val mediaCount: Int,
    )

    private companion object {
        val RANKED_FOLDER_COMPARATOR = compareByDescending<RankedFolder> { it.playedCount }
            .thenByDescending { it.latestPlayedTime }
            .thenByDescending { it.mediaCount }
    }
}
