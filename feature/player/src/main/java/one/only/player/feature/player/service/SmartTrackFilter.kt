package one.only.player.feature.player.service

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import one.only.player.feature.player.extensions.externalSubtitleIds
import one.only.player.feature.player.extensions.switchTrack

/**
 * 源自 mpv track-filter.lua 的音轨与字幕智能评分选轨器。
 */
internal object SmartTrackFilter {

    private val DEFAULT_AUDIO_LANG_PRIORITY = listOf("en", "hi", "ja")
    private val DEFAULT_SUBTITLE_LANG_PRIORITY = listOf("en")
    private val SUBTITLE_WHITELIST = listOf("dialogue", "full", "sdh", "eng", "en")
    private val SUBTITLE_BLACKLIST = listOf("signs", "songs", "s&s", "forced", "sign")
    private val AUDIO_PENALTY_KEYWORDS = listOf("commentary", "description")

    private const val UNMATCHED_RANK = 999
    private const val BLACKLIST_SCORE_THRESHOLD = 10_000

    private val LANGUAGE_ALIASES = mapOf(
        "eng" to "en", "english" to "en",
        "hin" to "hi", "hindi" to "hi",
        "jpn" to "ja", "jp" to "ja", "japanese" to "ja",
        "zho" to "zh", "chi" to "zh", "chinese" to "zh",
        "kor" to "ko", "fra" to "fr", "fre" to "fr",
        "deu" to "de", "ger" to "de",
        "spa" to "es", "por" to "pt", "rus" to "ru",
        "ara" to "ar", "tha" to "th", "vie" to "vi",
        "ita" to "it", "pol" to "pl", "nld" to "nl", "dut" to "nl",
        "tur" to "tr", "ind" to "id", "msa" to "ms", "may" to "ms",
    )

    fun selectBestAudioTrack(
        player: Player,
        tracks: Tracks,
        preferredAudioLanguage: String,
    ) {
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
        if (audioGroups.isEmpty()) return

        val bestIndex = findBestAudioTrackIndex(audioGroups, preferredAudioLanguage) ?: return
        player.switchTrack(C.TRACK_TYPE_AUDIO, bestIndex)
    }

    fun findBestAudioTrackIndex(
        audioTracks: List<Tracks.Group>,
        preferredAudioLanguage: String,
    ): Int? {
        val priorityList = buildPriorityList(preferredAudioLanguage, DEFAULT_AUDIO_LANG_PRIORITY)
        var bestIndex: Int? = null
        var bestScore = Int.MAX_VALUE

        audioTracks.forEachIndexed { index, group ->
            val format = group.getTrackFormat(0)
            val rank = languageRank(format, priorityList, preferredAudioLanguage)
            if (rank < UNMATCHED_RANK) {
                var score = rank * 100
                if (containsAny(format.label, AUDIO_PENALTY_KEYWORDS)) {
                    score += 500
                }
                if ((format.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0) {
                    score -= 5
                }
                if (score < bestScore) {
                    bestScore = score
                    bestIndex = index
                }
            }
        }
        return bestIndex
    }

    fun findBestSubtitleTrackIndex(
        textTracks: List<Tracks.Group>,
        externalSubtitleIds: Set<String>,
        preferredSubtitleLanguage: String,
    ): Int {
        if (textTracks.isEmpty()) return -1

        val priorityList = buildPriorityList(preferredSubtitleLanguage, DEFAULT_SUBTITLE_LANG_PRIORITY)
        val normalizedPref = normalizeLanguageTag(preferredSubtitleLanguage).takeIf { it.isNotBlank() }
        val whitelist = if (normalizedPref != null) {
            SUBTITLE_WHITELIST + normalizedPref
        } else {
            SUBTITLE_WHITELIST
        }

        var bestIndex = -1
        var bestScore = Int.MAX_VALUE

        textTracks.forEachIndexed { index, group ->
            val format = group.getTrackFormat(0)
            val rank = languageRank(format, priorityList, preferredSubtitleLanguage)
            val isWhitelisted = containsAny(format.label, whitelist)
            if (rank < UNMATCHED_RANK || isWhitelisted) {
                val isForced = (format.selectionFlags and C.SELECTION_FLAG_FORCED) != 0
                val isBlacklisted = isForced || containsAny(format.label, SUBTITLE_BLACKLIST)
                var score = if (rank < UNMATCHED_RANK) rank * 100 else 500
                if (isBlacklisted) {
                    score += BLACKLIST_SCORE_THRESHOLD
                } else {
                    if (isWhitelisted) score -= 30
                    val trackId = format.id?.substringAfter(':')
                    val isExternal = format.id != null && (format.id in externalSubtitleIds || trackId in externalSubtitleIds)
                    if (isExternal) score -= 15
                }
                if (score < bestScore) {
                    bestScore = score
                    bestIndex = index
                }
            }
        }

        return if (bestIndex >= 0 && bestScore < BLACKLIST_SCORE_THRESHOLD) bestIndex else -1
    }

    private fun buildPriorityList(
        preferredLanguage: String,
        defaults: List<String>,
    ): List<String> {
        val normalized = normalizeLanguageTag(preferredLanguage)
        if (normalized.isBlank()) return defaults
        return (listOf(normalized) + defaults).distinct()
    }

    private fun languageRank(
        format: Format,
        priorityList: List<String>,
        rawPreferredLanguage: String,
    ): Int {
        val trackLang = format.language?.let(::normalizeLanguageTag) ?: return UNMATCHED_RANK
        val normalizedPref = normalizeLanguageTag(rawPreferredLanguage)

        priorityList.forEachIndexed { index, target ->
            if (target.startsWith("zh-") && (trackLang == "zh" || trackLang.startsWith("zh-"))) {
                if (matchesChineseVariantByLabel(format.label, target)) return index + 1
            } else if (trackLang == target || trackLang.startsWith("$target-") || target.startsWith("$trackLang-")) {
                if (normalizedPref.startsWith("zh-") && target == normalizedPref && !matchesChineseVariantByLabel(format.label, normalizedPref)) {
                    return@forEachIndexed
                }
                return index + 1
            }
        }
        return UNMATCHED_RANK
    }

    private fun matchesChineseVariantByLabel(
        label: String?,
        preferred: String,
    ): Boolean {
        if (label == null) return preferred == "zh"
        val isSimplified = preferred.contains("hans") || preferred.contains("cn")
        val isTraditional = preferred.contains("hant") || preferred.contains("tw") || preferred.contains("hk")
        return when {
            isSimplified -> containsAny(label, listOf("简", "chs", "simplified"))
            isTraditional -> containsAny(label, listOf("繁", "cht", "traditional"))
            else -> true
        }
    }

    private fun normalizeLanguageTag(tag: String): String {
        val lower = tag.trim().lowercase().replace('_', '-')
        if (lower.isEmpty()) return ""
        LANGUAGE_ALIASES[lower]?.let { return it }
        val base = lower.substringBefore('-')
        val mappedBase = LANGUAGE_ALIASES[base]
        return if (mappedBase != null) {
            mappedBase + lower.removePrefix(base)
        } else {
            lower
        }
    }

    private fun containsAny(
        text: String?,
        keywords: List<String>,
    ): Boolean {
        if (text.isNullOrBlank()) return false
        return keywords.any { text.contains(it, ignoreCase = true) }
    }
}

internal fun Player.externalSubtitleIdSet(): Set<String> = externalSubtitleIds().toSet()
