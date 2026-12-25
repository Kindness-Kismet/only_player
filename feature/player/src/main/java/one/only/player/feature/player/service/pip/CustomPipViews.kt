package one.only.player.feature.player.service.pip

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import kotlin.math.roundToInt

// 支持动画裁切区与 1dp 描边同步更新的圆角画中画卡片容器，避免动画期触发布局重排。
internal class PipClipCardLayout(
    context: Context,
) : FrameLayout(context) {
    private var clipLeft = 0
    private var clipTop = 0
    private var clipRight = -1
    private var clipBottom = -1
    private var cornerRadiusPx = 0f
    private var borderColor = Color.TRANSPARENT
    private var borderWidthPx = 1f
    private val borderRect = RectF()
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    init {
        clipToOutline = true
        elevation = 0f
        translationZ = 0f
        outlineAmbientShadowColor = Color.TRANSPARENT
        outlineSpotShadowColor = Color.TRANSPARENT
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(
                view: View,
                outline: Outline,
            ) {
                val left = effectiveLeft()
                val top = effectiveTop()
                val right = effectiveRight(view)
                val bottom = effectiveBottom(view)
                if (right <= left || bottom <= top) {
                    outline.setEmpty()
                    return
                }
                outline.setRoundRect(left, top, right, bottom, cornerRadiusPx)
            }
        }
    }

    fun configureAppearance(
        cornerRadiusPx: Float,
        borderColor: Int,
        borderWidthPx: Float,
    ) {
        this.cornerRadiusPx = cornerRadiusPx
        this.borderColor = borderColor
        this.borderWidthPx = borderWidthPx.coerceAtLeast(1f)
        borderPaint.color = borderColor
        borderPaint.strokeWidth = this.borderWidthPx
        invalidateOutline()
        invalidate()
    }

    fun updateBorderColor(borderColor: Int) {
        if (this.borderColor == borderColor) return
        this.borderColor = borderColor
        borderPaint.color = borderColor
        invalidate()
    }

    fun setAnimatedClip(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        cornerRadiusPx: Float = this.cornerRadiusPx,
    ) {
        clipLeft = left
        clipTop = top
        clipRight = right
        clipBottom = bottom
        this.cornerRadiusPx = cornerRadiusPx
        invalidateOutline()
        invalidate()
    }

    fun resetClipToFullBounds(cornerRadiusPx: Float = this.cornerRadiusPx) {
        clipLeft = 0
        clipTop = 0
        clipRight = -1
        clipBottom = -1
        this.cornerRadiusPx = cornerRadiusPx
        invalidateOutline()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (borderColor == Color.TRANSPARENT) return
        val left = effectiveLeft().toFloat()
        val top = effectiveTop().toFloat()
        val right = effectiveRight(this).toFloat()
        val bottom = effectiveBottom(this).toFloat()
        if (right <= left || bottom <= top) return
        val halfStroke = borderWidthPx / 2f
        borderRect.set(
            left + halfStroke,
            top + halfStroke,
            right - halfStroke,
            bottom - halfStroke,
        )
        val radius = (cornerRadiusPx - halfStroke).coerceAtLeast(0f)
        canvas.drawRoundRect(borderRect, radius, radius, borderPaint)
    }

    private fun effectiveLeft(): Int = if (clipRight < 0) 0 else clipLeft

    private fun effectiveTop(): Int = if (clipBottom < 0) 0 else clipTop

    private fun effectiveRight(view: View): Int = if (clipRight < 0) view.width else clipRight

    private fun effectiveBottom(view: View): Int = if (clipBottom < 0) view.height else clipBottom
}

// 方案 A 隐藏态底部 2.5dp 静默细进度轨，展开时平滑淡出。
internal class PipPassiveProgressView(
    context: Context,
) : View(context) {
    private var trackColor = 0x29FFFFFF
    private var fillColor = 0xFFB0BDE3.toInt()
    private var fraction = 0f
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun applyColors(
        trackColor: Int,
        fillColor: Int,
    ) {
        this.trackColor = trackColor
        this.fillColor = fillColor
        invalidate()
    }

    fun updateProgress(
        positionMs: Long,
        durationMs: Long,
    ) {
        val nextFraction = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        if (fraction == nextFraction) return
        fraction = nextFraction
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        trackPaint.color = trackColor
        canvas.drawRect(0f, 0f, w, h, trackPaint)
        fillPaint.color = fillColor
        val fillRight = (w * fraction).roundToInt().toFloat().coerceIn(0f, w)
        if (fillRight > 0f) {
            canvas.drawRect(0f, 0f, fillRight, h, fillPaint)
        }
    }
}
