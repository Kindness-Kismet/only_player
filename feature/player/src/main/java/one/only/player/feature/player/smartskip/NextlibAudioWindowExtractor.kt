package one.only.player.feature.player.smartskip

import android.content.Context
import android.media.AudioFormat
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegAudioDecoderAdapter
import java.io.EOFException
import java.util.ArrayDeque
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import one.only.player.core.common.Logger

// 复用 Media3 Extractor 与 Nextlib FFmpeg 音频解码器，兜底系统缺少解码器的音轨。
@OptIn(UnstableApi::class)
internal class NextlibAudioWindowExtractor(
    private val context: Context,
    private val featureExtractor: AudioFeatureExtractor,
) {
    private companion object {
        const val TAG = AudioFeatureExtractor.TAG
        const val MAX_HEADER_READS = 512
        const val INITIAL_STAGING_BYTES = 16_384
        const val DISCARD_SCRATCH_BYTES = 8_192
    }

    suspend fun extract(
        uri: Uri,
        hintDurationMs: Long,
    ): MediaWindowFingerprints? {
        val session = DemuxSession(context, uri)
        try {
            if (!session.openAndDiscover()) return null
            val audioFormat = session.audioFormat ?: return null
            val mime = audioFormat.sampleMimeType
            if (!FfmpegAudioDecoderAdapter.supportsFormat(mime)) {
                Logger.info(TAG, "Nextlib does not support mime=$mime for $uri")
                return null
            }

            val seekMapDurationMs = session.seekMap
                ?.durationUs
                ?.takeIf { it > 0L && it != C.TIME_UNSET }
                ?.div(1_000L)
                ?: 0L
            val durationMs = if (hintDurationMs > 0L) hintDurationMs else seekMapDurationMs
            val windowMs = ChapterSmartSkipDetector.windowDurationMs(durationMs)
            if (windowMs <= 0L) return null

            val intro = decodeWindow(
                session = session,
                audioFormat = audioFormat,
                windowName = "intro",
                startMs = 0L,
                endMs = windowMs,
                seekToStart = false,
            )
            coroutineContext.ensureActive()

            val tailStartMs = (durationMs - windowMs).coerceAtLeast(0L)
            val outro = if (tailStartMs > 0L) {
                decodeWindow(
                    session = session,
                    audioFormat = audioFormat,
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
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.error(TAG, "Nextlib audio fingerprint extraction failed for $uri", error)
            return null
        } finally {
            session.release()
        }
    }

    private suspend fun decodeWindow(
        session: DemuxSession,
        audioFormat: Format,
        windowName: String,
        startMs: Long,
        endMs: Long,
        seekToStart: Boolean,
    ): AudioWindowFingerprint? {
        if (seekToStart && !session.seekTo(startMs * 1_000L)) {
            Logger.info(TAG, "Nextlib seek unavailable for window=$windowName")
            return null
        }

        val mime = audioFormat.sampleMimeType ?: return null
        val decoder = FfmpegAudioDecoderAdapter(audioFormat, false)
        val consumer = featureExtractor.createWindowConsumer(
            startMs = startMs,
            initialSampleRate = audioFormat.sampleRate.takeIf { it > 0 } ?: AudioFeatureExtractor.DEFAULT_SAMPLE_RATE,
            initialChannelCount = audioFormat.channelCount.takeIf { it > 0 } ?: AudioFeatureExtractor.DEFAULT_CHANNEL_COUNT,
            initialPcmEncoding = AudioFormat.ENCODING_PCM_16BIT,
        )
        val startedWallMs = SystemClock.elapsedRealtime()
        var exitReason = "unknown"
        var inPackets = 0
        var outBuffers = 0
        var isInputDone = false
        var isOutputDone = false
        var idlePolls = 0
        val startUs = startMs * 1_000L
        val endUs = endMs * 1_000L

        try {
            while (!isOutputDone) {
                coroutineContext.ensureActive()
                if (SystemClock.elapsedRealtime() - startedWallMs >= AudioFeatureExtractor.MAX_WINDOW_WALL_MS) {
                    exitReason = "timeout"
                    break
                }

                var madeProgress = false
                val outBuf = decoder.dequeueOutputBuffer()
                if (outBuf != null) {
                    madeProgress = true
                    idlePolls = 0
                    outBuffers += 1
                    try {
                        if (outBuf.isEndOfStream) {
                            exitReason = "eos"
                            isOutputDone = true
                        } else {
                            val sr = decoder.sampleRate.takeIf { it > 0 } ?: consumer.sampleRate
                            val ch = decoder.channelCount.takeIf { it > 0 } ?: consumer.channelCount
                            val enc = decoder.encoding.takeIf { it > 0 } ?: AudioFormat.ENCODING_PCM_16BIT
                            consumer.updateFormat(sr, ch, enc)
                            val data = outBuf.data
                            val ptsUs = outBuf.timeUs
                            if (!outBuf.shouldBeSkipped && data != null && data.remaining() > 0 && ptsUs in (startUs - 20_000L)..endUs) {
                                consumer.feed(data, ptsUs, startMs)
                            }
                            if (ptsUs > endUs) {
                                exitReason = "pts_end"
                                isOutputDone = true
                            }
                        }
                    } finally {
                        outBuf.release()
                    }
                    if (outBuffers % AudioFeatureExtractor.YIELD_EVERY_FRAMES == 0) yield()
                }

                if (!isOutputDone && !isInputDone) {
                    val packet = session.pollOrReadPacket()
                    val inBuf = decoder.dequeueInputBuffer()
                    if (inBuf != null) {
                        madeProgress = true
                        inBuf.clear()
                        if (packet == null || packet.timeUs > endUs + 500_000L) {
                            inBuf.setFlags(C.BUFFER_FLAG_END_OF_STREAM)
                            decoder.queueInputBuffer(inBuf)
                            isInputDone = true
                        } else {
                            inBuf.ensureSpaceForWrite(packet.data.size)
                            inBuf.data?.put(packet.data)
                            inBuf.flip()
                            inBuf.timeUs = packet.timeUs
                            decoder.queueInputBuffer(inBuf)
                            inPackets += 1
                        }
                    } else if (packet != null) {
                        session.pushBackPacket(packet)
                    }
                }

                if (!isOutputDone && !madeProgress) {
                    idlePolls += 1
                    val limit = if (isInputDone) {
                        AudioFeatureExtractor.MAX_EOS_IDLE_POLLS
                    } else {
                        AudioFeatureExtractor.MAX_STALL_IDLE_POLLS
                    }
                    if (idlePolls >= limit) {
                        exitReason = if (isInputDone) "eos_idle" else "idle_stall"
                        isOutputDone = true
                    } else {
                        delay(1L)
                    }
                }
            }

            val result = consumer.build()
            Logger.info(
                TAG,
                "window=$windowName decoder=nextlib mime=$mime sr=${consumer.sampleRate} ch=${consumer.channelCount} " +
                    "exit=$exitReason inPackets=$inPackets outBuffers=$outBuffers fpFrames=${result?.frameCount ?: 0} " +
                    "elapsedMs=${SystemClock.elapsedRealtime() - startedWallMs}",
            )
            return result
        } finally {
            runCatching { decoder.release() }
        }
    }

    private class AudioPacket(
        val data: ByteArray,
        val timeUs: Long,
    )

    private class DemuxSession(
        context: Context,
        private val uri: Uri,
    ) : ExtractorOutput {
        private val dataSource = DefaultDataSource(context, false)
        private val positionHolder = PositionHolder()
        private val discardOutput = DiscardingTrackOutput()
        private var extractor: Extractor? = null
        private var input: DefaultExtractorInput? = null
        private var audioTrackId: Int = C.INDEX_UNSET
        private var packetOutput: PacketCollectorTrackOutput? = null
        private var tracksEnded = false
        private var isEof = false

        var audioFormat: Format? = null
            private set
        var seekMap: SeekMap? = null
            private set

        fun openAndDiscover(): Boolean {
            val initialInput = reopenAt(0L)
            val candidates = DefaultExtractorsFactory().createExtractors()
            val matched = sniffExtractor(candidates, initialInput) ?: return false
            extractor = matched
            matched.init(this)

            var reads = 0
            while ((audioFormat == null || seekMap == null) && reads < MAX_HEADER_READS) {
                if (tracksEnded && audioFormat == null) return false
                if (!readOnce(matched)) return false
                reads += 1
            }
            return audioFormat != null
        }

        fun seekTo(targetTimeUs: Long): Boolean {
            val activeExtractor = extractor ?: return false
            val activeSeekMap = seekMap ?: return false
            if (!activeSeekMap.isSeekable) return false
            val seekPoint = activeSeekMap.getSeekPoints(targetTimeUs).first
            activeExtractor.seek(seekPoint.position, seekPoint.timeUs)
            reopenAt(seekPoint.position)
            packetOutput?.resetForSeek()
            isEof = false
            return true
        }

        fun pollOrReadPacket(): AudioPacket? {
            val output = packetOutput ?: return null
            val activeExtractor = extractor ?: return null
            while (output.packets.isEmpty() && !isEof) {
                if (!readOnce(activeExtractor)) break
            }
            return output.packets.pollFirst()
        }

        fun pushBackPacket(packet: AudioPacket) {
            packetOutput?.packets?.addFirst(packet)
        }

        fun release() {
            runCatching { extractor?.release() }
            runCatching { dataSource.close() }
        }

        override fun track(id: Int, type: Int): TrackOutput {
            if (type == C.TRACK_TYPE_AUDIO && audioTrackId == C.INDEX_UNSET) {
                audioTrackId = id
                val collector = PacketCollectorTrackOutput { format -> audioFormat = format }
                packetOutput = collector
                return collector
            }
            return discardOutput
        }

        override fun endTracks() {
            tracksEnded = true
        }

        override fun seekMap(seekMap: SeekMap) {
            this.seekMap = seekMap
        }

        private fun sniffExtractor(
            candidates: Array<Extractor>,
            targetInput: DefaultExtractorInput,
        ): Extractor? {
            for (candidate in candidates) {
                val matched = try {
                    candidate.sniff(targetInput)
                } catch (_: Exception) {
                    false
                } finally {
                    targetInput.resetPeekPosition()
                }
                if (matched) return candidate
            }
            return null
        }

        private fun reopenAt(position: Long): DefaultExtractorInput {
            runCatching { dataSource.close() }
            val spec = DataSpec.Builder()
                .setUri(uri)
                .setPosition(position)
                .build()
            val remaining = dataSource.open(spec)
            val totalLength = if (remaining == C.LENGTH_UNSET.toLong()) {
                C.LENGTH_UNSET.toLong()
            } else {
                position + remaining
            }
            return DefaultExtractorInput(dataSource, position, totalLength).also { input = it }
        }

        private fun readOnce(activeExtractor: Extractor): Boolean {
            val activeInput = input ?: return false
            return when (activeExtractor.read(activeInput, positionHolder)) {
                Extractor.RESULT_CONTINUE -> true
                Extractor.RESULT_SEEK -> {
                    reopenAt(positionHolder.position)
                    true
                }
                Extractor.RESULT_END_OF_INPUT -> {
                    isEof = true
                    false
                }
                else -> false
            }
        }
    }

    private class PacketCollectorTrackOutput(
        private val onFormat: (Format) -> Unit,
    ) : TrackOutput {
        private var staging = ByteArray(INITIAL_STAGING_BYTES)
        private var stagingCount = 0
        private val discardScratch = ByteArray(DISCARD_SCRATCH_BYTES)
        val packets = ArrayDeque<AudioPacket>()

        override fun format(format: Format) {
            onFormat(format)
        }

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int {
            if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
                val toRead = minOf(length, discardScratch.size)
                val read = input.read(discardScratch, 0, toRead)
                return handleReadResult(read, allowEndOfInput)
            }
            ensureCapacity(stagingCount + length)
            val read = input.read(staging, stagingCount, length)
            val result = handleReadResult(read, allowEndOfInput)
            if (result > 0) stagingCount += result
            return result
        }

        override fun sampleData(
            data: ParsableByteArray,
            length: Int,
            sampleDataPart: Int,
        ) {
            if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
                data.skipBytes(length)
                return
            }
            ensureCapacity(stagingCount + length)
            data.readBytes(staging, stagingCount, length)
            stagingCount += length
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            if (size > 0 && stagingCount >= size + offset) {
                val start = stagingCount - size - offset
                packets.addLast(AudioPacket(staging.copyOfRange(start, start + size), timeUs))
            }
            if (offset > 0 && stagingCount >= offset) {
                System.arraycopy(staging, stagingCount - offset, staging, 0, offset)
                stagingCount = offset
            } else {
                stagingCount = 0
            }
        }

        fun resetForSeek() {
            stagingCount = 0
            packets.clear()
        }

        private fun handleReadResult(read: Int, allowEndOfInput: Boolean): Int {
            if (read != C.RESULT_END_OF_INPUT) return read
            if (allowEndOfInput) return C.RESULT_END_OF_INPUT
            throw EOFException()
        }

        private fun ensureCapacity(required: Int) {
            if (required <= staging.size) return
            var nextSize = staging.size
            while (nextSize < required) {
                nextSize *= 2
            }
            staging = staging.copyOf(nextSize)
        }
    }
}
