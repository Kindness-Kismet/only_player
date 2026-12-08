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
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
        MiuixText(
            modifier = Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp),
            text = stringResource(R.string.subtitle_sample_preview),
            color = Color.White.copy(alpha = 0.7f),
            style = MiuixTheme.textStyles.footnote1,
        )
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(82.dp),
            factory = { context -> SubtitleSampleView(context) },
            update = { it.update(preferences, typeface, text) },
        )
    }
}

private class SubtitleSampleView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var preferences = PlayerPreferences()
    private var selectedTypeface: Typeface? = null
    private var sampleText = ""

    fun update(
        preferences: PlayerPreferences,
        typeface: Typeface?,
        text: String,
    ) {
        this.preferences = preferences
        selectedTypeface = typeface
        sampleText = text
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val system = (context.getSystemService(android.content.Context.CAPTIONING_SERVICE) as CaptioningManager).userStyle
        val useSystem = preferences.shouldUseSystemCaptionStyle
        paint.typeface = if (useSystem) {
            system.typeface ?: Typeface.DEFAULT
        } else {
            Typeface.create(
                selectedTypeface ?: when (preferences.subtitleFont) {
                    Font.DEFAULT -> Typeface.DEFAULT
                    Font.SANS_SERIF -> Typeface.SANS_SERIF
                    Font.SERIF -> Typeface.SERIF
                    Font.MONOSPACE -> Typeface.MONOSPACE
                },
                if (preferences.shouldUseBoldSubtitleText) Typeface.BOLD else Typeface.NORMAL,
            )
        }
        paint.textSize = preferences.subtitleTextSize * resources.displayMetrics.scaledDensity
        paint.textAlign = Paint.Align.CENTER
        paint.style = Paint.Style.FILL
        val x = width / 2f
        val y = height * 0.65f - (paint.ascent() + paint.descent()) / 2
        val background = if (useSystem) {
            system.backgroundColor
        } else if (preferences.shouldShowSubtitleBackground) {
            android.graphics.Color.BLACK
        } else {
            android.graphics.Color.TRANSPARENT
        }
        paint.color = background
        canvas.drawRect(x - paint.measureText(sampleText) / 2 - 4, y + paint.ascent(), x + paint.measureText(sampleText) / 2 + 4, y + paint.descent(), paint)
        val hasOutline = !useSystem && preferences.subtitleEdgeStyle in setOf(SubtitleEdgeStyle.OUTLINE, SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW)
        val hasShadow = !useSystem && preferences.subtitleEdgeStyle in setOf(SubtitleEdgeStyle.DROP_SHADOW, SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW)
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
            system.foregroundColor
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
