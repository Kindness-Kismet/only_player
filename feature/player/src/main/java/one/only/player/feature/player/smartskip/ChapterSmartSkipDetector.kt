package one.only.player.feature.player.smartskip

import kotlin.math.min
import one.only.player.core.model.SmartSkipSegment
import one.only.player.core.model.SmartSkipSegmentSource
import one.only.player.feature.player.model.VideoChapter

data class SmartSkipChapterMatch(
    val intro: SmartSkipSegment? = null,
    val outro: SmartSkipSegment? = null,
)

// 基于内嵌章节标题与头尾 5 分钟窗口约束识别片头和片尾区间。
object ChapterSmartSkipDetector {
    const val DETECTION_WINDOW_MS = 300_000L
    const val MIN_VIDEO_DURATION_MS = 90_000L
    private const val WINDOW_DURATION_FRACTION = 0.40
    private const val MIN_SEGMENT_LONG_MS = 15_000L
    private const val MIN_SEGMENT_SHORT_MS = 10_000L
    private const val SHORT_VIDEO_THRESHOLD_MS = 300_000L
    private const val MAX_SEGMENT_MS = 240_000L

    private val INTRO_REGEX = Regex(
        pattern = """(^|[\s_\-\[\(（【])(op\d*|opening(\s*(theme|credits|sequence))?|intro|title\s*sequence|theme\s*song|片头曲?|主题曲|开场|オープニング)($|[\s_\-\]\)）】])""",
        option = RegexOption.IGNORE_CASE,
    )

    private val OUTRO_REGEX = Regex(
        pattern = """(^|[\s_\-\[\(（【])(ed\d*|ending(\s*(theme|credits))?|outro|(end\s*|closing\s*)?credits|closing|片尾曲?|演职员表|制作人员|结尾|エンディング)($|[\s_\-\]\)）】])""",
        option = RegexOption.IGNORE_CASE,
    )

    fun windowDurationMs(durationMs: Long): Long {
        if (durationMs < MIN_VIDEO_DURATION_MS) return 0L
        return min(DETECTION_WINDOW_MS, (durationMs * WINDOW_DURATION_FRACTION).toLong())
    }

    fun detectFromChapters(
        chapters: List<VideoChapter>,
        durationMs: Long,
    ): SmartSkipChapterMatch {
        if (chapters.isEmpty() || durationMs < MIN_VIDEO_DURATION_MS) return SmartSkipChapterMatch()
        val windowMs = windowDurationMs(durationMs)
        val minSegmentMs = if (durationMs < SHORT_VIDEO_THRESHOLD_MS) MIN_SEGMENT_SHORT_MS else MIN_SEGMENT_LONG_MS
        val tailWindowStartMs = (durationMs - windowMs).coerceAtLeast(0L)

        val intro = chapters.firstOrNull { chapter ->
            val title = chapter.title ?: return@firstOrNull false
            val segDuration = chapter.endTimeMs - chapter.startTimeMs
            INTRO_REGEX.containsMatchIn(title) &&
                chapter.startTimeMs < windowMs &&
                chapter.endTimeMs <= windowMs + 30_000L &&
                segDuration in minSegmentMs..MAX_SEGMENT_MS
        }?.let { chapter ->
            SmartSkipSegment(
                startMs = chapter.startTimeMs.coerceIn(0L, durationMs),
                endMs = chapter.endTimeMs.coerceIn(chapter.startTimeMs, durationMs),
                source = SmartSkipSegmentSource.CHAPTER,
            )
        }

        val outro = chapters.lastOrNull { chapter ->
            val title = chapter.title ?: return@lastOrNull false
            val segDuration = chapter.endTimeMs - chapter.startTimeMs
            OUTRO_REGEX.containsMatchIn(title) &&
                chapter.startTimeMs >= tailWindowStartMs - 30_000L &&
                chapter.endTimeMs > tailWindowStartMs &&
                (intro == null || chapter.startTimeMs >= intro.endMs) &&
                segDuration in minSegmentMs..MAX_SEGMENT_MS
        }?.let { chapter ->
            SmartSkipSegment(
                startMs = chapter.startTimeMs.coerceIn(0L, durationMs),
                endMs = chapter.endTimeMs.coerceIn(chapter.startTimeMs, durationMs),
                source = SmartSkipSegmentSource.CHAPTER,
            )
        }

        return SmartSkipChapterMatch(intro = intro, outro = outro)
    }
}
