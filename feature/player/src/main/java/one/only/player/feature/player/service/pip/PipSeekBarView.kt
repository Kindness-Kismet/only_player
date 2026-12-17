package one.only.player.feature.player.service.pip

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.roundToInt

// 画中画接缝式可拖拽进度条，触控热区高于视觉轨道，便于小窗单手拖拽。
internal class PipSeekBarView(
    context: Context,
) : View(context) {
    var onScrubStart: (() -> Unit)? = null
    var onScrubChange: ((positionMs: Long) -> Unit)? = null
    var onScrubEnd: ((positionMs: Long) -> Unit)? = null

    private var trackColor = 0x29FFFFFF
    private var fillStartColor = 0xFF38BDF8.toInt()
    private var fillEndColor = 0xFF818CF8.toInt()
    private var thumbColor = 0xFFFFFFFF.toInt()
    private var thumbRingColor = 0x40000000

    private var durationMs = 0L
    private var positionMs = 0L
    private var isDragging = false

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val trackRect = RectF()
    private val fillRect = RectF()
    private var cachedGradientWidth = -1

    fun applyColors(
        trackColor: Int,
        fillStartColor: Int,
        fillEndColor: Int,
        thumbColor: Int,
        thumbRingColor: Int,
    ) {
        this.trackColor = trackColor
        this.fillStartColor = fillStartColor
        this.fillEndColor = fillEndColor
        this.thumbColor = thumbColor
        this.thumbRingColor = thumbRingColor
        cachedGradientWidth = -1
        invalidate()
    }

    fun updateProgress(
        positionMs: Long,
        durationMs: Long,
    ) {
        if (isDragging) return
        val safeDuration = durationMs.coerceAtLeast(0L)
        val safePosition = if (safeDuration > 0L) {
            positionMs.coerceIn(0L, safeDuration)
        } else {
            0L
        }
        if (this.positionMs == safePosition && this.durationMs == safeDuration) return
        this.durationMs = safeDuration
        this.positionMs = safePosition
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (durationMs <= 0L) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isDragging = true
                onScrubStart?.invoke()
                updatePositionFromX(event.x)
                onScrubChange?.invoke(positionMs)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isDragging) return false
                updatePositionFromX(event.x)
                onScrubChange?.invoke(positionMs)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!isDragging) return false
                updatePositionFromX(event.x)
                isDragging = false
                onScrubEnd?.invoke(positionMs)
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                if (!isDragging) return false
                isDragging = false
                onScrubEnd?.invoke(positionMs)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val totalWidth = width.toFloat()
        if (totalWidth <= 0f) return

        val centerY = height / 2f
        val trackHeight = dp(if (isDragging) 5.5f else 4f)
        val halfTrack = trackHeight / 2f
        val thumbRadius = dp(if (isDragging) 6.5f else 5f)
        val horizontalInset = thumbRadius + dp(1f)
        val usableWidth = (totalWidth - horizontalInset * 2f).coerceAtLeast(1f)
        val fraction = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val fillRight = horizontalInset + usableWidth * fraction

        trackPaint.color = trackColor
        trackRect.set(horizontalInset, centerY - halfTrack, totalWidth - horizontalInset, centerY + halfTrack)
        canvas.drawRoundRect(trackRect, halfTrack, halfTrack, trackPaint)

        if (cachedGradientWidth != width) {
            fillPaint.shader = LinearGradient(
                horizontalInset,
                0f,
                totalWidth - horizontalInset,
                0f,
                fillStartColor,
                fillEndColor,
                Shader.TileMode.CLAMP,
            )
            cachedGradientWidth = width
        }
        fillRect.set(horizontalInset, centerY - halfTrack, fillRight.coerceAtLeast(horizontalInset), centerY + halfTrack)
        canvas.drawRoundRect(fillRect, halfTrack, halfTrack, fillPaint)

        thumbRingPaint.color = thumbRingColor
        thumbRingPaint.strokeWidth = dp(1.5f)
        thumbPaint.color = thumbColor
        canvas.drawCircle(fillRight, centerY, thumbRadius, thumbPaint)
        canvas.drawCircle(fillRight, centerY, thumbRadius, thumbRingPaint)
    }

    private fun updatePositionFromX(rawX: Float) {
        val totalWidth = width.toFloat()
        if (totalWidth <= 0f || durationMs <= 0L) return
        val inset = dp(6.5f)
        val usableWidth = (totalWidth - inset * 2f).coerceAtLeast(1f)
        val fraction = ((rawX - inset) / usableWidth).coerceIn(0f, 1f)
        positionMs = (durationMs * fraction).roundToInt().toLong().coerceIn(0L, durationMs)
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
