package one.only.player.feature.player.service.decoder.windows

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.DecoderOutputBuffer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DrainingDecoderAdapter

@UnstableApi
internal class WindowsMediaDecoderException(message: String, cause: Throwable? = null) : DecoderException(message, cause)

@UnstableApi
internal abstract class WindowsMediaDecoder<O : DecoderOutputBuffer>(
    protected val handle: Long,
    bufferCount: Int,
    outputType: Class<O>,
) : DrainingDecoderAdapter<O, WindowsMediaDecoderException>(bufferCount, outputType) {
    private val frameInfo = LongArray(4)
    private var isDraining = false
    private var isFirstFramePending = false

    override fun createInputBuffer(): DecoderInputBuffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT)

    override fun createUnexpectedDecodeException(error: Throwable): WindowsMediaDecoderException = WindowsMediaDecoderException("Unexpected Windows Media decode error", error)

    override fun decode(input: DecoderInputBuffer, output: O, reset: Boolean): Boolean {
        if (reset) {
            WindowsMediaNative.flush(handle)
            isDraining = false
            isFirstFramePending = false
        }
        isFirstFramePending = isFirstFramePending || input.isFirstSample
        if (!isDraining) {
            val payload = if (input.isEndOfStream) null else checkNotNull(input.data)
            WindowsMediaNative.send(handle, payload, payload?.position() ?: 0, payload?.remaining() ?: 0, input.timeUs)
                .requireSuccess("send packet")
            isDraining = input.isEndOfStream
        }
        return when (val result = WindowsMediaNative.receive(handle, frameInfo)) {
            WindowsMediaNative.FRAME -> {
                val timeUs = frameInfo[0].takeUnless { it == Long.MIN_VALUE } ?: input.timeUs
                copyFrame(output, timeUs, frameInfo)
                if (isFirstFramePending) {
                    output.addFlag(C.BUFFER_FLAG_FIRST_SAMPLE)
                    isFirstFramePending = false
                }
                true
            }
            WindowsMediaNative.END -> {
                if (!isDraining) throw WindowsMediaDecoderException("Unexpected Windows Media decoder EOF")
                output.addFlag(C.BUFFER_FLAG_END_OF_STREAM)
                true
            }
            WindowsMediaNative.NEED_INPUT -> {
                if (isDraining) throw WindowsMediaDecoderException("Windows Media decoder requested input after EOF")
                false
            }
            else -> throw WindowsMediaDecoderException("Windows Media receive frame failed: $result")
        }
    }

    protected abstract fun copyFrame(output: O, timeUs: Long, frameInfo: LongArray)

    override fun release() {
        super.release()
        WindowsMediaNative.close(handle)
    }

    companion object {
        fun openVideo(format: Format): Long = WindowsMediaNative.open(
            true,
            format.width,
            format.height,
            0,
            0,
            format.initializationData.first(),
        ).requireHandle("WMV3")

        fun openAudio(format: Format): Long = WindowsMediaNative.open(
            false,
            format.sampleRate,
            format.channelCount,
            format.averageBitrate,
            WindowsMediaFormat.blockAlign(format),
            format.initializationData.first(),
        ).requireHandle("WMA2")

        private fun Long.requireHandle(codec: String): Long {
            if (this == 0L) throw WindowsMediaDecoderException("Failed to initialize $codec decoder")
            return this
        }
    }
}

internal fun Int.requireSuccess(operation: String): Int {
    if (this < 0) throw WindowsMediaDecoderException("Windows Media $operation failed: $this")
    return this
}
