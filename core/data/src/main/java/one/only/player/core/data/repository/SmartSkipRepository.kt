package one.only.player.core.data.repository

import kotlinx.coroutines.flow.Flow
import one.only.player.core.model.SmartSkipFolderRule
import one.only.player.core.model.StoragePath

interface SmartSkipRepository {
    fun observeFolderRule(folderPath: StoragePath): Flow<SmartSkipFolderRule?>

    suspend fun getFolderRule(folderPath: StoragePath): SmartSkipFolderRule?

    suspend fun saveFolderRule(rule: SmartSkipFolderRule)

    suspend fun deleteFolderRule(folderPath: StoragePath)
}
