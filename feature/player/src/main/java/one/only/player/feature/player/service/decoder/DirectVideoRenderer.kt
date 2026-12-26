package one.only.player.feature.player.service.decoder

import android.media.MediaFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import one.only.player.core.common.Logger
import one.only.player.feature.player.service.effects.isDolbyVisionVideoFormat

@OptIn(UnstableApi::class)
internal class DirectVideoRenderer(
    builder: Builder,
    private val shouldUseVideoEffects: () -> Boolean,
) : MediaCodecVideoRenderer(builder) {

    @Volatile
    var isDirectOutputActive: Boolean = false
        private set

    @Volatile
    var outputColorTransfer: Int = Format.NO_VALUE
        private set

    override fun getName(): String = "DirectVideoRenderer"

    override fun onEnabled(
        joining: Boolean,
        mayRenderStartOfStream: Boolean,
    ) {
        outputColorTransfer = Format.NO_VALUE
        super.onEnabled(joining, mayRenderStartOfStream)
        isDirectOutputActive = true
        Logger.info(name, "Video output path=direct")
    }

    override fun onDisabled() {
        try {
            super.onDisabled()
        } finally {
            isDirectOutputActive = false
            outputColorTransfer = Format.NO_VALUE
        }
    }

    override fun releaseCodec() {
        try {
            super.releaseCodec()
        } finally {
            outputColorTransfer = Format.NO_VALUE
        }
    }

    override fun onOutputFormatChanged(
        format: Format,
        outputMediaFormat: MediaFormat?,
    ) {
        super.onOutputFormatChanged(format, outputMediaFormat)
        // 记录 MediaCodec 实际输出的 transfer，容器缺失色彩标签时 Surface 色彩空间仍按实测值处理
        outputColorTransfer = outputMediaFormat?.getInteger(
            MediaFormat.KEY_COLOR_TRANSFER,
            Format.NO_VALUE,
        ) ?: Format.NO_VALUE
    }

    override fun supportsFormat(
        mediaCodecSelector: MediaCodecSelector,
        format: Format,
    ): Int {
        if (shouldUseVideoEffects() && !format.isDolbyVisionVideoFormat()) {
            return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_TYPE)
        }
        return super.supportsFormat(mediaCodecSelector, format)
    }

    override fun handleMessage(
        messageType: Int,
        message: Any?,
    ) {
        // 原生输出只接收原始帧，空列表也会创建中间 Surface。
        if (messageType == MSG_SET_VIDEO_EFFECTS) return
        super.handleMessage(messageType, message)
    }
}
