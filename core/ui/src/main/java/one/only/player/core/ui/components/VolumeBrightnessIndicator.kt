package one.only.player.core.ui.components

import androidx.annotation.IntRange
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import one.only.player.core.model.VolumeBrightnessBarStyle
import one.only.player.core.ui.R
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val NORMAL_MAX_PERCENTAGE = 100
private const val DEFAULT_BAR_WIDTH_DP = 228
private const val DEFAULT_BAR_HEIGHT_DP = 44
private const val MD3_WIDTH_DP = 272
private const val MD3_HEIGHT_DP = 54
private const val DIAL_CROWN_WIDTH_DP = 37
private const val DIAL_CROWN_HEIGHT_DP = 140
private const val DIAL_PILL_WIDTH_DP = 82
private const val DIAL_PILL_HEIGHT_DP = 32

enum class VolumeBrightnessIndicatorKind {
    VOLUME,
    BRIGHTNESS,
}

private data class IndicatorPalette(
    val isLight: Boolean,
    val isBoost: Boolean,
    val isMute: Boolean,
    val pillBg: Color,
    val pillBorder: Color,
    val dialBg: Color,
    val dialBorder: Color,
    val dialPillBg: Color,
    val dialPillBorder: Color,
    val text: Color,
    val muted: Color,
    val numColor: Color,
    val track: Color,
    val notchColor: Color,
    val volAccent: Color,
    val activeAccent: Color,
    val boostColor: Color,
    val dialTrack: Color,
    val dialTick: Color,
    val md3Surface: Color,
    val md3Border: Color,
    val md3Primary: Color,
    val md3Container: Color,
    val md3OnContainer: Color,
    val md3Track: Color,
)

private fun resolveIndicatorPalette(
    isLight: Boolean,
    kind: VolumeBrightnessIndicatorKind,
    value: Int,
    maxValue: Int,
    backgroundAlpha: Float,
    volumeAccentColor: Color? = null,
): IndicatorPalette {
    val bgAlpha = backgroundAlpha.coerceIn(0f, 1f)
    val borderScale = if (bgAlpha > 0.02f) bgAlpha else 0f
    val isBoost = kind == VolumeBrightnessIndicatorKind.VOLUME &&
        maxValue > NORMAL_MAX_PERCENTAGE &&
        value > NORMAL_MAX_PERCENTAGE
    val isMute = kind == VolumeBrightnessIndicatorKind.VOLUME && value == 0
    if (isLight) {
        val volAccent = volumeAccentColor ?: Color(0xFF3482FF)
        val briAccent = Color(0xFFE59200)
        val boostColor = Color(0xFFE5483B)
        val muted = Color(0xFF64748B)
        val activeAccent = when {
            isBoost -> boostColor
            isMute -> Color(0xFF94A3B8)
            kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> briAccent
            else -> volAccent
        }
        return IndicatorPalette(
            isLight = true,
            isBoost = isBoost,
            isMute = isMute,
            pillBg = Color.White.copy(alpha = bgAlpha),
            pillBorder = Color(0xFF0F172A).copy(alpha = 0.14f * borderScale),
            dialBg = Color(0xFFFAFCFF).copy(alpha = bgAlpha),
            dialBorder = Color(0xFF0F172A).copy(alpha = 0.16f * borderScale),
            dialPillBg = Color.White.copy(alpha = bgAlpha),
            dialPillBorder = Color(0xFF0F172A).copy(alpha = 0.14f * borderScale),
            text = Color(0xFF16181F),
            muted = muted,
            numColor = if (isBoost) Color(0xFFD93025) else Color(0xFF16181F),
            track = Color(0x1F0F172A),
            notchColor = Color(0xF2FFFFFF),
            volAccent = volAccent,
            activeAccent = activeAccent,
            boostColor = boostColor,
            dialTrack = Color(0x1C0F172A),
            dialTick = Color(0x3D0F172A),
            md3Surface = Color(0xFFF2F5FC).copy(alpha = bgAlpha),
            md3Border = Color(0xFF2C5CE6).copy(alpha = 0.22f * borderScale),
            md3Primary = when {
                isBoost -> Color(0xFFC5221F)
                kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> Color(0xFFB86E00)
                else -> Color(0xFF2C5CE6)
            },
            md3Container = when {
                isBoost -> Color(0xFFFFD8D6)
                kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> Color(0xFFFFEBD1)
                else -> Color(0xFFD8E2FF)
            },
            md3OnContainer = when {
                isBoost -> Color(0xFF7F1111)
                kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> Color(0xFF5C3400)
                else -> Color(0xFF132D7A)
            },
            md3Track = Color(0x240F172A),
        )
    }

    val volAccent = volumeAccentColor ?: Color(0xFFB0BDE3)
    val briAccent = Color(0xFFF3D299)
    val boostColor = Color(0xFFF9735B)
    val muted = Color(0xFF8E96A8)
    val activeAccent = when {
        isBoost -> boostColor
        isMute -> Color(0xFF7B8499)
        kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> briAccent
        else -> volAccent
    }
    return IndicatorPalette(
        isLight = false,
        isBoost = isBoost,
        isMute = isMute,
        pillBg = Color(0xFF1B1C20).copy(alpha = bgAlpha),
        pillBorder = Color.White.copy(alpha = 0.16f * borderScale),
        dialBg = Color(0xFF17191F).copy(alpha = bgAlpha),
        dialBorder = Color.White.copy(alpha = 0.18f * borderScale),
        dialPillBg = Color(0xFF181A20).copy(alpha = bgAlpha),
        dialPillBorder = Color.White.copy(alpha = 0.18f * borderScale),
        text = Color(0xFFEEF1F7),
        muted = muted,
        numColor = if (isBoost) Color(0xFFFCA5A5) else Color(0xFFEEF1F7),
        track = Color(0x29FFFFFF),
        notchColor = Color(0xE0101114),
        volAccent = volAccent,
        activeAccent = activeAccent,
        boostColor = boostColor,
        dialTrack = Color(0x21FFFFFF),
        dialTick = Color(0x38FFFFFF),
        md3Surface = Color(0xFF1F232E).copy(alpha = bgAlpha),
        md3Border = Color(0xFFB7C8FF).copy(alpha = 0.24f * borderScale),
        md3Primary = when {
            isBoost -> Color(0xFFFF8A7A)
            kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> Color(0xFFF5CF87)
            else -> Color(0xFFB7C8FF)
        },
        md3Container = when {
            isBoost -> Color(0x38F9735B)
            kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> Color(0x33F5CF87)
            else -> Color(0xFF2B3552)
        },
        md3OnContainer = when {
            isBoost -> Color(0xFFFFD5CE)
            kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> Color(0xFFFFE8B8)
            else -> Color(0xFFDCE4FF)
        },
        md3Track = Color(0x29FFFFFF),
    )
}

