package one.only.player.feature.player.service.decoder.windows

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
internal object WindowsMediaFormat {
    const val WMV3 = "video/x-wmv3"
    const val WMA2 = "audio/x-wmav2"
    const val VFW_CODEC_ID = "V_MS/VFW/FOURCC"
    const val ACM_CODEC_ID = "A_MS/ACM"

    private const val BITMAP_HEADER_SIZE = 40
    private const val WMV3_FOURCC = 0x33564D57
    private const val WAVE_FORMAT_SIZE = 18
    private const val WMA2_WAVE_TAG = 0x0161
    private const val BLOCK_ALIGN_OFFSET = 12

    fun fromMatroska(format: Format, codecId: String, privateData: ByteArray): Format? = when (codecId) {
        VFW_CODEC_ID -> parseWmv3(format, privateData)
        ACM_CODEC_ID -> parseWma2(format, privateData)
        else -> null
    }

    fun blockAlign(format: Format): Int = littleEndian(format.initializationData[1]).unsignedShort(0)

    private fun parseWmv3(format: Format, privateData: ByteArray): Format? {
        if (format.sampleMimeType != MimeTypes.VIDEO_UNKNOWN || privateData.size < BITMAP_HEADER_SIZE + 4) return null
        val header = littleEndian(privateData)
        if (header.getInt(0) < BITMAP_HEADER_SIZE || header.getInt(16) != WMV3_FOURCC) return null

        val width = format.width.takeIf { it > 0 } ?: header.getInt(4)
        val height = format.height.takeIf { it > 0 } ?: header.getInt(8)
        if (width <= 0 || height <= 0) return null
        return format.buildUpon()
            .setSampleMimeType(WMV3)
            .setCodecs("wmv3")
            .setWidth(width)
            .setHeight(height)
            .setInitializationData(listOf(privateData.copyOfRange(BITMAP_HEADER_SIZE, privateData.size)))
            .build()
    }

    private fun parseWma2(format: Format, privateData: ByteArray): Format? {
        if (format.sampleMimeType != MimeTypes.AUDIO_UNKNOWN || privateData.size < WAVE_FORMAT_SIZE) return null
        val header = littleEndian(privateData)
        if (header.unsignedShort(0) != WMA2_WAVE_TAG) return null

        val channelCount = header.unsignedShort(2)
        val sampleRate = header.getInt(4)
        val bytesPerSecond = header.getInt(8)
        val blockAlign = header.unsignedShort(BLOCK_ALIGN_OFFSET)
        val extraSize = header.unsignedShort(16)
        if (channelCount !in 1..2 || sampleRate <= 0 || bytesPerSecond !in 1..Int.MAX_VALUE / 8 || blockAlign == 0) {
            return null
        }
        if (extraSize > privateData.size - WAVE_FORMAT_SIZE) return null
        return format.buildUpon()
            .setSampleMimeType(WMA2)
            .setCodecs("wmav2")
            .setSampleRate(sampleRate)
            .setChannelCount(channelCount)
            .setAverageBitrate(bytesPerSecond * 8)
            .setInitializationData(
                listOf(
                    privateData.copyOfRange(WAVE_FORMAT_SIZE, WAVE_FORMAT_SIZE + extraSize),
                    privateData.copyOfRange(BLOCK_ALIGN_OFFSET, BLOCK_ALIGN_OFFSET + 2),
                ),
            )
            .build()
    }

    private fun littleEndian(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    private fun ByteBuffer.unsignedShort(offset: Int): Int = getShort(offset).toInt() and 0xFFFF
}
