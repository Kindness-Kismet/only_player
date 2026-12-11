package one.only.player.feature.player.service.decoder.windows

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.ParcelFileDescriptor

object WindowsMediaThumbnails {

    fun readFrame(
        descriptor: ParcelFileDescriptor,
        startOffset: Long,
        length: Long,
        timeMs: Long,
        fraction: Float,
        maxSize: Int,
    ): Bitmap? {
        val size = if (length >= 0) length else descriptor.statSize - startOffset
        if (size <= 0) return null
        val pixels = WindowsMediaNative.thumbnailPixels(descriptor.fd, startOffset, size, timeMs, fraction, maxSize)
            ?: return null
        val width = pixels[0]
        val height = pixels[1]
        val bitmap = Bitmap.createBitmap(pixels, 3, width, width, height, Bitmap.Config.ARGB_8888)
        val rotation = pixels[2]
        if (rotation == 0) return bitmap

        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, width, height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }
}
