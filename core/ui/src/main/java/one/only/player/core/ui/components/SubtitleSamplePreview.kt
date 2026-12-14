package one.only.player.core.ui.components

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import android.view.accessibility.CaptioningManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import one.only.player.core.model.Font
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleColor
import one.only.player.core.model.SubtitleEdgeStyle
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole

@Composable
fun SubtitleSamplePreview(
    preferences: PlayerPreferences,
    typeface: Typeface?,
    modifier: Modifier = Modifier,
) {
    val text = stringResource(R.string.subtitle_sample_text)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF52646C))
            .testTag("preview_subtitle_sample"),
    ) {
        AppText(
            modifier = Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp),
            text = stringResource(R.string.subtitle_sample_preview),
            color = Color.White.copy(alpha = 0.7f),
            role = AppTextRole.FOOTNOTE1,
        )
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(82.dp),
            factory = { context -> SubtitleSampleView(context) },
            update = { it.update(preferences, typeface, text) },
        )
    }
}

private class SubtitleSampleView(context: android.content.Context) : View(context) {
    private val captioningManager = context.getSystemService(android.content.Context.CAPTIONING_SERVICE) as CaptioningManager
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private var preferences = PlayerPreferences()
    private var selectedTypeface: Typeface? = null
    private var sampleText = ""
    private var cachedTypeface: Typeface = Typeface.DEFAULT
    private var measuredHalfTextWidth = 0f

    fun update(
        preferences: PlayerPreferences,
        typeface: Typeface?,
        text: String,
    ) {
        this.preferences = preferences
        selectedTypeface = typeface
        sampleText = text
        cachedTypeface = if (preferences.shouldUseSystemCaptionStyle) {
            captioningManager.userStyle.typeface ?: Typeface.DEFAULT
        } else {
            Typeface.create(
                typeface ?: when (preferences.subtitleFont) {
                    Font.DEFAULT -> Typeface.DEFAULT
                    Font.SANS_SERIF -> Typeface.SANS_SERIF
                    Font.SERIF -> Typeface.SERIF
                    Font.MONOSPACE -> Typeface.MONOSPACE
                },
                if (preferences.shouldUseBoldSubtitleText) Typeface.BOLD else Typeface.NORMAL,
            )
        }
        paint.typeface = cachedTypeface
        paint.textSize = preferences.subtitleTextSize * resources.displayMetrics.scaledDensity
        measuredHalfTextWidth = paint.measureText(sampleText) / 2f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val useSystem = preferences.shouldUseSystemCaptionStyle
        val systemStyle = if (useSystem) captioningManager.userStyle else null
        paint.typeface = cachedTypeface
        paint.style = Paint.Style.FILL
        val x = width / 2f
        val y = height * 0.65f - (paint.ascent() + paint.descent()) / 2
        val background = if (useSystem) {
            systemStyle?.backgroundColor ?: android.graphics.Color.TRANSPARENT
        } else if (preferences.shouldShowSubtitleBackground) {
            android.graphics.Color.BLACK
        } else {
            android.graphics.Color.TRANSPARENT
        }
        paint.color = background
        canvas.drawRect(
            x - measuredHalfTextWidth - 4f,
            y + paint.ascent(),
            x + measuredHalfTextWidth + 4f,
            y + paint.descent(),
            paint,
        )
        val edgeStyle = preferences.subtitleEdgeStyle
        val hasOutline = !useSystem && (edgeStyle == SubtitleEdgeStyle.OUTLINE || edgeStyle == SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW)
        val hasShadow = !useSystem && (edgeStyle == SubtitleEdgeStyle.DROP_SHADOW || edgeStyle == SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW)
        paint.clearShadowLayer()
        if (hasShadow) paint.setShadowLayer(preferences.subtitleShadowStrength, 0f, 2f, android.graphics.Color.BLACK)
        if (hasOutline) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = preferences.subtitleOutlineThickness
            paint.color = android.graphics.Color.BLACK
            canvas.drawText(sampleText, x, y, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = if (useSystem) {
            systemStyle?.foregroundColor ?: android.graphics.Color.WHITE
        } else {
            when (preferences.subtitleColor) {
                SubtitleColor.WHITE -> android.graphics.Color.WHITE
                SubtitleColor.YELLOW -> android.graphics.Color.YELLOW
                SubtitleColor.CYAN -> android.graphics.Color.CYAN
                SubtitleColor.GREEN -> android.graphics.Color.GREEN
            }
        }
        canvas.drawText(sampleText, x, y, paint)
    }
}
