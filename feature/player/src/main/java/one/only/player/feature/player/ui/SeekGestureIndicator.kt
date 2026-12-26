package one.only.player.feature.player.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.ui.panel.LocalPlayerBackdrop
import one.only.player.feature.player.ui.panel.playerFrostedPanelSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val BackwardAccentDark = Color(0xFFF3D299)
private val BackwardAccentLight = Color(0xFFD97706)
private val SeekIndicatorShape = RoundedCornerShape(22.dp)

@Composable
internal fun SeekGestureIndicator(
    seekAmountMs: Long,
    targetPositionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    val hasFrostedBackdrop = LocalPlayerBackdrop.current != null
    val direction = when {
        seekAmountMs > 0L -> 1
        seekAmountMs < 0L -> -1
        else -> 0
    }
    val accentColor = when {
        direction > 0 -> tokens.accentColor
        direction < 0 && tokens.isDarkTheme -> BackwardAccentDark
        direction < 0 -> BackwardAccentLight
        else -> tokens.secondaryContentColor
    }
    val badgeBackgroundColor = when {
        direction == 0 -> tokens.contentColor.copy(alpha = 0.08f)
        tokens.isDarkTheme -> accentColor.copy(alpha = 0.18f)
        else -> accentColor.copy(alpha = 0.14f)
    }
    val deltaText = formatSignedSeekDelta(seekAmountMs)
    val targetText = targetPositionMs.coerceAtLeast(0L).milliseconds.formatted()
    val durationText = durationMs.takeIf { it > 0L }?.milliseconds?.formatted()

    Row(
        modifier = modifier
            .then(
                if (hasFrostedBackdrop) {
                    Modifier
                } else {
                    Modifier.shadow(elevation = 10.dp, shape = SeekIndicatorShape, clip = false)
                },
            )
            .playerFrostedPanelSurface(tokens = tokens, shape = SeekIndicatorShape)
            .padding(start = 12.dp, top = 10.dp, end = 16.dp, bottom = 10.dp)
            .testTag("seek_gesture_indicator"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(badgeBackgroundColor),
            contentAlignment = Alignment.Center,
        ) {
            SeekDirectionGlyph(
                direction = direction,
                color = accentColor,
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            MiuixText(
                text = targetText,
                modifier = Modifier.testTag("seek_gesture_target_time"),
                style = MiuixTheme.textStyles.headline2.copy(
                    fontSize = 20.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = tokens.contentColor,
                maxLines = 1,
                softWrap = false,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixText(
                    text = deltaText,
                    modifier = Modifier.testTag("seek_gesture_delta_time"),
                    style = MiuixTheme.textStyles.footnote1.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false,
                )
                if (durationText != null) {
                    MiuixText(
                        text = "· $durationText",
                        modifier = Modifier.testTag("seek_gesture_duration_time"),
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = tokens.secondaryContentColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekDirectionGlyph(
    direction: Int,
    color: Color,
) {
    if (direction == 0) {
        Canvas(modifier = Modifier.size(18.dp)) {
            drawCircle(
                color = color,
                radius = 3.dp.toPx(),
                center = Offset(size.width / 2f, size.height / 2f),
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "seek_direction_nudge")
    val nudgeProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "seek_direction_nudge_progress",
    )

    Canvas(
        modifier = Modifier
            .size(18.dp)
            .graphicsLayer {
                translationX = direction * (nudgeProgress * 2.dp.toPx())
                scaleX = if (direction < 0) -1f else 1f
            },
    ) {
        val strokeWidth = 2.dp.toPx()
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val topY = size.height * 0.25f
        val midY = size.height * 0.5f
        val bottomY = size.height * 0.75f
        val chevrons = Path().apply {
            moveTo(size.width * 0.20f, topY)
            lineTo(size.width * 0.48f, midY)
            lineTo(size.width * 0.20f, bottomY)
            moveTo(size.width * 0.54f, topY)
            lineTo(size.width * 0.82f, midY)
            lineTo(size.width * 0.54f, bottomY)
        }
        drawPath(path = chevrons, color = color, style = stroke)
    }
}

private fun formatSignedSeekDelta(seekAmountMs: Long): String {
    val formatted = abs(seekAmountMs).milliseconds.formatted()
    return when {
        seekAmountMs > 0L -> "+$formatted"
        seekAmountMs < 0L -> "-$formatted"
        else -> formatted
    }
}
