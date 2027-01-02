package one.only.player.core.data.repository

import kotlinx.coroutines.flow.Flow
import one.only.player.core.model.SmartSkipFolderRule
import one.only.player.core.model.SmartSkipMediaDetection
import one.only.player.core.model.StoragePath

interface SmartSkipRepository {
    fun observeFolderRule(folderPath: StoragePath): Flow<SmartSkipFolderRule?>

    suspend fun getFolderRule(folderPath: StoragePath): SmartSkipFolderRule?

    suspend fun saveFolderRule(rule: SmartSkipFolderRule)

    suspend fun deleteFolderRule(folderPath: StoragePath)

    fun observeDetection(mediaUri: String): Flow<SmartSkipMediaDetection?>

    suspend fun getDetection(mediaUri: String): SmartSkipMediaDetection?

    suspend fun saveDetection(detection: SmartSkipMediaDetection)

    suspend fun saveDetections(detections: List<SmartSkipMediaDetection>)

    suspend fun deleteDetections(mediaUris: List<String>)
}
