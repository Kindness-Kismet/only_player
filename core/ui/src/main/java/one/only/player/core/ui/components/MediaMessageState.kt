package one.only.player.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val OrbitContainerSize = 144.dp
private val OrbitOuterRadius = 64.dp
private val OrbitMiddleSize = 98.dp
private val OrbitCoreSize = 62.dp
private val OrbitCoreIconSize = 28.dp
private const val ORBIT_ROTATION_DURATION_MILLIS = 26_000
private const val ORBIT_PULSE_DURATION_MILLIS = 4_200
private const val ORBIT_FLOAT_DURATION_MILLIS = 4_500
private const val PRIMARY_SATELLITE_ANGLE_DEG = -90.0
private const val SECONDARY_SATELLITE_ANGLE_DEG = 32.0

@Composable
fun MediaMessageState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    message: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            // 底部略多留白使中心视觉略微上提，符合视觉重心而非机械居中。
            .padding(
                start = 28.dp,
                top = 24.dp,
                end = 28.dp,
                bottom = 56.dp,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ConcentricOrbitEmblem(icon = icon)
        Spacer(modifier = Modifier.size(14.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 264.dp),
            )
        }
    }
}

@Composable
private fun ConcentricOrbitEmblem(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "empty_orbit")
    val orbitRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ORBIT_ROTATION_DURATION_MILLIS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_rotation",
    )
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ORBIT_PULSE_DURATION_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbit_pulse",
    )
    val floatOffsetDp by transition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ORBIT_FLOAT_DURATION_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbit_float",
    )

    val primaryColor = MiuixTheme.colorScheme.primary
    val outerRingColor = MiuixTheme.colorScheme.outline.copy(alpha = 0.28f)
    val primaryDotColor = primaryColor.copy(alpha = 0.68f)
    val secondaryDotColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.42f)
    val middleFillColor = primaryColor.copy(alpha = 0.08f)
    val middleBorderColor = primaryColor.copy(alpha = 0.22f)
    val coreBorderColor = MiuixTheme.colorScheme.outline.copy(alpha = 0.14f)

    Box(
        modifier = modifier.size(OrbitContainerSize),
        contentAlignment = Alignment.Center,
    ) {
        // 外环虚线轨道在图层上缓慢旋转，组合阶段只在内容变化时执行。
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = orbitRotation },
        ) {
            val radiusPx = OrbitOuterRadius.toPx()
            val dashLengthPx = 3.5.dp.toPx()
            val dashGapPx = 6.dp.toPx()
            drawCircle(
                color = outerRingColor,
                radius = radiusPx,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLengthPx, dashGapPx)),
                ),
            )
            drawOrbitSatellite(
                angleDegrees = PRIMARY_SATELLITE_ANGLE_DEG,
                orbitRadius = radiusPx,
                dotRadius = 3.dp.toPx(),
                color = primaryDotColor,
            )
            drawOrbitSatellite(
                angleDegrees = SECONDARY_SATELLITE_ANGLE_DEG,
                orbitRadius = radiusPx,
                dotRadius = 2.2.dp.toPx(),
                color = secondaryDotColor,
            )
        }

        Box(
            modifier = Modifier
                .size(OrbitMiddleSize)
                .graphicsLayer {
                    val scale = 1f + 0.045f * pulseProgress
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.72f + 0.28f * pulseProgress
                }
                .clip(CircleShape)
                .background(middleFillColor)
                .border(BorderStroke(1.dp, middleBorderColor), CircleShape),
        )

        Box(
            modifier = Modifier
                .size(OrbitCoreSize)
                .graphicsLayer { translationY = floatOffsetDp.dp.toPx() }
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = primaryColor.copy(alpha = 0.16f),
                    spotColor = primaryColor.copy(alpha = 0.16f),
                )
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .border(BorderStroke(1.dp, coreBorderColor), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(OrbitCoreIconSize),
            )
        }
    }
}

private fun DrawScope.drawOrbitSatellite(
    angleDegrees: Double,
    orbitRadius: Float,
    dotRadius: Float,
    color: Color,
) {
    val radians = angleDegrees * PI / 180.0
    val x = center.x + (orbitRadius * cos(radians)).toFloat()
    val y = center.y + (orbitRadius * sin(radians)).toFloat()
    drawCircle(
        color = color,
        radius = dotRadius,
        center = Offset(x, y),
    )
}
