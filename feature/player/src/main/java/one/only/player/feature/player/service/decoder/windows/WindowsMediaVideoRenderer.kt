package one.only.player.feature.player.service.decoder.windows

import android.os.Handler
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.CryptoConfig
import androidx.media3.decoder.VideoDecoderOutputBuffer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.video.DecoderVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

@UnstableApi
internal class WindowsMediaVideoRenderer(
    allowedJoiningTimeMs: Long,
    eventHandler: Handler,
    listener: VideoRendererEventListener,
    maxDroppedFrames: Int,
) : DecoderVideoRenderer(allowedJoiningTimeMs, eventHandler, listener, maxDroppedFrames) {
    private var decoder: WindowsMediaVideoDecoder? = null

    override fun getName(): String = "WindowsMediaVideoRenderer"

    override fun supportsFormat(format: Format): Int = when {
        format.sampleMimeType != WindowsMediaFormat.WMV3 -> C.FORMAT_UNSUPPORTED_TYPE
        format.cryptoType != C.CRYPTO_TYPE_NONE -> RendererCapabilities.create(C.FORMAT_UNSUPPORTED_DRM)
        else -> RendererCapabilities.create(C.FORMAT_HANDLED)
    }

    override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?): WindowsMediaVideoDecoder = WindowsMediaVideoDecoder(format).also { decoder = it }

    override fun setDecoderOutputMode(outputMode: Int) {
        decoder?.outputMode = outputMode
    }

    override fun renderOutputBufferToSurface(outputBuffer: VideoDecoderOutputBuffer, surface: Surface) {
        try {
            checkNotNull(decoder).draw(outputBuffer, surface)
        } finally {
            outputBuffer.release()
        }
    }

    override fun releaseDecoder() {
        super.releaseDecoder()
        decoder = null
    }
}

@UnstableApi
internal class WindowsMediaVideoDecoder(format: Format) :
    WindowsMediaDecoder<VideoDecoderOutputBuffer>(
        openVideo(format),
        bufferCount = 4,
        outputType = VideoDecoderOutputBuffer::class.java,
    ) {
    private val rotation = Math.floorMod(format.rotationDegrees, 360).takeIf { it % 90 == 0 } ?: 0
    private val swapsDimensions = rotation == 90 || rotation == 270
    private val displayFormat = format.buildUpon()
        .setRotationDegrees(0)
        .setPixelWidthHeightRatio(if (swapsDimensions) 1f / format.pixelWidthHeightRatio else format.pixelWidthHeightRatio)
        .build()

    @Volatile
    var outputMode: Int = C.VIDEO_OUTPUT_MODE_NONE

    override fun getName(): String = "ffmpeg-wmv3"

    override fun createOutputBuffer(): VideoDecoderOutputBuffer = VideoDecoderOutputBuffer(::releaseOutputBuffer)

    override fun copyFrame(output: VideoDecoderOutputBuffer, timeUs: Long, frameInfo: LongArray) {
        val width = frameInfo[if (swapsDimensions) 2 else 1].toInt()
        val height = frameInfo[if (swapsDimensions) 1 else 2].toInt()
        output.init(timeUs, outputMode, null)
        if (!output.initForYuvFrame(width, height, width, (width + 1) / 2, frameInfo[3].toInt())) {
            throw WindowsMediaDecoderException("Invalid WMV3 frame dimensions: ${width}x$height")
        }
        output.format = displayFormat
        WindowsMediaNative.copyVideo(handle, checkNotNull(output.data), rotation).requireSuccess("copy video frame")
    }

    fun draw(output: VideoDecoderOutputBuffer, surface: Surface) {
        WindowsMediaNative.drawVideo(
            handle,
            surface,
            checkNotNull(output.data),
            output.width,
            output.height,
            output.colorspace,
            displayFormat.colorInfo?.colorRange == C.COLOR_RANGE_FULL,
        ).requireSuccess("render video frame")
    }
}
