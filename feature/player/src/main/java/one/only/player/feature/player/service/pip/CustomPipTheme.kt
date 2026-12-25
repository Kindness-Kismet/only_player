package one.only.player.feature.player.service.pip

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable

internal data class CustomPipTheme(
    val isDark: Boolean,
    val videoBackground: Int,
    val dockBackground: Int,
    val shutterBackground: Int,
    val islandBackground: Int,
    val cardBorderColor: Int,
    val islandBorderColor: Int,
    val videoCardBorderColor: Int,
    val hudCollapsedBorderColor: Int,
    val hudExpandedBorderColor: Int,
    val iconColor: Int,
    val mutedTextColor: Int,
    val titleTextColor: Int,
    val accentColor: Int,
    val dockPlayFillColor: Int,
    val dockPlayIconColor: Int,
    val islandPlayFillColor: Int,
    val islandPlayIconColor: Int,
    val trackColor: Int,
    val fillColor: Int,
    val thumbColor: Int,
    val thumbRingColor: Int,
    val passiveTrackColor: Int,
    val passiveFillColor: Int,
) {
    companion object {
        // 视频层上浮动的深色通透玻璃按钮色板，深浅主题下均保持高对比。
        const val GLASS_SMALL_FILL = 0xAD181A20.toInt()
        const val GLASS_LARGE_FILL = 0xCC181A20.toInt()
        const val GLASS_BORDER = 0x26FFFFFF
        const val GLASS_CC_ACTIVE_BORDER = 0x73B0BDE3
        const val GLASS_ICON = 0xFFF4F6FB.toInt()
        const val GLASS_ACCENT = 0xFFB0BDE3.toInt()
        const val HUD_TRACK_COLOR = 0x47FFFFFF
        const val HUD_FILL_COLOR = 0xFFFFFFFF.toInt()
        const val HUD_THUMB_COLOR = 0xFFFFFFFF.toInt()
        const val HUD_THUMB_RING_COLOR = 0x66000000

        private const val VIDEO_BG = 0xFF0C0E13.toInt()

        fun resolve(isDarkTheme: Boolean): CustomPipTheme = if (isDarkTheme) {
            CustomPipTheme(
                isDark = true,
                videoBackground = VIDEO_BG,
                dockBackground = 0xFF1B1C20.toInt(),
                shutterBackground = 0xFF181A1F.toInt(),
                islandBackground = 0xFF1B1C20.toInt(),
                cardBorderColor = 0x1AFFFFFF,
                islandBorderColor = 0x24FFFFFF,
                videoCardBorderColor = 0x1FFFFFFF,
                hudCollapsedBorderColor = 0x21FFFFFF,
                hudExpandedBorderColor = 0x57B0BDE3,
                iconColor = 0xFFEEF1F7.toInt(),
                mutedTextColor = 0xFF8E96A8.toInt(),
                titleTextColor = 0xFFE2E6F0.toInt(),
                accentColor = 0xFFB0BDE3.toInt(),
                dockPlayFillColor = 0x2EB0BDE3,
                dockPlayIconColor = 0xFFDCE4FB.toInt(),
                islandPlayFillColor = 0xFFB0BDE3.toInt(),
                islandPlayIconColor = 0xFF101218.toInt(),
                trackColor = 0x24FFFFFF,
                fillColor = 0xFFB0BDE3.toInt(),
                thumbColor = 0xFFFFFFFF.toInt(),
                thumbRingColor = 0x66000000,
                passiveTrackColor = 0x29FFFFFF,
                passiveFillColor = 0xFFB0BDE3.toInt(),
            )
        } else {
            CustomPipTheme(
                isDark = false,
                videoBackground = VIDEO_BG,
                dockBackground = 0xFFFFFFFF.toInt(),
                shutterBackground = 0xFFFFFFFF.toInt(),
                islandBackground = 0xFFFFFFFF.toInt(),
                cardBorderColor = 0x140F172A,
                islandBorderColor = 0x1C0F172A,
                videoCardBorderColor = 0x1FFFFFFF,
                hudCollapsedBorderColor = 0x21FFFFFF,
                hudExpandedBorderColor = 0x57B0BDE3,
                iconColor = 0xFF1D1D1F.toInt(),
                mutedTextColor = 0xFF64748B.toInt(),
                titleTextColor = 0xFF1D1D1F.toInt(),
                accentColor = 0xFF3482FF.toInt(),
                dockPlayFillColor = 0x1F3482FF,
                dockPlayIconColor = 0xFF3482FF.toInt(),
                islandPlayFillColor = 0xFF3482FF.toInt(),
                islandPlayIconColor = 0xFFFFFFFF.toInt(),
                trackColor = 0x1F0F172A,
                fillColor = 0xFF3482FF.toInt(),
                thumbColor = 0xFF3482FF.toInt(),
                thumbRingColor = 0xFFFFFFFF.toInt(),
                passiveTrackColor = 0x29FFFFFF,
                passiveFillColor = 0xFFB0BDE3.toInt(),
            )
        }
    }
}

internal fun roundedSurfaceDrawable(
    fillColor: Int,
    cornerRadiusPx: Float,
    strokeColor: Int = Color.TRANSPARENT,
    strokeWidthPx: Int = 0,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    setColor(fillColor)
    cornerRadius = cornerRadiusPx
    if (strokeColor != Color.TRANSPARENT && strokeWidthPx > 0) {
        setStroke(strokeWidthPx, strokeColor)
    }
}

internal fun ovalSurfaceDrawable(
    fillColor: Int,
    strokeColor: Int = Color.TRANSPARENT,
    strokeWidthPx: Int = 0,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(fillColor)
    if (strokeColor != Color.TRANSPARENT && strokeWidthPx > 0) {
        setStroke(strokeWidthPx, strokeColor)
    }
}

internal fun glassButtonDrawable(
    isLarge: Boolean,
    isAccentActive: Boolean,
    strokeWidthPx: Int,
): GradientDrawable = ovalSurfaceDrawable(
    fillColor = if (isLarge) CustomPipTheme.GLASS_LARGE_FILL else CustomPipTheme.GLASS_SMALL_FILL,
    strokeColor = if (isAccentActive) CustomPipTheme.GLASS_CC_ACTIVE_BORDER else CustomPipTheme.GLASS_BORDER,
    strokeWidthPx = strokeWidthPx.coerceAtLeast(1),
)

// 方案 B 专属四段渐变暗角遮罩，保留画面中部通透度并提升顶底控件对比度。
internal class PipHudScrimDrawable : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedHeight = -1

    override fun draw(canvas: Canvas) {
        val height = bounds.height()
        if (height <= 0 || bounds.width() <= 0) return
        if (cachedHeight != height) {
            paint.shader = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                intArrayOf(
                    0x940A0C10.toInt(),
                    0x240A0C10,
                    0x240A0C10,
                    0xB80A0C10.toInt(),
                ),
                floatArrayOf(0f, 0.38f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
            cachedHeight = height
        }
        canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
