package one.only.player.core.data.repository

import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.database.dao.SmartSkipDao
import one.only.player.core.database.entities.SmartSkipFolderRuleEntity
import one.only.player.core.model.SmartSkipFolderRule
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
