package one.only.player.feature.player.engine.media3

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SniffFailure
import androidx.media3.extractor.TrackOutput

// 为外挂音频源仅保留音轨，并注入稳定轨道 ID 与文件名标签以便识别和移除。
@OptIn(UnstableApi::class)
class LabeledAudioExtractorsFactory(
    private val delegate: ExtractorsFactory,
    private val externalAudioId: String,
    private val externalAudioLabel: String,
) : ExtractorsFactory {

    override fun createExtractors(): Array<Extractor> = delegate.createExtractors().map { extractor ->
        LabeledAudioExtractor(
            delegate = extractor,
            externalAudioId = externalAudioId,
            externalAudioLabel = externalAudioLabel,
        )
    }.toTypedArray()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: MutableMap<String, MutableList<String>>,
    ): Array<Extractor> = delegate.createExtractors(uri, responseHeaders).map { extractor ->
        LabeledAudioExtractor(
            delegate = extractor,
            externalAudioId = externalAudioId,
            externalAudioLabel = externalAudioLabel,
        )
    }.toTypedArray()
}

@OptIn(UnstableApi::class)
private class LabeledAudioExtractor(
    private val delegate: Extractor,
    private val externalAudioId: String,
    private val externalAudioLabel: String,
) : Extractor {

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.sniffFailureDetails

    override fun init(output: ExtractorOutput) {
        delegate.init(
            LabeledAudioExtractorOutput(
                delegate = output,
                externalAudioId = externalAudioId,
                externalAudioLabel = externalAudioLabel,
            ),
        )
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int = delegate.read(input, seekPosition)

    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)

    override fun release() = delegate.release()

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation
}

@OptIn(UnstableApi::class)
private class LabeledAudioExtractorOutput(
    private val delegate: ExtractorOutput,
    private val externalAudioId: String,
    private val externalAudioLabel: String,
) : ExtractorOutput {

    private var audioTrackCount = 0

    override fun track(id: Int, type: Int): TrackOutput {
        // 丢弃外挂文件中的封面、视频或字幕轨，让合并后的轨道只保留主视频。
        if (type != C.TRACK_TYPE_AUDIO) return DiscardingTrackOutput()
        val ordinal = audioTrackCount++
        val trackId = if (ordinal == 0) externalAudioId else "$externalAudioId:$ordinal"
        return LabeledAudioTrackOutput(
            delegate = delegate.track(id, type),
            trackId = trackId,
            externalAudioLabel = externalAudioLabel,
            shouldCombineOriginalLabel = ordinal > 0,
        )
    }

    override fun endTracks() = delegate.endTracks()

    override fun seekMap(seekMap: SeekMap) = delegate.seekMap(seekMap)
}

@OptIn(UnstableApi::class)
private class LabeledAudioTrackOutput(
    private val delegate: TrackOutput,
    private val trackId: String,
    private val externalAudioLabel: String,
    private val shouldCombineOriginalLabel: Boolean,
) : TrackOutput {

    override fun durationUs(durationUs: Long) {
        delegate.durationUs(durationUs)
    }

    override fun format(format: Format) {
        val originalLabel = format.label?.takeIf(String::isNotBlank)
        val resolvedLabel = when {
            externalAudioLabel.isBlank() -> originalLabel
            shouldCombineOriginalLabel && originalLabel != null -> "$externalAudioLabel · $originalLabel"
            else -> externalAudioLabel
        }
        delegate.format(
            format.buildUpon()
                .setId(trackId)
                .setLabel(resolvedLabel)
                .build(),
        )
    }

    override fun sampleData(
        input: DataReader,
        length: Int,
        allowEndOfInput: Boolean,
        sampleDataPart: Int,
    ): Int = delegate.sampleData(input, length, allowEndOfInput, sampleDataPart)

    override fun sampleData(
        data: ParsableByteArray,
        length: Int,
        sampleDataPart: Int,
    ) = delegate.sampleData(data, length, sampleDataPart)

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) = delegate.sampleMetadata(timeUs, flags, size, offset, cryptoData)
}
