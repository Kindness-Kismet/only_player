package one.only.player.feature.player.service.decoder.windows

import android.view.Surface
import androidx.annotation.Keep
import java.nio.ByteBuffer

@Keep
internal object WindowsMediaNative {
    const val NEED_INPUT = 0
    const val FRAME = 1
    const val END = 2

    init {
        System.loadLibrary("onlyplayer_windows_media")
    }

    external fun open(
        isVideo: Boolean,
        widthOrSampleRate: Int,
        heightOrChannelCount: Int,
        bitRate: Int,
        blockAlign: Int,
        extraData: ByteArray,
    ): Long

    external fun send(
        handle: Long,
        input: ByteBuffer?,
        offset: Int,
        size: Int,
        timeUs: Long,
    ): Int

    external fun receive(
        handle: Long,
        frameInfo: LongArray,
    ): Int

    external fun copyAudio(
        handle: Long,
        output: ByteBuffer,
    ): Int

    external fun copyVideo(
        handle: Long,
        output: ByteBuffer,
        rotation: Int,
        lumaStride: Int,
        chromaStride: Int,
    ): Int

    external fun drawVideo(
        handle: Long,
        surface: Surface,
        pixels: ByteBuffer,
        width: Int,
        height: Int,
        lumaStride: Int,
        chromaStride: Int,
        colorSpace: Int,
        isFullRange: Boolean,
    ): Int

    external fun thumbnailPixels(
        fd: Int,
        startOffset: Long,
        length: Long,
        timeMs: Long,
        fraction: Float,
        maxSize: Int,
    ): IntArray?

    external fun flush(handle: Long)

    external fun close(handle: Long)
}
