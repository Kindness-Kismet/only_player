package one.only.player.core.data.repository

import android.net.Uri
import one.only.player.core.model.SubtitleDirectoryStatus

interface SubtitleDirectoryRepository {
    suspend fun selectDirectory(uri: Uri)
    suspend fun status(): SubtitleDirectoryStatus
    suspend fun findMatchingSubtitles(videoName: String): List<Uri>
    suspend fun save(source: Uri, filename: String, conflict: SubtitleFileConflict = SubtitleFileConflict.ASK): SubtitleDirectorySaveResult
}

enum class SubtitleFileConflict { ASK, REPLACE, KEEP_BOTH }

sealed interface SubtitleDirectorySaveResult {
    data object Saved : SubtitleDirectorySaveResult
    data object AlreadyExists : SubtitleDirectorySaveResult
}
