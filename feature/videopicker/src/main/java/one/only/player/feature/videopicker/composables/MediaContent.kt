package one.only.player.feature.videopicker.composables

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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppSurface
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors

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
    action: (@Composable () -> Unit)? = null,
) {
    val colors = rememberAppColors()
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
        AppText(
            text = title,
            role = AppTextRole.TITLE3,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.size(8.dp))
            AppText(
                text = message,
                role = AppTextRole.BODY2,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 264.dp),
            )
        }
        action?.let {
            Spacer(modifier = Modifier.size(20.dp))
            it()
        }
    }
}

@Composable
fun MediaMessageActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String? = null,
) {
    val colors = rememberAppColors()
    val buttonModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    AppSurface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.primary,
        modifier = buttonModifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            AppText(
                text = text,
                role = AppTextRole.BUTTON,
                fontWeight = FontWeight.Medium,
                color = colors.onPrimary,
            )
        }
    }
}

@Composable
private fun ConcentricOrbitEmblem(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val colors = rememberAppColors()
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

    val primaryColor = colors.primary
    val outerRingColor = colors.outline.copy(alpha = 0.28f)
    val primaryDotColor = primaryColor.copy(alpha = 0.68f)
    val secondaryDotColor = colors.onSurfaceVariant.copy(alpha = 0.42f)
    val middleFillColor = primaryColor.copy(alpha = 0.08f)
    val middleBorderColor = primaryColor.copy(alpha = 0.22f)
    val coreBorderColor = colors.outline.copy(alpha = 0.14f)

    Box(
        modifier = modifier.size(OrbitContainerSize),
        contentAlignment = Alignment.Center,
    ) {
        // 外环虚线轨道在图层上缓慢旋转，避免每帧触发组合阶段重绘。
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
                .background(colors.surfaceContainer)
                .border(BorderStroke(1.dp, coreBorderColor), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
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

@Composable
fun NoVideosFound(
    contentPadding: PaddingValues,
    message: String? = null,
    onRefresh: (() -> Unit)? = null,
) {
    MediaMessageState(
        icon = AppIcons.Video,
        title = stringResource(id = R.string.no_videos_found),
        contentPadding = contentPadding,
        message = message,
        action = onRefresh?.let { refresh ->
            {
                MediaMessageActionButton(
                    text = stringResource(id = R.string.rescan),
                    icon = AppIcons.Replay,
                    onClick = refresh,
                    testTag = "btn_empty_videos_rescan",
                )
            }
        },
    )
}
