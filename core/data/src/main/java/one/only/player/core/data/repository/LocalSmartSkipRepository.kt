package one.only.player.core.data.repository

import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.database.dao.SmartSkipDao
import one.only.player.core.database.entities.SmartSkipDetectionEntity
import one.only.player.core.database.entities.SmartSkipFolderRuleEntity
import one.only.player.core.model.SmartSkipFolderRule
import one.only.player.core.model.SmartSkipMediaDetection
import one.only.player.core.model.StoragePath

class LocalSmartSkipRepository @Inject constructor(
    private val dao: SmartSkipDao,
) : SmartSkipRepository {

    private companion object {
        const val TAG = "LocalSmartSkipRepository"
    }

    override fun observeFolderRule(folderPath: StoragePath): Flow<SmartSkipFolderRule?> = dao
        .observeFolderRule(folderPath.value)
        .map { entity -> entity?.toModel() }
        .catch { error ->
            if (error is CancellationException) throw error
            Logger.error(TAG, "Failed to observe folder rule for ${folderPath.value}", error)
            emit(null)
        }

    override suspend fun getFolderRule(folderPath: StoragePath): SmartSkipFolderRule? = try {
        dao.getFolderRule(folderPath.value)?.toModel()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Logger.error(TAG, "Failed to read folder rule for ${folderPath.value}", error)
        null
    }

    override suspend fun saveFolderRule(rule: SmartSkipFolderRule) {
        try {
            dao.upsertFolderRule(rule.toEntity())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to save folder rule for ${rule.folderPath.value}", error)
        }
    }

    override suspend fun deleteFolderRule(folderPath: StoragePath) {
        try {
            dao.deleteFolderRule(folderPath.value)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to delete folder rule for ${folderPath.value}", error)
        }
    }

    override fun observeDetection(mediaUri: String): Flow<SmartSkipMediaDetection?> = dao
        .observeDetection(mediaUri)
        .map { entity -> entity?.toModel() }
        .catch { error ->
            if (error is CancellationException) throw error
            Logger.error(TAG, "Failed to observe smart skip detection for $mediaUri", error)
            emit(null)
        }

    override suspend fun getDetection(mediaUri: String): SmartSkipMediaDetection? = try {
        dao.getDetection(mediaUri)?.toModel()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Logger.error(TAG, "Failed to read smart skip detection for $mediaUri", error)
        null
    }

    override suspend fun saveDetection(detection: SmartSkipMediaDetection) {
        try {
            dao.upsertDetection(detection.toEntity())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to save smart skip detection for ${detection.mediaUri}", error)
        }
    }

    override suspend fun saveDetections(detections: List<SmartSkipMediaDetection>) {
        if (detections.isEmpty()) return
        try {
            dao.upsertDetections(detections.map(SmartSkipMediaDetection::toEntity))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to batch save ${detections.size} smart skip detections", error)
        }
    }

    override suspend fun deleteDetections(mediaUris: List<String>) {
        if (mediaUris.isEmpty()) return
        try {
            dao.deleteDetectionsByUris(mediaUris)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Failed to delete smart skip detections for ${mediaUris.size} items", error)
        }
    }
}

private fun SmartSkipFolderRuleEntity.toModel(): SmartSkipFolderRule = SmartSkipFolderRule(
    folderPath = StoragePath.of(folderPath.canonicalPathOrSelf()),
    introDurationMs = introDurationMs.coerceAtLeast(0L),
    outroDurationMs = outroDurationMs.coerceAtLeast(0L),
    updatedAt = updatedAt,
)

private fun SmartSkipFolderRule.toEntity(): SmartSkipFolderRuleEntity = SmartSkipFolderRuleEntity(
    folderPath = folderPath.value.canonicalPathOrSelf(),
    introDurationMs = introDurationMs.coerceAtLeast(0L),
    outroDurationMs = outroDurationMs.coerceAtLeast(0L),
    updatedAt = updatedAt,
)

private fun SmartSkipDetectionEntity.toModel(): SmartSkipMediaDetection = SmartSkipMediaDetection(
    mediaUri = mediaUri,
    fileLastModified = fileLastModified,
    fileSize = fileSize,
    introStartMs = introStartMs,
    introEndMs = introEndMs,
    outroStartMs = outroStartMs,
    outroEndMs = outroEndMs,
    updatedAt = updatedAt,
)

private fun SmartSkipMediaDetection.toEntity(): SmartSkipDetectionEntity = SmartSkipDetectionEntity(
    mediaUri = mediaUri,
    fileLastModified = fileLastModified,
    fileSize = fileSize,
    introStartMs = introStartMs,
    introEndMs = introEndMs,
    outroStartMs = outroStartMs,
    outroEndMs = outroEndMs,
    updatedAt = updatedAt,
)
