package one.only.player.feature.player.smartskip

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class MatchedAudioInterval(
    val firstStartMs: Long,
    val firstEndMs: Long,
    val secondStartMs: Long,
    val secondEndMs: Long,
    val avgBitMatchRate: Float,
    val cosineSimilarity: Float,
)

// 对两集同窗口指纹执行全偏移对角线扫描，并用 16 维对数频带余弦相似度二次校验。
object AudioFingerprintMatcher {
    private const val HASH_BITS = 15
    private const val SILENCE_RMS_THRESHOLD = 0.008f
    private const val FRAME_MATCH_BITS_MIN = 11
    private const val MAX_GAP_FRAMES = 10
    private const val MIN_MATCH_DURATION_MS = 15_000L
    private const val MAX_MATCH_DURATION_MS = 240_000L
    private const val MIN_ACTIVE_FRAME_RATIO = 0.70f
    private const val MIN_AVG_BIT_MATCH_RATE = 0.72f
    private const val MIN_BAND_COSINE_SIMILARITY = 0.65f
    private const val HASH_MASK = (1 shl HASH_BITS) - 1

    fun match(
        first: AudioWindowFingerprint,
        second: AudioWindowFingerprint,
    ): MatchedAudioInterval? {
        val n1 = first.frameCount
        val n2 = second.frameCount
        val stepMs = first.frameStepMs
        val minFrames = (MIN_MATCH_DURATION_MS / stepMs).toInt()
        if (n1 < minFrames || n2 < minFrames) return null

        val maxLag = n2 - minFrames
        val minLag = -(n1 - minFrames)
        var bestScore = 0f
        var best: MatchedAudioInterval? = null

        for (lag in minLag..maxLag) {
            val iStart = max(0, -lag)
            val iEnd = min(n1, n2 - lag)
            if (iEnd - iStart < minFrames) continue

            var runStart = -1
            var lastGood = -1
            var gapCount = 0

            for (i in iStart..iEnd) {
                val isGood = if (i < iEnd) {
                    val j = i + lag
                    val active = first.rmsLevels[i] >= SILENCE_RMS_THRESHOLD && second.rmsLevels[j] >= SILENCE_RMS_THRESHOLD
                    if (!active) {
                        false
                    } else {
                        val diff = (first.hashes[i] xor second.hashes[j]) and HASH_MASK
                        val sameBits = HASH_BITS - Integer.bitCount(diff)
                        sameBits >= FRAME_MATCH_BITS_MIN
                    }
                } else {
                    false
                }

                if (isGood) {
                    if (runStart < 0) runStart = i
                    lastGood = i
                    gapCount = 0
                } else if (runStart >= 0) {
                    gapCount += 1
                    if (gapCount > MAX_GAP_FRAMES || i == iEnd) {
                        val candidate = evaluateCandidate(first, second, runStart, lastGood + 1, lag)
                        if (candidate != null) {
                            val durMs = candidate.firstEndMs - candidate.firstStartMs
                            val score = durMs * candidate.avgBitMatchRate * candidate.cosineSimilarity
                            if (score > bestScore) {
                                bestScore = score
                                best = candidate
                            }
                        }
                        runStart = -1
                        lastGood = -1
                        gapCount = 0
                    }
                }
            }
        }
        return best
    }

    private fun evaluateCandidate(
        first: AudioWindowFingerprint,
        second: AudioWindowFingerprint,
        iStart: Int,
        iEnd: Int,
        lag: Int,
    ): MatchedAudioInterval? {
        val totalFrames = iEnd - iStart
        val durationMs = totalFrames.toLong() * first.frameStepMs
        if (durationMs < MIN_MATCH_DURATION_MS || durationMs > MAX_MATCH_DURATION_MS) return null

        var activeFrames = 0
        var totalSameBits = 0
        var cosineSum = 0.0
        val bandCount = AudioWindowFingerprint.BAND_COUNT

        for (i in iStart until iEnd) {
            val j = i + lag
            if (first.rmsLevels[i] < SILENCE_RMS_THRESHOLD || second.rmsLevels[j] < SILENCE_RMS_THRESHOLD) {
                continue
            }
            activeFrames += 1
            val diff = (first.hashes[i] xor second.hashes[j]) and HASH_MASK
            totalSameBits += HASH_BITS - Integer.bitCount(diff)
            cosineSum += meanCenteredCosine(
                first.bandEnergies,
                i * bandCount,
                second.bandEnergies,
                j * bandCount,
                bandCount,
            )
        }

        if (activeFrames == 0) return null
        val activeRatio = activeFrames.toFloat() / totalFrames.toFloat()
        if (activeRatio < MIN_ACTIVE_FRAME_RATIO) return null
        val avgBitMatchRate = totalSameBits.toFloat() / (activeFrames * HASH_BITS).toFloat()
        if (avgBitMatchRate < MIN_AVG_BIT_MATCH_RATE) return null
        val avgCosine = (cosineSum / activeFrames).toFloat()
        if (avgCosine < MIN_BAND_COSINE_SIMILARITY) return null

        val firstStartMs = first.startOffsetMs + iStart.toLong() * first.frameStepMs
        val firstEndMs = first.startOffsetMs + iEnd.toLong() * first.frameStepMs
        val secondStartMs = second.startOffsetMs + (iStart + lag).toLong() * second.frameStepMs
        val secondEndMs = second.startOffsetMs + (iEnd + lag).toLong() * second.frameStepMs
        return MatchedAudioInterval(
            firstStartMs = firstStartMs,
            firstEndMs = firstEndMs,
            secondStartMs = secondStartMs,
            secondEndMs = secondEndMs,
            avgBitMatchRate = avgBitMatchRate,
            cosineSimilarity = avgCosine,
        )
    }

    private fun meanCenteredCosine(
        a: FloatArray,
        aOffset: Int,
        b: FloatArray,
        bOffset: Int,
        length: Int,
    ): Double {
        var meanA = 0.0
        var meanB = 0.0
        for (k in 0 until length) {
            meanA += a[aOffset + k]
            meanB += b[bOffset + k]
        }
        meanA /= length
        meanB /= length
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (k in 0 until length) {
            val da = a[aOffset + k] - meanA
            val db = b[bOffset + k] - meanB
            dot += da * db
            normA += da * da
            normB += db * db
        }
        val denom = sqrt(normA * normB)
        return if (denom < 1e-8) 0.0 else dot / denom
    }
}
