package one.only.player.feature.player.smartskip

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import one.only.player.core.common.Logger

// 单个识别窗口（片头或片尾）的轻量音频指纹序列，仅在内存中用于跨集比对。
data class AudioWindowFingerprint(
    val startOffsetMs: Long,
    val frameStepMs: Int,
    val hashes: IntArray,
    val rmsLevels: FloatArray,
    val bandEnergies: FloatArray,
) {
    val frameCount: Int
        get() = hashes.size

    companion object {
        const val BAND_COUNT = 16
        const val FRAME_STEP_MS = 250
    }
}

data class MediaWindowFingerprints(
    val durationMs: Long,
    val introWindow: AudioWindowFingerprint?,
    val outroWindow: AudioWindowFingerprint?,
)

// 优先使用 Nextlib FFmpeg 音频解码器，不可用或无结果时回退至系统 MediaExtractor/MediaCodec。
class AudioFeatureExtractor(
    private val context: Context,
) {
    internal companion object {
        const val TAG = "AudioFeatureExtractor"
        const val TARGET_SAMPLE_RATE = 8_000
        const val DEFAULT_SAMPLE_RATE = 44_100
        const val DEFAULT_CHANNEL_COUNT = 2
        const val FFT_SIZE = 2_048
        const val HOP_SAMPLES = TARGET_SAMPLE_RATE * AudioWindowFingerprint.FRAME_STEP_MS / 1_000
        const val MIN_BAND_HZ = 200.0
        const val MAX_BAND_HZ = 3_600.0
        const val IDLE_DEQUEUE_TIMEOUT_US = 2_000L
        const val MAX_OUTPUT_ERRORS = 4
        const val MAX_EOS_IDLE_POLLS = 160
        const val MAX_STALL_IDLE_POLLS = 400
        const val MAX_WINDOW_WALL_MS = 15_000L
        const val YIELD_EVERY_FRAMES = 32
        const val LOG_EPSILON = 1e-6f
    }

    private val nextlibExtractor by lazy { NextlibAudioWindowExtractor(context, this) }

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 - 0.5 * cos(2.0 * PI * i / (FFT_SIZE - 1))).toFloat()
    }

    private val bandEdges = buildBandEdges()
    private val fftCos = FloatArray(FFT_SIZE / 2)
    private val fftSin = FloatArray(FFT_SIZE / 2)

    init {
        for (i in 0 until FFT_SIZE / 2) {
            val angle = -2.0 * PI * i / FFT_SIZE
            fftCos[i] = cos(angle).toFloat()
            fftSin[i] = sin(angle).toFloat()
        }
    }

    suspend fun extract(
        uri: Uri,
        hintDurationMs: Long,
    ): MediaWindowFingerprints? {
        if (hintDurationMs > 0L && ChapterSmartSkipDetector.windowDurationMs(hintDurationMs) <= 0L) {
            return null
        }
        val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrDefault(Process.THREAD_PRIORITY_DEFAULT)
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
        try {
            val nextlibResult = nextlibExtractor.extract(uri, hintDurationMs)
            if (nextlibResult != null && (nextlibResult.introWindow != null || nextlibResult.outroWindow != null)) {
                return nextlibResult
            }
            coroutineContext.ensureActive()
            Logger.info(TAG, "Falling back to platform audio extractor for $uri")
            return extractWithPlatform(uri, hintDurationMs) ?: nextlibResult
        } finally {
            runCatching { Process.setThreadPriority(prevPriority) }
        }
    }

    internal fun createWindowConsumer(
        startMs: Long,
        initialSampleRate: Int,
        initialChannelCount: Int,
        initialPcmEncoding: Int,
    ): AudioWindowPcmConsumer = AudioWindowPcmConsumer(
        extractor = this,
        startMs = startMs,
        initialSampleRate = initialSampleRate,
        initialChannelCount = initialChannelCount,
        initialPcmEncoding = initialPcmEncoding,
    )

    private suspend fun extractWithPlatform(
        uri: Uri,
        hintDurationMs: Long,
    ): MediaWindowFingerprints? {
        val extractor = MediaExtractor()
        try {
            setDataSource(extractor, uri)
            val trackIndex = findAudioTrackIndex(extractor) ?: return null
            val format = extractor.getTrackFormat(trackIndex)
            val formatDurationMs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION) / 1_000L
            } else {
                0L
            }
            val durationMs = if (hintDurationMs > 0L) hintDurationMs else formatDurationMs
            val windowMs = ChapterSmartSkipDetector.windowDurationMs(durationMs)
            if (windowMs <= 0L) return null

            extractor.selectTrack(trackIndex)
            val intro = decodeWindow(
                extractor = extractor,
                format = format,
                windowName = "intro",
                startMs = 0L,
                endMs = windowMs,
                seekToStart = false,
            )
            coroutineContext.ensureActive()
            val tailStartMs = (durationMs - windowMs).coerceAtLeast(0L)
            val outro = if (tailStartMs > 0L) {
                decodeWindow(
                    extractor = extractor,
                    format = format,
                    windowName = "outro",
                    startMs = tailStartMs,
                    endMs = durationMs,
                    seekToStart = true,
                )
            } else {
                null
            }
            return MediaWindowFingerprints(
                durationMs = durationMs,
                introWindow = intro,
                outroWindow = outro,
            )
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.info(TAG, "Platform audio extractor unavailable for $uri: ${error.javaClass.simpleName}: ${error.message}")
            return null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun setDataSource(extractor: MediaExtractor, uri: Uri) {
        if (uri.scheme == "file" && uri.path != null) {
            extractor.setDataSource(uri.path!!)
        } else {
            extractor.setDataSource(context, uri, null)
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int? {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return index
        }
        return null
    }

    private suspend fun decodeWindow(
        extractor: MediaExtractor,
        format: MediaFormat,
        windowName: String,
        startMs: Long,
        endMs: Long,
        seekToStart: Boolean,
    ): AudioWindowFingerprint? {
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
        val codec = MediaCodec.createDecoderByType(mime)
        var configured = false
        val startedWallMs = SystemClock.elapsedRealtime()
        var exitReason = "unknown"
        var inPackets = 0
        var outBuffers = 0
        try {
            if (seekToStart) {
                extractor.seekTo(startMs * 1_000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            codec.configure(format, null, null, 0)
            configured = true
            codec.start()

            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
            } else {
                DEFAULT_SAMPLE_RATE
            }
            var channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                DEFAULT_CHANNEL_COUNT
            }
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            val consumer = createWindowConsumer(
                startMs = startMs,
                initialSampleRate = sampleRate,
                initialChannelCount = channelCount,
                initialPcmEncoding = pcmEncoding,
            )
            val bufferInfo = MediaCodec.BufferInfo()
            var reachedExtractorEof = false
            var isInputDone = false
            var isOutputDone = false
            var outputErrorCount = 0
            var idlePolls = 0
            val startUs = startMs * 1_000L
            val endUs = endMs * 1_000L

            while (!isOutputDone) {
                coroutineContext.ensureActive()
                if (SystemClock.elapsedRealtime() - startedWallMs >= MAX_WINDOW_WALL_MS) {
                    exitReason = "timeout"
                    break
                }
                var madeProgress = false

                // 单轮最多送入 1 个输入包，避免占满 C2 缓冲池并与播放解码争抢资源。
                if (!isInputDone) {
                    val inputIndex = codec.dequeueInputBuffer(0L)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            madeProgress = true
                            val sampleSize = if (reachedExtractorEof) -1 else extractor.readSampleData(inputBuffer, 0)
                            val sampleTimeUs = if (reachedExtractorEof) -1L else extractor.sampleTime
                            if (sampleSize < 0 || sampleTimeUs > endUs + 500_000L) {
                                codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                isInputDone = true
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, sampleSize, sampleTimeUs.coerceAtLeast(0L), 0)
                                inPackets += 1
                                if (!extractor.advance()) reachedExtractorEof = true
                            }
                        } else {
                            codec.queueInputBuffer(inputIndex, 0, 0, 0L, 0)
                        }
                    }
                }

                val drainTimeoutUs = if (madeProgress) 0L else IDLE_DEQUEUE_TIMEOUT_US
                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, drainTimeoutUs)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        madeProgress = true
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                        consumer.updateFormat(sampleRate, channelCount, pcmEncoding)
                        idlePolls = 0
                    }

                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!madeProgress) {
                            idlePolls += 1
                            if (isInputDone && idlePolls >= MAX_EOS_IDLE_POLLS) {
                                exitReason = "eos_idle"
                                isOutputDone = true
                            } else if (idlePolls >= MAX_STALL_IDLE_POLLS) {
                                exitReason = "idle_stall"
                                isOutputDone = true
                            }
                        }
                    }

                    outputIndex >= 0 -> {
                        madeProgress = true
                        idlePolls = 0
                        outBuffers += 1
                        val outBuffer = codec.getOutputBuffer(outputIndex)
                        val ptsUs = bufferInfo.presentationTimeUs
                        if (outBuffer != null && bufferInfo.size > 0 && ptsUs >= startUs - 20_000L && ptsUs <= endUs) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            consumer.feed(outBuffer, ptsUs, startMs)
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            exitReason = "eos"
                            isOutputDone = true
                        } else if (ptsUs > endUs) {
                            exitReason = "pts_end"
                            isOutputDone = true
                        }
                        if (outBuffers % YIELD_EVERY_FRAMES == 0) yield()
                    }

                    else -> {
                        outputErrorCount += 1
                        if (outputErrorCount >= MAX_OUTPUT_ERRORS) {
                            exitReason = "output_error"
                            isOutputDone = true
                        }
                    }
                }
            }
            val result = consumer.build()
            Logger.info(
                TAG,
                "window=$windowName decoder=mediacodec mime=$mime sr=$sampleRate ch=$channelCount exit=$exitReason " +
                    "inPackets=$inPackets outBuffers=$outBuffers fpFrames=${result?.frameCount ?: 0} " +
                    "elapsedMs=${SystemClock.elapsedRealtime() - startedWallMs}",
            )
            return result
        } finally {
            if (configured) runCatching { codec.stop() }
            runCatching { codec.release() }
        }
    }

    internal class AudioWindowPcmConsumer(
        private val extractor: AudioFeatureExtractor,
        startMs: Long,
        initialSampleRate: Int,
        initialChannelCount: Int,
        initialPcmEncoding: Int,
    ) {
        var sampleRate = initialSampleRate.coerceAtLeast(1)
            private set
        var channelCount = initialChannelCount.coerceAtLeast(1)
            private set
        private var pcmEncoding = initialPcmEncoding
        private val downsampler = extractor.BoxDownsampler(sampleRate, TARGET_SAMPLE_RATE)
        private val framer = extractor.SpectralFramer(startMs)
        private var actualStartCaptured = false

        fun updateFormat(
            newSampleRate: Int,
            newChannelCount: Int,
            newPcmEncoding: Int,
        ) {
            if (newSampleRate > 0) {
                sampleRate = newSampleRate
                downsampler.updateSourceRate(newSampleRate)
            }
            if (newChannelCount > 0) channelCount = newChannelCount
            if (newPcmEncoding > 0) pcmEncoding = newPcmEncoding
        }

        fun feed(
            buffer: java.nio.ByteBuffer,
            ptsUs: Long,
            fallbackStartMs: Long,
        ) {
            if (!actualStartCaptured) {
                actualStartCaptured = true
                framer.resetStartMs((ptsUs / 1_000L).coerceAtLeast(fallbackStartMs))
            }
            extractor.feedPcm(buffer, channelCount, pcmEncoding, downsampler, framer)
        }

        fun build(): AudioWindowFingerprint? = framer.build()
    }

    private fun feedPcm(
        buffer: java.nio.ByteBuffer,
        channelCount: Int,
        pcmEncoding: Int,
        downsampler: BoxDownsampler,
        framer: SpectralFramer,
    ) {
        val ordered = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatBuf = ordered.asFloatBuffer()
                val totalFloats = floatBuf.remaining()
                val frameCount = totalFloats / channelCount
                for (f in 0 until frameCount) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        sum += floatBuf.get()
                    }
                    val sample = downsampler.push(sum / channelCount)
                    if (sample != null) framer.pushSample(sample)
                }
            }

            else -> {
                val shortBuf = ordered.asShortBuffer()
                val totalShorts = shortBuf.remaining()
                val frameCount = totalShorts / channelCount
                for (f in 0 until frameCount) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        sum += shortBuf.get() / 32768f
                    }
                    val sample = downsampler.push(sum / channelCount)
                    if (sample != null) framer.pushSample(sample)
                }
            }
        }
    }

    private fun buildBandEdges(): IntArray {
        val edges = IntArray(AudioWindowFingerprint.BAND_COUNT + 1)
        val ratio = MAX_BAND_HZ / MIN_BAND_HZ
        val binHz = TARGET_SAMPLE_RATE.toDouble() / FFT_SIZE
        for (i in edges.indices) {
            val freq = MIN_BAND_HZ * ratio.pow(i.toDouble() / AudioWindowFingerprint.BAND_COUNT)
            edges[i] = (freq / binHz).toInt().coerceIn(1, FFT_SIZE / 2 - 1)
        }
        return edges
    }

    private inner class BoxDownsampler(
        sourceRate: Int,
        private val targetRate: Int,
    ) {
        private var ratio = sourceRate.toDouble() / targetRate.toDouble()
        private var accum = 0.0
        private var sum = 0.0
        private var count = 0

        fun updateSourceRate(newRate: Int) {
            if (newRate > 0) ratio = newRate.toDouble() / targetRate.toDouble()
        }

        fun push(sample: Float): Float? {
            if (ratio <= 1.001) return sample
            sum += sample
            count += 1
            accum += 1.0
            if (accum >= ratio) {
                accum -= ratio
                val out = (sum / count).toFloat()
                sum = 0.0
                count = 0
                return out
            }
            return null
        }
    }

    private inner class SpectralFramer(
        private var startOffsetMs: Long,
    ) {
        private val ring = FloatArray(FFT_SIZE)
        private val real = FloatArray(FFT_SIZE)
        private val imag = FloatArray(FFT_SIZE)
        private val prevBands = FloatArray(AudioWindowFingerprint.BAND_COUNT)
        private var hasPrevBands = false
        private var filled = 0

        private val hashes = ArrayList<Int>(1_280)
        private val rmsLevels = ArrayList<Float>(1_280)
        private val bandEnergies = ArrayList<Float>(1_280 * AudioWindowFingerprint.BAND_COUNT)

        fun resetStartMs(newStartMs: Long) {
            if (hashes.isEmpty()) startOffsetMs = newStartMs
        }

        fun pushSample(sample: Float) {
            ring[filled] = sample
            filled += 1
            if (filled == FFT_SIZE) {
                emitFrame()
                // 将重叠尾部顺移到缓冲开头，确保下一帧连续无覆写。
                val overlap = FFT_SIZE - HOP_SAMPLES
                System.arraycopy(ring, HOP_SAMPLES, ring, 0, overlap)
                filled = overlap
            }
        }

        private fun emitFrame() {
            var energySum = 0.0
            for (i in 0 until FFT_SIZE) {
                val s = ring[i]
                energySum += s * s
                real[i] = s * hannWindow[i]
                imag[i] = 0f
            }
            val rms = sqrt(energySum / FFT_SIZE).toFloat()
            fftInPlace(real, imag)

            val bands = FloatArray(AudioWindowFingerprint.BAND_COUNT)
            for (b in 0 until AudioWindowFingerprint.BAND_COUNT) {
                val lo = bandEdges[b]
                val hi = min(bandEdges[b + 1].coerceAtLeast(lo + 1), FFT_SIZE / 2)
                var bandPower = 0f
                for (k in lo until hi) {
                    val re = real[k]
                    val im = imag[k]
                    bandPower += re * re + im * im
                }
                bands[b] = ln(bandPower / (hi - lo).coerceAtLeast(1) + LOG_EPSILON)
            }

            if (hasPrevBands) {
                var hash = 0
                for (b in 0 until AudioWindowFingerprint.BAND_COUNT - 1) {
                    val delta = (bands[b + 1] - bands[b]) - (prevBands[b + 1] - prevBands[b])
                    if (delta > 0f) hash = hash or (1 shl b)
                }
                hashes.add(hash)
                rmsLevels.add(rms)
                for (b in 0 until AudioWindowFingerprint.BAND_COUNT) {
                    bandEnergies.add(bands[b])
                }
            }
            System.arraycopy(bands, 0, prevBands, 0, AudioWindowFingerprint.BAND_COUNT)
            hasPrevBands = true
        }

        fun build(): AudioWindowFingerprint? {
            if (hashes.isEmpty()) return null
            return AudioWindowFingerprint(
                startOffsetMs = startOffsetMs,
                frameStepMs = AudioWindowFingerprint.FRAME_STEP_MS,
                hashes = hashes.toIntArray(),
                rmsLevels = rmsLevels.toFloatArray(),
                bandEnergies = bandEnergies.toFloatArray(),
            )
        }
    }

    private fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val half = len shr 1
            val step = n / len
            var i = 0
            while (i < n) {
                var k = 0
                while (k < half) {
                    val twiddleIdx = k * step
                    val c = fftCos[twiddleIdx]
                    val s = fftSin[twiddleIdx]
                    val ur = real[i + k]
                    val ui = imag[i + k]
                    val vr = real[i + k + half] * c - imag[i + k + half] * s
                    val vi = real[i + k + half] * s + imag[i + k + half] * c
                    real[i + k] = ur + vr
                    imag[i + k] = ui + vi
                    real[i + k + half] = ur - vr
                    imag[i + k + half] = ui - vi
                    k += 1
                }
                i += len
            }
            len = len shl 1
        }
    }
}
