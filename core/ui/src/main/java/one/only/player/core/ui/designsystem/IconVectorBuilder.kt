package one.only.player.core.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

internal data class IconPathSpec(
    val d: String,
    val hasFill: Boolean = false,
    val fillAlpha: Float = 1f,
    val isEvenOdd: Boolean = false,
    val hasStroke: Boolean = false,
    val strokeAlpha: Float = 1f,
    val strokeWidth: Float = 1.5f,
    val lineCap: StrokeCap = StrokeCap.Round,
    val lineJoin: StrokeJoin = StrokeJoin.Round,
)

internal fun fillPath(
    d: String,
    alpha: Float = 1f,
    isEvenOdd: Boolean = false,
): IconPathSpec = IconPathSpec(
    d = d,
    hasFill = true,
    fillAlpha = alpha,
    isEvenOdd = isEvenOdd,
)

internal fun strokePath(
    d: String,
    width: Float = 1.5f,
    alpha: Float = 1f,
    cap: StrokeCap = StrokeCap.Round,
    join: StrokeJoin = StrokeJoin.Round,
): IconPathSpec = IconPathSpec(
    d = d,
    hasStroke = true,
    strokeAlpha = alpha,
    strokeWidth = width,
    lineCap = cap,
    lineJoin = join,
)

internal fun vectorIcon(
    name: String,
    paths: List<IconPathSpec>,
    scale: Float = 1f,
    translateX: Float = 0f,
    translateY: Float = 0f,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = false,
).apply {
    val black = SolidColor(Color.Black)
    val emitPaths: ImageVector.Builder.() -> Unit = {
        paths.forEach { spec ->
            addPath(
                pathData = PathParser().parsePathString(spec.d).toNodes(),
                pathFillType = if (spec.isEvenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = if (spec.hasFill) black else null,
                fillAlpha = spec.fillAlpha,
                stroke = if (spec.hasStroke) black else null,
                strokeAlpha = spec.strokeAlpha,
                strokeLineWidth = spec.strokeWidth,
                strokeLineCap = spec.lineCap,
                strokeLineJoin = spec.lineJoin,
            )
        }
    }
    if (scale != 1f || translateX != 0f || translateY != 0f) {
        group(
            pivotX = 12f,
            pivotY = 12f,
            scaleX = scale,
            scaleY = scale,
            translationX = translateX,
            translationY = translateY,
        ) {
            emitPaths()
        }
    } else {
        emitPaths()
    }
}.build()
