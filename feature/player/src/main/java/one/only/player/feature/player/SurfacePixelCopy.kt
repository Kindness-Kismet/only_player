package one.only.player.feature.player

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.os.Build
import androidx.media3.common.C
import androidx.media3.session.MediaController
import kotlinx.coroutines.CancellationException
import one.only.player.core.common.Logger
import one.only.player.feature.player.service.VideoFormatInfo
import one.only.player.feature.player.service.getVideoFormatInfo

private const val TAG = "SurfacePixelCopy"

internal suspend fun MediaController?.shouldUseBt709ForSurfacePixelCopy(): Boolean = getSurfacePixelCopyVideoFormat().shouldUseBt709ForSurfacePixelCopy()

internal suspend fun MediaController?.getSurfacePixelCopyVideoFormat(): VideoFormatInfo? {
    val controller = this ?: return null
    return try {
        controller.getVideoFormatInfo()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Logger.error(TAG, "Failed to query video format for surface PixelCopy", exception)
        null
    }
}

internal fun VideoFormatInfo?.shouldUseBt709ForSurfacePixelCopy(): Boolean {
    if (this == null || !isDirectMediaCodecOutput || isHdr) return false
    return colorTransfer == C.COLOR_TRANSFER_SDR || colorTransfer == C.INDEX_UNSET
}

// Android 14 起支持 PQ/HLG 位图，PNG 编码器会保留 16 位像素和包含 HDR 传递函数的 ICC。
internal fun createHdrScreenshotBitmap(
    width: Int,
    height: Int,
    videoFormat: VideoFormatInfo?,
): Bitmap? {
    if (videoFormat?.isHdr != true || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
    val colorSpace = if (videoFormat.colorTransfer == C.COLOR_TRANSFER_HLG) {
        ColorSpace.Named.BT2020_HLG
    } else {
        ColorSpace.Named.BT2020_PQ
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.RGBA_F16, false, ColorSpace.get(colorSpace))
}

// MediaCodec 直出 SDR Surface 带 SMPTE_170M，PixelCopy 直拷 sRGB 会被抬亮；先按 BT.709 拷贝再标回 sRGB
internal fun createSurfacePixelCopyBitmap(
    width: Int,
    height: Int,
    shouldUseBt709ColorSpace: Boolean,
): Bitmap = if (shouldUseBt709ColorSpace) {
    Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888,
        true,
        ColorSpace.get(ColorSpace.Named.BT709),
    )
} else {
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
}

internal fun Bitmap.finalizeSurfacePixelCopyColorSpace(
    shouldUseBt709ColorSpace: Boolean,
) {
    if (shouldUseBt709ColorSpace) {
        setColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
    }
}
