package one.only.player.core.model

import kotlinx.serialization.Serializable

// 智能跳过区间的生效来源，优先级从高到低依次为文件夹规则、内嵌章节、音频指纹匹配。
enum class SmartSkipSegmentSource {
    FOLDER_RULE,
    CHAPTER,
    AUDIO_MATCH,
}

data class SmartSkipSegment(
    val startMs: Long,
    val endMs: Long,
    val source: SmartSkipSegmentSource,
) {
    val durationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)
}

@Serializable
data class SmartSkipFolderRule(
    val folderPath: StoragePath,
    val introDurationMs: Long = 0L,
    val outroDurationMs: Long = 0L,
    val updatedAt: Long = 0L,
)

data class SmartSkipMediaDetection(
    val mediaUri: String,
    val fileLastModified: Long,
    val fileSize: Long,
    val introStartMs: Long?,
    val introEndMs: Long?,
    val outroStartMs: Long?,
    val outroEndMs: Long?,
    val updatedAt: Long,
)
