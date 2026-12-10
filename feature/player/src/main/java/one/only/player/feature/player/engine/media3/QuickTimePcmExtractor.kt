package one.only.player.feature.player.engine.media3

import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.Mp4Box
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import java.nio.ByteBuffer

@UnstableApi
internal class QuickTimePcmExtractor(
    delegate: Extractor,
) : ForwardingExtractor(delegate) {

    private val mp4 = delegate.underlyingImplementation
    private val atomDataField = if (mp4 is Mp4Extractor) MP4_ATOM_DATA_FIELD else FRAGMENTED_MP4_ATOM_DATA_FIELD

    override fun read(
        input: ExtractorInput,
        seekPosition: PositionHolder,
    ): Int = super.read(
        object : ForwardingExtractorInput(input) {
            override fun readFully(target: ByteArray, offset: Int, length: Int) {
                super.readFully(target, offset, length)
                if (offset != Mp4Box.HEADER_SIZE || length != target.size - offset || target.size < STSD_HEADER_SIZE) return
                val data = ByteBuffer.wrap(target)
                if (data.getInt(4) != Mp4Box.TYPE_stsd) return
                val atom = atomDataField.get(mp4) as? ParsableByteArray ?: return
                if (atom.data !== target) return
                // 只修改解析器内的 stsd，原文件中的采样位置和大小保持不变。
                val normalized = data.normalizePcmEntries() ?: return
                atom.reset(normalized)
            }
        },
        seekPosition,
    )

    private companion object {
        // Media3 1.11.1 没有公开 stsd 转换入口，字段与对应保留规则须同步维护。
        val MP4_ATOM_DATA_FIELD = Mp4Extractor::class.java.getDeclaredField("atomData").apply { isAccessible = true }
        val FRAGMENTED_MP4_ATOM_DATA_FIELD = FragmentedMp4Extractor::class.java.getDeclaredField("atomData")
            .apply { isAccessible = true }
    }
}

private fun ByteBuffer.normalizePcmEntries(): ByteArray? {
    val entryCount = getInt(12)
    if (entryCount <= 0 || entryCount > (limit() - STSD_HEADER_SIZE) / Mp4Box.HEADER_SIZE) return null
    val replacements = mutableListOf<PcmEntry>()
    var outputSize = limit().toLong()
    var offset = STSD_HEADER_SIZE
    repeat(entryCount) {
        if (offset > limit() - Mp4Box.HEADER_SIZE) return null
        val size = getInt(offset)
        if (size < Mp4Box.HEADER_SIZE || size > limit() - offset) return null
        readPcmEntry(offset, size)?.let { entry ->
            replacements += entry
            outputSize += PCM_ENTRY_SIZE - size
        }
        offset += size
    }
    if (replacements.isEmpty() || outputSize > Int.MAX_VALUE) return null

    val output = ByteBuffer.allocate(outputSize.toInt())
    val source = array()
    var copiedUntil = 0
    for (entry in replacements) {
        output.put(source, copiedUntil, entry.offset - copiedUntil)
        val start = output.position()
        output.putInt(PCM_ENTRY_SIZE).putInt(entry.type)
        output.put(source, entry.offset + Mp4Box.HEADER_SIZE, SOUND_DESCRIPTION_SIZE - Mp4Box.HEADER_SIZE)
        // ISO PCM 复用 v0 公共字段；原 QuickTime 端序扩展转为 pcmC。
        output.putShort(start + SOUND_VERSION_OFFSET, 0.toShort())
        output.putShort(start + SOUND_SAMPLE_SIZE_OFFSET, entry.bits.toShort())
        output.putInt(PCM_CONFIG_SIZE).putInt(Mp4Box.TYPE_pcmC).putInt(0)
        output.put(entry.endian.toByte()).put(entry.bits.toByte())
        copiedUntil = entry.offset + entry.originalSize
    }
    output.put(source, copiedUntil, limit() - copiedUntil)
    output.putInt(0, output.position())
    return output.array()
}

private fun ByteBuffer.readPcmEntry(offset: Int, size: Int): PcmEntry? {
    val type = getInt(offset + 4)
    val bits = when (type) {
        TYPE_IN24 -> 24
        TYPE_IN32, TYPE_FL32 -> 32
        TYPE_FL64 -> 64
        else -> return null
    }
    if (size < SOUND_DESCRIPTION_SIZE) return null
    val headerSize = when (getShort(offset + SOUND_VERSION_OFFSET).toInt()) {
        0 -> SOUND_DESCRIPTION_SIZE
        1 -> SOUND_DESCRIPTION_SIZE + SOUND_VERSION_ONE_EXTRA_SIZE
        else -> return null
    }
    if (size < headerSize) return null

    val childStart = offset + headerSize
    val end = offset + size
    val endianBox = findBox(TYPE_ENDA, childStart, end)
        ?: findBox(Mp4Box.TYPE_wave, childStart, end)?.let { wave ->
            findBox(TYPE_ENDA, wave + Mp4Box.HEADER_SIZE, wave + getInt(wave))
        }
    val endian = if (endianBox == null) {
        0
    } else {
        if (getInt(endianBox) < ENDIAN_BOX_SIZE) return null
        getShort(endianBox + Mp4Box.HEADER_SIZE).toInt()
    }
    if (endian !in 0..1) return null

    val pcmType = if (type == TYPE_FL32 || type == TYPE_FL64) Mp4Box.TYPE_fpcm else Mp4Box.TYPE_ipcm
    return PcmEntry(offset, size, pcmType, bits, endian)
}

private fun ByteBuffer.findBox(type: Int, start: Int, end: Int): Int? {
    var offset = start
    while (offset <= end - Mp4Box.HEADER_SIZE) {
        val size = getInt(offset)
        if (size < Mp4Box.HEADER_SIZE || size > end - offset) return null
        if (getInt(offset + 4) == type) return offset
        offset += size
    }
    return null
}

private data class PcmEntry(
    val offset: Int,
    val originalSize: Int,
    val type: Int,
    val bits: Int,
    val endian: Int,
)

private const val STSD_HEADER_SIZE = 16
private const val SOUND_DESCRIPTION_SIZE = 36
private const val SOUND_VERSION_OFFSET = 16
private const val SOUND_SAMPLE_SIZE_OFFSET = 26
private const val SOUND_VERSION_ONE_EXTRA_SIZE = 16
private const val PCM_CONFIG_SIZE = 14
private const val PCM_ENTRY_SIZE = SOUND_DESCRIPTION_SIZE + PCM_CONFIG_SIZE
private const val ENDIAN_BOX_SIZE = 10
private const val TYPE_IN24 = 0x696E3234
private const val TYPE_IN32 = 0x696E3332
private const val TYPE_FL32 = 0x666C3332
private const val TYPE_FL64 = 0x666C3634
private const val TYPE_ENDA = 0x656E6461
