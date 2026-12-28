package one.only.player.core.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.di.ApplicationScope
import one.only.player.core.database.dao.DirectoryDao
import one.only.player.core.model.Folder

// 进程级目录元数据缓存：仅监听 directories 表并常驻内存，供管理文件夹页秒开且随 Room 变更自动刷新。
@Singleton
class FolderDirectoryCache @Inject constructor(
    directoryDao: DirectoryDao,
    @ApplicationScope applicationScope: CoroutineScope,
    @Dispatcher(DispatcherType.Default) defaultDispatcher: CoroutineDispatcher,
) {
    val directoriesFlow: StateFlow<List<Folder>?> = directoryDao.getAll()
        .map { directories ->
            directories.map { directory ->
                Folder(
                    name = directory.name,
                    path = directory.path,
                    dateModified = directory.modified,
                    parentPath = directory.parentPath,
                    mediaList = emptyList(),
                )
            }
        }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = applicationScope,
            started = SharingStarted.Lazily,
            initialValue = null,
        )
}
