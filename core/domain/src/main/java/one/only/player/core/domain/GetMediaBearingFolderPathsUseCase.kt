package one.only.player.core.domain

import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.StoragePath

class GetMediaBearingFolderPathsUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    // 自身直接含可见媒体的目录，仅子目录的中间层级排除在外
    operator fun invoke(): Flow<Set<StoragePath>> = combine(
        mediaRepository.getFoldersFlow(),
        preferencesRepository.applicationPreferences.distinctUntilChangedBy {
            it.excludeFolders to it.isRecycleBinEnabled
        },
    ) { folders, preferences ->
        val hasExclusions = preferences.excludeFolders.isNotEmpty()
        folders.mapNotNullTo(HashSet(folders.size)) { folder ->
            val path = StoragePath.of(folder.path)
            if (hasExclusions && preferences.isPathExcluded(path)) return@mapNotNullTo null

            val hasVisibleMedia = if (preferences.isRecycleBinEnabled) {
                folder.mediaList.any { !it.isInRecycleBin }
            } else {
                folder.mediaList.isNotEmpty()
            }
            if (!hasVisibleMedia) return@mapNotNullTo null

            path
        }
    }
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)
}
