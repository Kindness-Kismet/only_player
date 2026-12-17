package one.only.player.feature.player.service.effects

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import one.only.player.core.model.DecoderPriority

// 仅非杜比视界的平台解码视频接入 Media3 效果管线；杜比视界与软件扩展解码器保持原生直出。
internal fun shouldApplyVideoEffects(
    decoderPriority: DecoderPriority,
    format: Format? = null,
    decoderName: String? = null,
): Boolean = decoderPriority != DecoderPriority.PREFER_APP &&
    format?.isDolbyVisionVideoFormat() != true &&
    !decoderName.isSoftwareExtensionVideoDecoder()

private fun String?.isSoftwareExtensionVideoDecoder(): Boolean {
    val name = this ?: return false
    return name.startsWith("ffmpeg", ignoreCase = true) ||
        name.startsWith("WindowsMedia", ignoreCase = true)
}

internal fun Format.isDolbyVisionVideoFormat(): Boolean = sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION ||
    MimeTypes.getVideoMediaMimeType(codecs) == MimeTypes.VIDEO_DOLBY_VISION
