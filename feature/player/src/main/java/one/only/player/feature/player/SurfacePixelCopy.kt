package one.only.player.feature.player

import android.graphics.Bitmap
import android.graphics.ColorSpace
import androidx.media3.common.C
import androidx.media3.session.MediaController
import kotlinx.coroutines.CancellationException
import one.only.player.core.common.Logger
import one.only.player.feature.player.service.VideoFormatInfo
import one.only.player.feature.player.service.getVideoFormatInfo

private const val TAG = "SurfacePixelCopy"

internal suspend fun MediaController?.shouldUseBt709ForSurfacePixelCopy(): Boolean {
    val controller = this ?: return false
    return try {
        controller.getVideoFormatInfo().shouldUseBt709ForSurfacePixelCopy()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Logger.error(TAG, "Failed to query video format for surface PixelCopy", exception)
        false
    }
}

internal fun VideoFormatInfo?.shouldUseBt709ForSurfacePixelCopy(): Boolean {
    if (this == null || !isDirectMediaCodecOutput || isHdr) return false
    return colorTransfer == C.COLOR_TRANSFER_SDR || colorTransfer == C.INDEX_UNSET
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
