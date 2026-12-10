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
    private val shouldSwapDimensions = rotation == 90 || rotation == 270
    private val displayFormat = format.buildUpon()
        .setRotationDegrees(0)
        .setPixelWidthHeightRatio(if (shouldSwapDimensions) 1f / format.pixelWidthHeightRatio else format.pixelWidthHeightRatio)
        .build()

    @Volatile
    var outputMode: Int = C.VIDEO_OUTPUT_MODE_NONE

    override fun getName(): String = "ffmpeg-wmv3"

    override fun createOutputBuffer(): VideoDecoderOutputBuffer = VideoDecoderOutputBuffer(::releaseOutputBuffer)

    override fun copyFrame(output: VideoDecoderOutputBuffer, timeUs: Long, frameInfo: LongArray) {
        val width = frameInfo[if (shouldSwapDimensions) 2 else 1].toInt()
        val height = frameInfo[if (shouldSwapDimensions) 1 else 2].toInt()
        val lumaStride = paddedStride(width)
        val chromaStride = paddedStride((width + 1) / 2)
        output.init(timeUs, outputMode, null)
        if (!output.initForYuvFrame(width, height, lumaStride, chromaStride, frameInfo[3].toInt())) {
            throw WindowsMediaDecoderException("Invalid WMV3 frame dimensions: ${width}x$height")
        }
        output.format = displayFormat
        WindowsMediaNative.copyVideo(handle, checkNotNull(output.data), rotation, lumaStride, chromaStride)
            .requireSuccess("copy video frame")
    }

    fun draw(
        output: VideoDecoderOutputBuffer,
        surface: Surface,
    ) {
        val strides = checkNotNull(output.yuvStrides)
        WindowsMediaNative.drawVideo(
            handle,
            surface,
            checkNotNull(output.data),
            output.width,
            output.height,
            strides[0],
            strides[1],
            output.colorspace,
            displayFormat.colorInfo?.colorRange == C.COLOR_RANGE_FULL,
        ).requireSuccess("render video frame")
    }
}

// 每行对齐后额外预留 16 字节，满足 swscale 的输入缓冲约定。
private fun paddedStride(width: Int): Int = ((width + YUV_ALIGNMENT_BYTES - 1) / YUV_ALIGNMENT_BYTES + 1) * YUV_ALIGNMENT_BYTES

private const val YUV_ALIGNMENT_BYTES = 16
