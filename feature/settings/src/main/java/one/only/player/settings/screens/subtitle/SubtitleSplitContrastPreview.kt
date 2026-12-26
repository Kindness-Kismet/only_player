package one.only.player.settings.screens.subtitle

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.accessibility.CaptioningManager
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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

private val SplitPreviewShape = RoundedCornerShape(18.dp)
private val SplitDarkStart = Color(0xFF10141A)
private val SplitDarkEnd = Color(0xFF171D26)
private val SplitBrightStart = Color(0xFFD7DDE4)
private val SplitBrightEnd = Color(0xFFEEF2F6)
private val SplitDarkLabelColor = Color.White.copy(alpha = 0.58f)
private val SplitBrightLabelColor = Color(0xFF0F172A).copy(alpha = 0.58f)
private const val SPLIT_TOP_FRACTION = 0.54f
private const val SPLIT_BOTTOM_FRACTION = 0.46f

// 设置页专用的紧凑明暗斜切对比预览，与播放器浮窗面板相互独立。
@Composable
internal fun SubtitleSplitContrastPreview(
    preferences: PlayerPreferences,
    typeface: Typeface?,
    modifier: Modifier = Modifier,
) {
    val text = stringResource(R.string.subtitle_sample_text)
    val previewHeight = (104 + ((preferences.subtitleTextSize - 16f).coerceIn(0f, 24f) * 1.15f)).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(previewHeight)
            .clip(SplitPreviewShape)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(SplitDarkStart, SplitDarkEnd),
                    ),
                )
                val brightPath = Path().apply {
                    moveTo(size.width * SPLIT_TOP_FRACTION, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(size.width * SPLIT_BOTTOM_FRACTION, size.height)
                    close()
                }
                drawPath(
                    path = brightPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(SplitBrightStart, SplitBrightEnd),
                    ),
                )
            }
            .border(
                width = 1.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.22f),
                shape = SplitPreviewShape,
            )
            .testTag("preview_subtitle_sample"),
    ) {
        MiuixText(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 8.dp),
            text = stringResource(R.string.subtitle_preview_dark_scene),
            color = SplitDarkLabelColor,
            style = MiuixTheme.textStyles.footnote1,
        )
        MiuixText(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 12.dp, top = 8.dp),
            text = stringResource(R.string.subtitle_preview_bright_scene),
            color = SplitBrightLabelColor,
            style = MiuixTheme.textStyles.footnote1,
        )
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = ::SubtitleSplitSampleView,
            update = { it.update(preferences, typeface, text) },
        )
    }
}

private class SubtitleSplitSampleView(context: Context) : View(context) {
    private val captioningManager = context.getSystemService(Context.CAPTIONING_SERVICE) as CaptioningManager
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val backgroundRect = RectF()
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private var preferences = PlayerPreferences()
    private var sampleText = ""
    private var cachedTypeface: Typeface = Typeface.DEFAULT

    fun update(
        preferences: PlayerPreferences,
        typeface: Typeface?,
        text: String,
    ) {
        this.preferences = preferences
        sampleText = text
        cachedTypeface = if (preferences.shouldUseSystemCaptionStyle) {
            captioningManager.userStyle.typeface ?: Typeface.DEFAULT
        } else {
            val baseTypeface = typeface ?: when (preferences.subtitleFont) {
                Font.DEFAULT -> Typeface.DEFAULT
                Font.SANS_SERIF -> Typeface.SANS_SERIF
                Font.SERIF -> Typeface.SERIF
                Font.MONOSPACE -> Typeface.MONOSPACE
            }
            val style = if (preferences.shouldUseBoldSubtitleText) Typeface.BOLD else Typeface.NORMAL
            Typeface.create(baseTypeface, style)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || sampleText.isEmpty()) return

        val useSystem = preferences.shouldUseSystemCaptionStyle
        val systemStyle = if (useSystem) captioningManager.userStyle else null
        paint.typeface = cachedTypeface

        // 字号过大时按可用宽度等比缩小，预览文字保持完整显示。
        val baseTextSize = preferences.subtitleTextSize * scaledDensity
        paint.textSize = baseTextSize
        val horizontalPadding = 32f * density
        val maxTextWidth = (width - horizontalPadding).coerceAtLeast(1f)
        val rawTextWidth = paint.measureText(sampleText)
        val fitScale = if (rawTextWidth > maxTextWidth) maxTextWidth / rawTextWidth else 1f
        paint.textSize = baseTextSize * fitScale

        val halfTextWidth = (rawTextWidth * fitScale) / 2f
        val x = width / 2f
        val y = height * 0.56f - (paint.ascent() + paint.descent()) / 2f

        val backgroundColor = when {
            useSystem -> systemStyle?.backgroundColor ?: android.graphics.Color.TRANSPARENT
            preferences.shouldShowSubtitleBackground -> android.graphics.Color.BLACK
            else -> android.graphics.Color.TRANSPARENT
        }
        if (backgroundColor != android.graphics.Color.TRANSPARENT) {
            val bgPadX = 6f * density
            val bgPadY = 2f * density
            val cornerRadius = 4f * density
            backgroundRect.set(
                x - halfTextWidth - bgPadX,
                y + paint.ascent() - bgPadY,
                x + halfTextWidth + bgPadX,
                y + paint.descent() + bgPadY,
            )
            paint.clearShadowLayer()
            paint.style = Paint.Style.FILL
            paint.color = backgroundColor
            canvas.drawRoundRect(backgroundRect, cornerRadius, cornerRadius, paint)
        }

        val edgeStyle = preferences.subtitleEdgeStyle
        val hasOutline = !useSystem &&
            (
                edgeStyle == SubtitleEdgeStyle.OUTLINE ||
                    edgeStyle == SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW
                )
        val hasShadow = !useSystem &&
            (
                edgeStyle == SubtitleEdgeStyle.DROP_SHADOW ||
                    edgeStyle == SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW
                )
        paint.clearShadowLayer()
        if (hasShadow) {
            paint.setShadowLayer(
                preferences.subtitleShadowStrength * fitScale,
                0f,
                2f * fitScale,
                android.graphics.Color.BLACK,
            )
        }
        if (hasOutline) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = preferences.subtitleOutlineThickness * fitScale
            paint.strokeJoin = Paint.Join.ROUND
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
