package one.only.player.feature.player.subtitle

import android.util.SparseArray
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.EbmlProcessor
import androidx.media3.extractor.mkv.MatroskaExtractor
import one.only.player.feature.player.service.decoder.windows.WindowsMediaFormat

@UnstableApi
internal class MatroskaCompatibilityExtractor(
    delegate: Extractor,
) : ForwardingExtractor(delegate) {

    private val matroska = delegate.underlyingImplementation as MatroskaExtractor

    init {
        val reader = readerField.get(matroska)
        val processor = processorField.get(reader) as EbmlProcessor
        processorField.set(
            reader,
            object : EbmlProcessor by processor {
                private var trackCodecId: String? = null

                override fun startMasterElement(
                    id: Int,
                    contentPosition: Long,
                    contentSize: Long,
                ) {
                    if (id == ID_TRACK_ENTRY) trackCodecId = null
                    processor.startMasterElement(id, contentPosition, contentSize)
                }

                override fun stringElement(id: Int, value: String) {
                    if (id == ID_CODEC_ID) trackCodecId = value
                    val codecId = if (id == ID_CODEC_ID && value == WEBM_DESCRIPTIONS_CODEC_ID) {
                        WEBM_CAPTIONS_CODEC_ID
                    } else {
                        value
                    }
                    processor.stringElement(id, codecId)
                }

                override fun endMasterElement(id: Int) {
                    val codecId = trackCodecId
                    // WebM descriptions 声明为 metadata，建轨前改为字幕才能触发 cues 转码。
                    if (id == ID_TRACK_ENTRY && codecId == WEBM_DESCRIPTIONS_CODEC_ID) {
                        processor.integerElement(ID_TRACK_TYPE, MATROSKA_SUBTITLE_TRACK_TYPE)
                    }
                    val legacyTrack = if (id == ID_TRACK_ENTRY &&
                        (codecId == WindowsMediaFormat.VFW_CODEC_ID || codecId == WindowsMediaFormat.ACM_CODEC_ID)
                    ) {
                        currentTrackField.get(matroska)
                    } else {
                        null
                    }
                    processor.endMasterElement(id)
                    if (legacyTrack != null && codecId != null) {
                        adaptWindowsMediaTrack(legacyTrack, codecId)
                    }
                    if (id == ID_EDITION_ENTRY) publishChapterFormats()
                }
            },
        )
    }

    private fun adaptWindowsMediaTrack(track: Any, codecId: String) {
        val format = formatField.get(track) as? Format ?: return
        val privateData = codecPrivateField.get(track) as? ByteArray ?: return
        val adaptedFormat = WindowsMediaFormat.fromMatroska(format, codecId, privateData) ?: return
        formatField.set(track, adaptedFormat)
    }

    private fun publishChapterFormats() {
        val tracks = tracksField.get(matroska) as SparseArray<*>
        for (index in 0 until tracks.size()) {
            val track = tracks.valueAt(index)
            if (waitingForDtsAnalysisField.getBoolean(track)) continue

            val format = formatField.get(track) as Format
            val output = outputField.get(track) as TrackOutput
            output.format(format)
        }
    }

    companion object {
        private const val ID_TRACK_ENTRY = 0xAE
        private const val ID_TRACK_TYPE = 0x83
        private const val ID_CODEC_ID = 0x86
        private const val ID_EDITION_ENTRY = 0x45B9
        private const val MATROSKA_SUBTITLE_TRACK_TYPE = 17L
        private const val WEBM_DESCRIPTIONS_CODEC_ID = "D_WEBVTT/DESCRIPTIONS"
        private const val WEBM_CAPTIONS_CODEC_ID = "D_WEBVTT/CAPTIONS"

        // Media3 1.11.1 没有公开 EBML 拦截入口，反射字段与对应保留规则须同步维护。
        private val readerField = MatroskaExtractor::class.java.getDeclaredField("reader").apply {
            isAccessible = true
        }
        private val processorField = Class.forName("androidx.media3.extractor.mkv.DefaultEbmlReader")
            .getDeclaredField("processor")
            .apply { isAccessible = true }
        private val tracksField = MatroskaExtractor::class.java.getDeclaredField("tracks").apply {
            isAccessible = true
        }
        private val trackClass = Class.forName("androidx.media3.extractor.mkv.MatroskaExtractor\$Track")
        private val currentTrackField = MatroskaExtractor::class.java.getDeclaredField("currentTrack").apply {
            isAccessible = true
        }
        private val codecPrivateField = trackClass.getDeclaredField("codecPrivate").apply { isAccessible = true }
        private val formatField = trackClass.getDeclaredField("format").apply { isAccessible = true }
        private val outputField = trackClass.getDeclaredField("output").apply { isAccessible = true }
        private val waitingForDtsAnalysisField = trackClass.getDeclaredField("waitingForDtsAnalysis").apply {
            isAccessible = true
        }
    }
}
