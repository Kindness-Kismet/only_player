package one.only.player.core.model

import kotlinx.serialization.Serializable

// 智能跳过区间的生效来源，优先级：本片临时修改 > 目录规则 > 内嵌章节 > 全局默认。
enum class SmartSkipSegmentSource {
    SESSION_CUSTOM,
    FOLDER_RULE,
    CHAPTER,
    GLOBAL_DEFAULT,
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
