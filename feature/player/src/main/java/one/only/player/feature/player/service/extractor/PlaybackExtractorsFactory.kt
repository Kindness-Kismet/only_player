package one.only.player.feature.player.service.extractor

import androidx.media3.common.ParserException
import androidx.media3.common.util.TimestampAdjuster
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory
import one.only.player.core.common.Logger
import one.only.player.feature.player.subtitle.NormalizingSubtitleExtractorsFactory

// 覆盖 128 Mbps TS 在 100 ms PCR 周期内的数据量，时长探测与二分 seek 使用同一窗口。
private const val TS_TIMESTAMP_SEARCH_BYTES = 2 * 1024 * 1024

internal fun createPlaybackExtractorsFactory(
    shouldUseFastStart: Boolean,
    seekMap: SeekMap? = null,
): ExtractorsFactory = NormalizingSubtitleExtractorsFactory(
    delegate = createSubtitleExtractorsFactory(
        matroskaFlags = if (shouldUseFastStart || seekMap != null) MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES else 0,
    ),
    seekMap = seekMap,
)

private fun createSubtitleExtractorsFactory(
    matroskaFlags: Int = 0,
) = FfmpegSubtitleExtractorsFactory(
    delegate = DefaultExtractorsFactory().setTsExtractorTimestampSearchBytes(TS_TIMESTAMP_SEARCH_BYTES),
    matroskaFlags = matroskaFlags,
)

internal class LenientExtractorsFactory : ExtractorsFactory {
    private val delegate = createSubtitleExtractorsFactory()

    override fun setSubtitleParserFactory(factory: SubtitleParser.Factory) = apply {
        delegate.setSubtitleParserFactory(factory)
    }

    override fun createExtractors(): Array<Extractor> {
        val defaults = delegate.createExtractors()
        return Array(defaults.size + 1) { index ->
            if (index == 0) LenientMp4Extractor() else defaults[index - 1]
        }
    }
}

internal class MpegTsExtractorsFactory : ExtractorsFactory {
    private var subtitleParserFactory: SubtitleParser.Factory = DefaultSubtitleParserFactory()

    override fun setSubtitleParserFactory(factory: SubtitleParser.Factory) = apply {
        subtitleParserFactory = factory
    }

    override fun createExtractors(): Array<Extractor> = arrayOf(
        TsExtractor(
            TsExtractor.MODE_SINGLE_PMT,
            0,
            subtitleParserFactory,
            TimestampAdjuster(0),
            DefaultTsPayloadReaderFactory(0),
            TS_TIMESTAMP_SEARCH_BYTES,
        ),
    )
}

private class LenientMp4Extractor : ForwardingExtractor(Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED)) {
    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int = try {
        super.read(input, seekPosition)
    } catch (exception: ParserException) {
        Logger.error("PlayerService", "Lenient extractor treating error as end of input", exception)
        Extractor.RESULT_END_OF_INPUT
    }
}
