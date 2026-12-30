package one.only.player.feature.player.service.decoder

import android.view.Surface
import androidx.annotation.Keep
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import one.only.player.core.common.Logger

@OptIn(UnstableApi::class)
internal class ColorManagedSoftwareVideoRenderer(
    renderer: Renderer,
) : ForwardingRenderer(renderer) {
    private var surface: Surface? = null
    private var colorTransfer: Int? = null
    private var frameMetadataListener: VideoFrameMetadataListener? = null
    private val colorMetadataListener = VideoFrameMetadataListener { presentationTimeUs, releaseTimeNs, format, mediaFormat ->
        applyColorTransfer(format.colorInfo?.colorTransfer ?: C.COLOR_TRANSFER_SDR)
        frameMetadataListener?.onVideoFrameAboutToBeRendered(presentationTimeUs, releaseTimeNs, format, mediaFormat)
    }

    init {
        super.handleMessage(Renderer.MSG_SET_VIDEO_FRAME_METADATA_LISTENER, colorMetadataListener)
    }

    override fun handleMessage(messageType: Int, message: Any?) {
        when (messageType) {
            Renderer.MSG_SET_VIDEO_OUTPUT -> {
                surface = message as? Surface
                colorTransfer = null
            }
            Renderer.MSG_SET_VIDEO_FRAME_METADATA_LISTENER -> {
                frameMetadataListener = message as? VideoFrameMetadataListener
                return
            }
        }
        super.handleMessage(messageType, message)
    }

    private fun applyColorTransfer(transfer: Int) {
        val outputSurface = surface?.takeIf { it.isValid } ?: return
        if (transfer == colorTransfer) return
        colorTransfer = transfer
        // Nextlib 0.19 输出保留源传递函数的 RGBA_8888，需要在首帧提交前标注 Surface 数据空间。
        val result = SurfaceColorSpace.setColorTransfer(outputSurface, transfer)
        if (result != 0) {
            Logger.error("SoftwareVideoRenderer", "Failed to set surface color transfer: transfer=$transfer result=$result")
        }
    }
}

@Keep
internal object SurfaceColorSpace {
    init {
        System.loadLibrary("onlyplayer_surface")
    }

    external fun setColorTransfer(surface: Surface, colorTransfer: Int): Int
}
