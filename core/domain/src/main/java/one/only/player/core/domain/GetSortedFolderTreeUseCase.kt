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
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Folder
import one.only.player.core.model.StoragePath
import one.only.player.core.model.directorySortOverrides
import one.only.player.core.model.resolveSort

class GetSortedFolderTreeUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    operator fun invoke(folderPath: String? = null): Flow<Folder?> = combine(
        mediaRepository.getFoldersFlow(),
        preferencesRepository.applicationPreferences.distinctUntilChangedBy {
            Triple((it.sortBy to it.sortOrder) to it.directorySortOverrides(), it.excludeFolders, it.isRecycleBinEnabled)
        },
    ) { folders, preferences ->
        val folderByPath = folders.associateBy(Folder::path)
        val currentFolder = folderPath?.let { path ->
            folderByPath[path] ?: return@combine null
        } ?: Folder.rootFolder

        val childrenByParent = folders.groupBy(Folder::parentPath)
        val hasExclusions = preferences.excludeFolders.isNotEmpty()
        val currentSort = preferences.resolveSort(StoragePath.of(currentFolder.path).takeUnless(StoragePath::isRoot))
        val visibleMedia = currentFolder.mediaList
            .filterVisible(preferences.isRecycleBinEnabled)
            .sortedWith(currentSort.videoComparator())
        val childFolders = buildSortedChildren(
            parentPath = currentFolder.path,
            childrenByParent = childrenByParent,
            preferences = preferences,
            hasExclusions = hasExclusions,
        ).sortedWith(currentSort.folderComparator())

        val result = currentFolder.copy(
            mediaList = visibleMedia,
            folderList = childFolders,
        )
        if (folderPath == null) result.getInitialFolderWithContent() else result
    }.flowOn(defaultDispatcher)

    private fun Folder.getInitialFolderWithContent(): Folder = when {
        mediaList.isEmpty() && folderList.size == 1 -> folderList.first().getInitialFolderWithContent()
        else -> this
    }

    private fun buildSortedChildren(
        parentPath: String,
        childrenByParent: Map<String?, List<Folder>>,
        preferences: ApplicationPreferences,
        hasExclusions: Boolean,
    ): List<Folder> {
        val directChildren = childrenByParent[parentPath] ?: return emptyList()
        val result = ArrayList<Folder>(directChildren.size)
        for (directory in directChildren) {
            val directoryStoragePath = if (hasExclusions || preferences.directoryQuickSettings.isNotEmpty()) {
                StoragePath.of(directory.path)
            } else {
                null
            }
            if (hasExclusions && directoryStoragePath != null && preferences.isPathExcluded(directoryStoragePath)) {
                continue
            }

            val sort = preferences.resolveSort(directoryStoragePath?.takeUnless(StoragePath::isRoot))
            val childFolders = buildSortedChildren(
                parentPath = directory.path,
                childrenByParent = childrenByParent,
                preferences = preferences,
                hasExclusions = hasExclusions,
            )
            val visibleMedia = directory.mediaList.filterVisible(preferences.isRecycleBinEnabled)
            if (visibleMedia.isEmpty() && childFolders.isEmpty()) continue

            result.add(
                Folder(
                    name = directory.name,
                    path = directory.path,
                    dateModified = directory.dateModified,
                    mediaList = if (visibleMedia.size > 1) visibleMedia.sortedWith(sort.videoComparator()) else visibleMedia,
                    folderList = if (childFolders.size > 1) childFolders.sortedWith(sort.folderComparator()) else childFolders,
                ),
            )
        }
        return result
    }

    private fun List<one.only.player.core.model.Video>.filterVisible(
        isRecycleBinEnabled: Boolean,
    ): List<one.only.player.core.model.Video> {
        if (!isRecycleBinEnabled) return this
        return filterNot { it.isInRecycleBin }
    }
}
