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
import one.only.player.core.model.directorySortOverrides
import one.only.player.core.model.resolveSort

class GetSortedFoldersUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) {

    operator fun invoke(): Flow<List<Folder>> = combine(
        mediaRepository.getFoldersFlow(),
        preferencesRepository.applicationPreferences.distinctUntilChangedBy {
            Triple((it.sortBy to it.sortOrder) to it.directorySortOverrides(), it.excludeFolders, it.isRecycleBinEnabled)
        },
    ) { folders, preferences ->
        val sort = Sort(by = preferences.sortBy, order = preferences.sortOrder)
        val hasExclusions = preferences.excludeFolders.isNotEmpty()
        val hasDirectoryOverrides = preferences.directoryQuickSettings.isNotEmpty()
        val visibleDirectories = ArrayList<Folder>(folders.size)

        for (folder in folders) {
            val directoryPath = if (hasExclusions || hasDirectoryOverrides) StoragePath.of(folder.path) else null
            if (hasExclusions && directoryPath != null && preferences.isPathExcluded(directoryPath)) {
                continue
            }

            val visibleMedia = if (preferences.isRecycleBinEnabled) {
                folder.mediaList.filterNot { it.isInRecycleBin }
            } else {
                folder.mediaList
            }
            if (visibleMedia.isEmpty()) continue

            val folderSort = if (hasDirectoryOverrides) preferences.resolveSort(directoryPath) else sort
            val sortedMedia = if (visibleMedia.size > 1) {
                visibleMedia.sortedWith(folderSort.videoComparator())
            } else {
                visibleMedia
            }
            visibleDirectories.add(folder.copy(mediaList = sortedMedia))
        }

        visibleDirectories.sortedWith(sort.folderComparator())
    }.flowOn(defaultDispatcher)
}