@Composable
fun VolumeBrightnessIndicator(
    style: VolumeBrightnessBarStyle,
    kind: VolumeBrightnessIndicatorKind,
    @IntRange(from = 0, to = 200) value: Int,
    maxValue: Int = NORMAL_MAX_PERCENTAGE,
    backgroundAlpha: Float = 0.70f,
    isDragging: Boolean = false,
    isDetachedFromEdge: Boolean = false,
    isLightTheme: Boolean = MiuixTheme.colorScheme.background.luminance() >= 0.5f,
    onDragStart: (() -> Unit)? = null,
    onValueChange: ((Int) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val safeMax = maxValue.coerceAtLeast(1)
    val clampedValue = value.coerceIn(0, safeMax)
    val fraction = clampedValue.toFloat() / safeMax.toFloat()
    val hasBoostZone = kind == VolumeBrightnessIndicatorKind.VOLUME && safeMax > NORMAL_MAX_PERCENTAGE
    val dialVolumeAccent = if (style == VolumeBrightnessBarStyle.MECHANICAL_DIAL) {
        MiuixTheme.colorScheme.primary
    } else {
        null
    }
    val safeAlpha = backgroundAlpha.coerceIn(0f, 1f)
    val palette = remember(isLightTheme, kind, clampedValue, safeMax, safeAlpha, dialVolumeAccent) {
        resolveIndicatorPalette(
            isLight = isLightTheme,
            kind = kind,
            value = clampedValue,
            maxValue = safeMax,
            backgroundAlpha = safeAlpha,
            volumeAccentColor = dialVolumeAccent,
        )
    }

    when (style) {
        VolumeBrightnessBarStyle.DEFAULT -> DefaultBarIndicator(
            kind = kind,
            value = clampedValue,
            maxValue = safeMax,
            fraction = fraction,
            hasBoostZone = hasBoostZone,
            palette = palette,
            onDragStart = onDragStart,
            onValueChange = onValueChange,
            onDragEnd = onDragEnd,
            modifier = modifier,
        )

        VolumeBrightnessBarStyle.MD3_EXPRESSIVE -> Md3ExpressiveIndicator(
            kind = kind,
            value = clampedValue,
            maxValue = safeMax,
            fraction = fraction,
            hasBoostZone = hasBoostZone,
            isDragging = isDragging,
            palette = palette,
            onDragStart = onDragStart,
            onValueChange = onValueChange,
            onDragEnd = onDragEnd,
            modifier = modifier,
        )

        VolumeBrightnessBarStyle.MECHANICAL_DIAL -> MechanicalDialIndicator(
            kind = kind,
            value = clampedValue,
            maxValue = safeMax,
            fraction = fraction,
            hasBoostZone = hasBoostZone,
            isDetachedFromEdge = isDetachedFromEdge,
            palette = palette,
            onDragStart = onDragStart,
            onValueChange = onValueChange,
            onDragEnd = onDragEnd,
            modifier = modifier,
        )
    }
}

@Composable
private fun DefaultBarIndicator(
    kind: VolumeBrightnessIndicatorKind,
    value: Int,
    maxValue: Int,
    fraction: Float,
    hasBoostZone: Boolean,
    palette: IndicatorPalette,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val iconTint = when {
        palette.isBoost -> palette.boostColor
        palette.isMute -> palette.muted
        else -> palette.text
    }
    var trackStartPx by remember { mutableFloatStateOf(0f) }
    var trackEndPx by remember { mutableFloatStateOf(0f) }
    val shadowElevation = if (palette.pillBg.alpha >= 0.45f) 10.dp else 0.dp
    Row(
        modifier = modifier
            .size(width = DEFAULT_BAR_WIDTH_DP.dp, height = DEFAULT_BAR_HEIGHT_DP.dp)
            .then(if (shadowElevation > 0.dp) Modifier.shadow(elevation = shadowElevation, shape = CircleShape, clip = false) else Modifier)
            .clip(CircleShape)
            .background(palette.pillBg)
            .border(1.dp, palette.pillBorder, CircleShape)
            .horizontalBarScrub(
                isEnabled = onValueChange != null,
                maxValue = maxValue,
                trackStartPxProvider = { trackStartPx },
                trackEndPxProvider = { trackEndPx },
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
            .padding(horizontal = 14.dp)
            .testTag("indicator_volume_brightness_default"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IndicatorGlyph(
            kind = kind,
            value = value,
            tint = iconTint,
            size = 18.dp,
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .onGloballyPositioned { coordinates ->
                    val startX = coordinates.positionInParent().x
                    trackStartPx = startX
                    trackEndPx = startX + coordinates.size.width
                }
                .clip(CircleShape),
        ) {
            val radius = size.height / 2f
            drawRoundRect(
                color = palette.track,
                cornerRadius = CornerRadius(radius, radius),
            )
            val fillWidth = (size.width * fraction).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                if (palette.isBoost) {
                    val splitStop = (NORMAL_MAX_PERCENTAGE.toFloat() / value.toFloat()).coerceIn(0.05f, 0.95f)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            0f to palette.volAccent,
                            splitStop to palette.volAccent,
                            splitStop to Color(0xFFF59E0B),
                            1f to palette.boostColor,
                            startX = 0f,
                            endX = fillWidth,
                        ),
                        size = Size(fillWidth, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                } else {
                    drawRoundRect(
                        color = palette.activeAccent,
                        size = Size(fillWidth, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
            if (hasBoostZone) {
                val notchWidth = 2.dp.toPx()
                drawRect(
                    color = palette.notchColor,
                    topLeft = Offset((size.width - notchWidth) / 2f, 0f),
                    size = Size(notchWidth, size.height),
                )
            }
        }

        MiuixText(
            text = "$value%",
            style = MiuixTheme.textStyles.footnote1.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = palette.numColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun Md3ExpressiveIndicator(
    kind: VolumeBrightnessIndicatorKind,
    value: Int,
    maxValue: Int,
    fraction: Float,
    hasBoostZone: Boolean,
    isDragging: Boolean,
    palette: IndicatorPalette,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val badgeCorner by animateDpAsState(
        targetValue = if (isDragging) 20.dp else 15.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "md3_badge_corner",
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (isDragging) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "md3_badge_scale",
    )
    val handleWidthDp by animateFloatAsState(
        targetValue = if (isDragging) 6f else 4.5f,
        animationSpec = tween(durationMillis = 150),
        label = "md3_handle_width",
    )
    val waveAmpDp by animateFloatAsState(
        targetValue = when {
            value == 0 -> 0f
            isDragging -> 4.2f
            else -> 3.1f
        },
        animationSpec = tween(durationMillis = 160),
        label = "md3_wave_amp",
    )
    var wavePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(value > 0, isDragging) {
        if (value == 0) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val deltaSec = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val speed = if (isDragging) 6.5f else 3.0f
                    wavePhase = (wavePhase + deltaSec * speed) % (2f * PI.toFloat())
                }
                lastNanos = nanos
            }
        }
    }

    val containerShape = RoundedCornerShape(28.dp)
    var trackStartPx by remember { mutableFloatStateOf(0f) }
    var trackEndPx by remember { mutableFloatStateOf(0f) }
    val shadowElevation = if (palette.md3Surface.alpha >= 0.45f) 12.dp else 0.dp
    Row(
        modifier = modifier
            .size(width = MD3_WIDTH_DP.dp, height = MD3_HEIGHT_DP.dp)
            .then(if (shadowElevation > 0.dp) Modifier.shadow(elevation = shadowElevation, shape = containerShape, clip = false) else Modifier)
            .clip(containerShape)
            .background(palette.md3Surface)
            .border(1.5.dp, palette.md3Border, containerShape)
            .horizontalBarScrub(
                isEnabled = onValueChange != null,
                maxValue = maxValue,
                trackStartPxProvider = { trackStartPx },
                trackEndPxProvider = { trackEndPx },
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
            .padding(start = 7.dp, top = 7.dp, bottom = 7.dp, end = 14.dp)
            .testTag("indicator_volume_brightness_md3_expressive"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = badgeScale
                    scaleY = badgeScale
                }
                .clip(RoundedCornerShape(badgeCorner))
                .background(palette.md3Container),
            contentAlignment = Alignment.Center,
        ) {
            IndicatorGlyph(
                kind = kind,
                value = value,
                tint = palette.md3OnContainer,
                size = 18.dp,
            )
        }

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .onGloballyPositioned { coordinates ->
                    val startX = coordinates.positionInParent().x
                    trackStartPx = startX
                    trackEndPx = startX + coordinates.size.width
                },
        ) {
            val midY = size.height / 2f
            val minHandleX = 4.dp.toPx()
            val maxHandleX = (size.width - 4.dp.toPx()).coerceAtLeast(minHandleX)
            val handleX = (size.width * fraction).coerceIn(minHandleX, maxHandleX)
            val gapPx = 7.dp.toPx()
            val waveEnd = (handleX - gapPx).coerceAtLeast(0f)
            val restStart = (handleX + gapPx).coerceAtMost(size.width)
            val endMargin = 2.dp.toPx()

            if (restStart < size.width - endMargin) {
                drawLine(
                    color = palette.md3Track,
                    start = Offset(restStart, midY),
                    end = Offset(size.width - endMargin, midY),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            if (hasBoostZone) {
                drawCircle(
                    color = palette.md3Surface,
                    radius = 2.2.dp.toPx(),
                    center = Offset(size.width * 0.5f, midY),
                )
            }

            val waveStart = 2.dp.toPx()
            if (waveEnd > waveStart + 1.dp.toPx()) {
                val ampPx = waveAmpDp.dp.toPx()
                val path = Path()
                if (ampPx <= 0.2f) {
                    path.moveTo(waveStart, midY)
                    path.lineTo(waveEnd, midY)
                } else {
                    val wavelengthPx = 22.dp.toPx()
                    val freq = (2f * PI.toFloat()) / wavelengthPx
                    val step = 2.5.dp.toPx().coerceAtLeast(2f)
                    path.moveTo(waveStart, midY + sin(waveStart * freq + wavePhase) * ampPx)
                    var x = waveStart + step
                    while (x < waveEnd) {
                        path.lineTo(x, midY + sin(x * freq + wavePhase) * ampPx)
                        x += step
                    }
                    path.lineTo(waveEnd, midY + sin(waveEnd * freq + wavePhase) * ampPx)
                }
                drawPath(
                    path = path,
                    color = palette.md3Primary,
                    style = Stroke(
                        width = 4.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            if (fraction < 0.94f) {
                drawCircle(
                    color = palette.md3Primary.copy(alpha = 0.78f),
                    radius = 2.3.dp.toPx(),
                    center = Offset(size.width - 3.dp.toPx(), midY),
                )
            }

            val handleW = handleWidthDp.dp.toPx()
            val handleH = 24.dp.toPx()
            val handleCorner = handleW / 2f
            drawRoundRect(
                color = palette.md3Primary,
                topLeft = Offset(handleX - handleW / 2f, (size.height - handleH) / 2f),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleCorner, handleCorner),
            )
        }

        MiuixText(
            text = "$value%",
            style = MiuixTheme.textStyles.footnote1.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = palette.md3Primary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(44.dp),
        )
    }
}

// 变体 5：纤细屏边弧形表冠 + 咬合指向箭头 + 锁死 82×32dp 定宽横向指针胶囊，零宽度跳动。
@Composable
private fun MechanicalDialIndicator(
    kind: VolumeBrightnessIndicatorKind,
    value: Int,
    maxValue: Int,
    fraction: Float,
    hasBoostZone: Boolean,
    isDetachedFromEdge: Boolean,
    palette: IndicatorPalette,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val isLeftEdge = kind == VolumeBrightnessIndicatorKind.VOLUME
    val isInteractive = onValueChange != null
    Row(
        modifier = modifier.testTag("indicator_volume_brightness_mechanical_dial"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLeftEdge) {
            DialCrownArc(
                isLeftEdge = true,
                fraction = fraction,
                hasBoostZone = hasBoostZone,
                isDetachedFromEdge = isDetachedFromEdge,
                palette = palette,
                isInteractive = isInteractive,
                maxValue = maxValue,
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
            Spacer(modifier = Modifier.width(5.dp))
            DialPointerTriangle(
                isLeftEdge = true,
                color = palette.activeAccent,
            )
            Spacer(modifier = Modifier.width(3.dp))
            DialFixedReadoutPill(
                kind = kind,
                value = value,
                maxValue = maxValue,
                palette = palette,
                isInteractive = isInteractive,
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
        } else {
            DialFixedReadoutPill(
                kind = kind,
                value = value,
                maxValue = maxValue,
                palette = palette,
                isInteractive = isInteractive,
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
            Spacer(modifier = Modifier.width(3.dp))
            DialPointerTriangle(
                isLeftEdge = false,
                color = palette.activeAccent,
            )
            Spacer(modifier = Modifier.width(5.dp))
            DialCrownArc(
                isLeftEdge = false,
                fraction = fraction,
                hasBoostZone = hasBoostZone,
                isDetachedFromEdge = isDetachedFromEdge,
                palette = palette,
                isInteractive = isInteractive,
                maxValue = maxValue,
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
        }
    }
}

@Composable
private fun DialCrownArc(
    isLeftEdge: Boolean,
    fraction: Float,
    hasBoostZone: Boolean,
    isDetachedFromEdge: Boolean,
    palette: IndicatorPalette,
    isInteractive: Boolean,
    maxValue: Int,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
) {
    val edgeMarginPx = with(LocalDensity.current) { 14.dp.toPx() }
    Canvas(
        modifier = Modifier
            .size(width = DIAL_CROWN_WIDTH_DP.dp, height = DIAL_CROWN_HEIGHT_DP.dp)
            .clipToBounds()
            .verticalAbsoluteScrub(
                isEnabled = isInteractive,
                maxValue = maxValue,
                edgeMarginPx = edgeMarginPx,
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
            .testTag("dial_crown_interactive"),
    ) {
        val cx = if (isLeftEdge) -26.dp.toPx() else size.width + 26.dp.toPx()
        val cy = size.height / 2f
        val radius = 62.dp.toPx()

        drawCircle(
            color = palette.dialBg,
            radius = radius,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = palette.dialBorder,
            radius = radius - 0.6.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        // 避让挖孔或导航栏脱离物理屏边时，闭合背侧直边描边。
        if (isDetachedFromEdge) {
            val edgeInset = 0.6.dp.toPx()
            val edgeX = if (isLeftEdge) edgeInset else size.width - edgeInset
            val offsetX = abs(cx - edgeX)
            val borderRadius = radius - edgeInset
            if (borderRadius > offsetX) {
                val halfHeight = sqrt(borderRadius * borderRadius - offsetX * offsetX)
                drawLine(
                    color = palette.dialBorder,
                    start = Offset(edgeX, cy - halfHeight),
                    end = Offset(edgeX, cy + halfHeight),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        val arcRadius = radius - 16.dp.toPx()
        val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
        val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
        // ±48° 保证内弧两端在屏边内留出约 4.8dp 余量，圆帽完整显示。
        val startAngle = if (isLeftEdge) 48f else 132f
        val fullSweep = if (isLeftEdge) -96f else 96f
        drawArc(
            color = palette.dialTrack,
            startAngle = startAngle,
            sweepAngle = fullSweep,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )
        if (fraction > 0.01f) {
            drawArc(
                color = palette.activeAccent,
                startAngle = startAngle,
                sweepAngle = fullSweep * fraction,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        if (hasBoostZone) {
            val midX = if (isLeftEdge) cx + arcRadius else cx - arcRadius
            drawCircle(
                color = palette.dialBg,
                radius = 2.2.dp.toPx(),
                center = Offset(midX, cy),
            )
        }

        val rotationDeg = (fraction - 0.5f) * 150f * if (isLeftEdge) -1f else 1f
        val baseAngle = if (isLeftEdge) 0f else 180f
        for (index in -10..10) {
            val deg = baseAngle + index * 10f + rotationDeg
            val norm = if (isLeftEdge) deg else deg - 180f
            if (norm < -55f || norm > 55f) continue
            val rad = deg * (PI / 180.0)
            val isMajor = abs(index) % 3 == 0
            val innerR = radius - (if (isMajor) 12.dp.toPx() else 7.dp.toPx())
            val outerR = radius - 3.dp.toPx()
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = if (isMajor) palette.activeAccent else palette.dialTick,
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun DialPointerTriangle(
    isLeftEdge: Boolean,
    color: Color,
) {
    Canvas(modifier = Modifier.size(width = 7.dp, height = 12.dp)) {
        val path = Path().apply {
            if (isLeftEdge) {
                moveTo(0f, size.height / 2f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
            } else {
                moveTo(size.width, size.height / 2f)
                lineTo(0f, 0f)
                lineTo(0f, size.height)
            }
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun DialFixedReadoutPill(
    kind: VolumeBrightnessIndicatorKind,
    value: Int,
    maxValue: Int,
    palette: IndicatorPalette,
    isInteractive: Boolean,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
) {
    val dragRangePx = with(LocalDensity.current) { (DIAL_CROWN_HEIGHT_DP - 28).dp.toPx() }
    val shadowElevation = if (palette.dialPillBg.alpha >= 0.45f) 8.dp else 0.dp
    Row(
        modifier = Modifier
            .size(width = DIAL_PILL_WIDTH_DP.dp, height = DIAL_PILL_HEIGHT_DP.dp)
            .then(if (shadowElevation > 0.dp) Modifier.shadow(elevation = shadowElevation, shape = CircleShape, clip = false) else Modifier)
            .clip(CircleShape)
            .background(palette.dialPillBg)
            .border(1.dp, palette.dialPillBorder, CircleShape)
            .verticalRelativeScrub(
                isEnabled = isInteractive,
                currentValue = value,
                maxValue = maxValue,
                dragRangePx = dragRangePx,
                onDragStart = onDragStart,
                onValueChange = onValueChange,
                onDragEnd = onDragEnd,
            )
            .padding(horizontal = 11.dp)
            .testTag("pill_mechanical_dial_readout"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IndicatorGlyph(
            kind = kind,
            value = value,
            tint = palette.activeAccent,
            size = 16.dp,
        )
        Spacer(modifier = Modifier.weight(1f))
        MiuixText(
            text = "$value%",
            style = MiuixTheme.textStyles.footnote1.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = palette.numColor,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

@Composable
private fun IndicatorGlyph(
    kind: VolumeBrightnessIndicatorKind,
    value: Int,
    tint: Color,
    size: Dp,
) {
    val iconRes = when {
        kind == VolumeBrightnessIndicatorKind.BRIGHTNESS -> R.drawable.ic_brightness
        value == 0 -> R.drawable.ic_mute
        else -> R.drawable.ic_volume
    }
    val rotationDeg = if (kind == VolumeBrightnessIndicatorKind.BRIGHTNESS) {
        (value.coerceIn(0, NORMAL_MAX_PERCENTAGE) / 100f) * 60f
    } else {
        0f
    }
    MiuixIcon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = rotationDeg },
    )
}

// 横向条与波浪条支持按下即响应与持续拖动，轨道外侧的命中归本控件，事件留在控件内。
private fun Modifier.horizontalBarScrub(
    isEnabled: Boolean,
    maxValue: Int,
    trackStartPxProvider: () -> Float,
    trackEndPxProvider: () -> Float,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
): Modifier = composed {
    if (!isEnabled) return@composed this
    val currentMax = rememberUpdatedState(maxValue)
    val currentTrackStart = rememberUpdatedState(trackStartPxProvider)
    val currentTrackEnd = rememberUpdatedState(trackEndPxProvider)
    val currentOnDragStart = rememberUpdatedState(onDragStart)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentOnDragEnd = rememberUpdatedState(onDragEnd)

    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            currentOnDragStart.value?.invoke()

            fun emitForX(xPx: Float) {
                val measuredStart = currentTrackStart.value()
                val measuredEnd = currentTrackEnd.value()
                val startX = if (measuredEnd > measuredStart) measuredStart else size.width * 0.2f
                val endX = if (measuredEnd > measuredStart) measuredEnd else size.width * 0.72f
                val fraction = ((xPx - startX) / (endX - startX).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val target = (fraction * currentMax.value).roundToInt().coerceIn(0, currentMax.value)
                currentOnValueChange.value?.invoke(target)
            }

            try {
                emitForX(down.position.x)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    emitForX(change.position.x)
                }
            } finally {
                currentOnDragEnd.value?.invoke()
            }
        }
    }
}

// 边缘拨轮表冠支持按压与纵向直拖，顶部对应最大值、底部对应 0%。
private fun Modifier.verticalAbsoluteScrub(
    isEnabled: Boolean,
    maxValue: Int,
    edgeMarginPx: Float,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
): Modifier = composed {
    if (!isEnabled) return@composed this
    val currentMax = rememberUpdatedState(maxValue)
    val currentOnDragStart = rememberUpdatedState(onDragStart)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentOnDragEnd = rememberUpdatedState(onDragEnd)

    pointerInput(edgeMarginPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            currentOnDragStart.value?.invoke()

            fun emitForY(yPx: Float) {
                val usableHeight = (size.height - edgeMarginPx * 2f).coerceAtLeast(1f)
                val fraction = (1f - (yPx - edgeMarginPx) / usableHeight).coerceIn(0f, 1f)
                val target = (fraction * currentMax.value).roundToInt().coerceIn(0, currentMax.value)
                currentOnValueChange.value?.invoke(target)
            }

            try {
                emitForY(down.position.y)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    emitForY(change.position.y)
                }
            } finally {
                currentOnDragEnd.value?.invoke()
            }
        }
    }
}

// 拨轮读数胶囊采用相对纵向拖动，按下时数值保持稳定，向上滑增大、向下滑减小。
private fun Modifier.verticalRelativeScrub(
    isEnabled: Boolean,
    currentValue: Int,
    maxValue: Int,
    dragRangePx: Float,
    onDragStart: (() -> Unit)?,
    onValueChange: ((Int) -> Unit)?,
    onDragEnd: (() -> Unit)?,
): Modifier = composed {
    if (!isEnabled) return@composed this
    val latestValue = rememberUpdatedState(currentValue)
    val currentMax = rememberUpdatedState(maxValue)
    val currentOnDragStart = rememberUpdatedState(onDragStart)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentOnDragEnd = rememberUpdatedState(onDragEnd)

    pointerInput(dragRangePx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            val startY = down.position.y
            val startValue = latestValue.value
            currentOnDragStart.value?.invoke()

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val deltaFraction = (startY - change.position.y) / dragRangePx.coerceAtLeast(1f)
                    val target = (startValue + deltaFraction * currentMax.value)
                        .roundToInt()
                        .coerceIn(0, currentMax.value)
                    currentOnValueChange.value?.invoke(target)
                }
            } finally {
                currentOnDragEnd.value?.invoke()
            }
        }
    }
}
