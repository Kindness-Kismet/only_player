package one.only.player.feature.player.service.decoder.windows

import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.decoder.CryptoConfig
import androidx.media3.decoder.SimpleDecoderOutputBuffer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DecoderAudioRenderer

@UnstableApi
internal class WindowsMediaAudioRenderer(
    eventHandler: Handler,
    listener: AudioRendererEventListener,
    audioSink: AudioSink,
) : DecoderAudioRenderer<WindowsMediaAudioDecoder>(eventHandler, listener, audioSink) {
    override fun getName(): String = "WindowsMediaAudioRenderer"

    override fun supportsFormatInternal(format: Format): Int = when {
        format.sampleMimeType != WindowsMediaFormat.WMA2 -> C.FORMAT_UNSUPPORTED_TYPE
        format.cryptoType != C.CRYPTO_TYPE_NONE -> C.FORMAT_UNSUPPORTED_DRM
        !sinkSupportsFormat(format.pcmFormat()) -> C.FORMAT_UNSUPPORTED_SUBTYPE
        else -> C.FORMAT_HANDLED
    }

    override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?): WindowsMediaAudioDecoder = WindowsMediaAudioDecoder(format)

    override fun getOutputFormat(decoder: WindowsMediaAudioDecoder): Format = decoder.outputFormat
}

@UnstableApi
internal class WindowsMediaAudioDecoder(format: Format) :
    WindowsMediaDecoder<SimpleDecoderOutputBuffer>(
        openAudio(format),
        bufferCount = 12,
        outputType = SimpleDecoderOutputBuffer::class.java,
    ) {
    val outputFormat: Format = format.pcmFormat()

    override fun getName(): String = "ffmpeg-wmav2"

    override fun createOutputBuffer(): SimpleDecoderOutputBuffer = SimpleDecoderOutputBuffer(::releaseOutputBuffer)

    override fun copyFrame(output: SimpleDecoderOutputBuffer, timeUs: Long, frameInfo: LongArray) {
        val samples = frameInfo[1].toInt()
        val buffer = output.init(timeUs, samples * outputFormat.channelCount * Short.SIZE_BYTES)
        val bytes = WindowsMediaNative.copyAudio(handle, buffer).requireSuccess("copy audio samples")
        buffer.limit(bytes)
    }
}

@UnstableApi
private fun Format.pcmFormat(): Format = Util.getPcmFormat(C.ENCODING_PCM_16BIT, channelCount, sampleRate)
