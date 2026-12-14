package one.only.player.core.ui.designsystem.components

import androidx.compose.material3.CircularProgressIndicator as MaterialCircularProgressIndicator
import androidx.compose.material3.HorizontalDivider as MaterialHorizontalDivider
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.LinearProgressIndicator as MaterialLinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as MaterialSurface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.itos.coui.theme.CouiTheme
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 基础图形控件契约
interface AppPrimitiveComponents {
    @Composable
    fun Icon(
        imageVector: ImageVector,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    )

    @Composable
    fun Icon(
        painter: Painter,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    )

    @Composable
    fun CircularProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        strokeWidth: Dp?,
    )

    @Composable
    fun LinearProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        color: Color,
        trackColor: Color,
    )

    @Composable
    fun Surface(
        modifier: Modifier,
        color: Color,
        shape: Shape,
        onClick: (() -> Unit)?,
        content: @Composable () -> Unit,
    )

    @Composable
    fun HorizontalDivider(
        modifier: Modifier,
        color: Color,
    )
}

internal object MiuixPrimitiveComponents : AppPrimitiveComponents {
    @Composable
    override fun Icon(
        imageVector: ImageVector,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    ) {
        MiuixIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint.takeOrElse { MiuixTheme.colorScheme.onBackground },
        )
    }

    @Composable
    override fun Icon(
        painter: Painter,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    ) {
        MiuixIcon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint.takeOrElse { MiuixTheme.colorScheme.onBackground },
        )
    }

    @Composable
    override fun CircularProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        strokeWidth: Dp?,
    ) {
        val resolvedStrokeWidth = strokeWidth ?: ProgressIndicatorDefaults.DefaultCircularProgressIndicatorStrokeWidth
        if (progress == null) {
            MiuixCircularProgressIndicator(modifier = modifier, strokeWidth = resolvedStrokeWidth)
        } else {
            MiuixCircularProgressIndicator(progress = { progress }, modifier = modifier, strokeWidth = resolvedStrokeWidth)
        }
    }

    @Composable
    override fun LinearProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        color: Color,
        trackColor: Color,
    ) {
        val colors = if (color.isSpecified || trackColor.isSpecified) {
            ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = color.takeOrElse { MiuixTheme.colorScheme.primary },
                backgroundColor = trackColor.takeOrElse { MiuixTheme.colorScheme.secondaryContainer },
            )
        } else {
            ProgressIndicatorDefaults.progressIndicatorColors()
        }
        MiuixLinearProgressIndicator(modifier = modifier, progress = progress, colors = colors)
    }

    @Composable
    override fun Surface(
        modifier: Modifier,
        color: Color,
        shape: Shape,
        onClick: (() -> Unit)?,
        content: @Composable () -> Unit,
    ) {
        val resolvedColor = color.takeOrElse { MiuixTheme.colorScheme.surface }
        if (onClick == null) {
            MiuixSurface(
                modifier = modifier,
                shape = shape,
                color = resolvedColor,
                content = content,
            )
        } else {
            MiuixSurface(
                onClick = onClick,
                modifier = modifier,
                shape = shape,
                color = resolvedColor,
                content = content,
            )
        }
    }

    @Composable
    override fun HorizontalDivider(
        modifier: Modifier,
        color: Color,
    ) {
        MiuixHorizontalDivider(
            modifier = modifier,
            color = color.takeOrElse { MiuixTheme.colorScheme.dividerLine },
        )
    }
}

internal object Material3PrimitiveComponents : AppPrimitiveComponents {
    @Composable
    override fun Icon(
        imageVector: ImageVector,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    ) {
        MaterialIcon(
            imageVector = imageVector.materialEquivalent(),
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint.takeOrElse { MaterialTheme.colorScheme.onSurface },
        )
    }

    @Composable
    override fun Icon(
        painter: Painter,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    ) {
        MaterialIcon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint.takeOrElse { MaterialTheme.colorScheme.onSurface },
        )
    }

    @Composable
    override fun CircularProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        strokeWidth: Dp?,
    ) {
        val color = MaterialTheme.colorScheme.primary
        if (strokeWidth == null) {
            if (progress == null) {
                MaterialCircularProgressIndicator(modifier = modifier, color = color)
            } else {
                MaterialCircularProgressIndicator(progress = { progress }, modifier = modifier, color = color)
            }
            return
        }
        if (progress == null) {
            MaterialCircularProgressIndicator(modifier = modifier, color = color, strokeWidth = strokeWidth)
        } else {
            MaterialCircularProgressIndicator(
                progress = { progress },
                modifier = modifier,
                color = color,
                strokeWidth = strokeWidth,
            )
        }
    }

    @Composable
    override fun LinearProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        color: Color,
        trackColor: Color,
    ) {
        val resolvedColor = color.takeOrElse { MaterialTheme.colorScheme.primary }
        val resolvedTrackColor = trackColor.takeOrElse { MaterialTheme.colorScheme.surfaceContainerHighest }
        if (progress == null) {
            MaterialLinearProgressIndicator(modifier = modifier, color = resolvedColor, trackColor = resolvedTrackColor)
            return
        }
        MaterialLinearProgressIndicator(
            progress = { progress },
            modifier = modifier,
            color = resolvedColor,
            trackColor = resolvedTrackColor,
        )
    }

    @Composable
    override fun Surface(
        modifier: Modifier,
        color: Color,
        shape: Shape,
        onClick: (() -> Unit)?,
        content: @Composable () -> Unit,
    ) {
        val resolvedColor = color.takeOrElse { MaterialTheme.colorScheme.surface }
        if (onClick == null) {
            MaterialSurface(
                modifier = modifier,
                shape = shape,
                color = resolvedColor,
                content = content,
            )
        } else {
            MaterialSurface(
                onClick = onClick,
                modifier = modifier,
                shape = shape,
                color = resolvedColor,
                content = content,
            )
        }
    }

    @Composable
    override fun HorizontalDivider(
        modifier: Modifier,
        color: Color,
    ) {
        MaterialHorizontalDivider(
            modifier = modifier,
            color = color.takeOrElse { MaterialTheme.colorScheme.outlineVariant },
        )
    }
}

internal object CouiPrimitiveComponents : AppPrimitiveComponents {
    @Composable
    override fun Icon(
        imageVector: ImageVector,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    ) {
        MaterialIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint.takeOrElse { CouiTheme.colorScheme.onSurface },
        )
    }

    @Composable
    override fun Icon(
        painter: Painter,
        contentDescription: String?,
        modifier: Modifier,
        tint: Color,
    ) {
        MaterialIcon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint.takeOrElse { CouiTheme.colorScheme.onSurface },
        )
    }

    @Composable
    override fun CircularProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        strokeWidth: Dp?,
    ) {
        if (strokeWidth == null) {
            if (progress == null) {
                MaterialCircularProgressIndicator(
                    modifier = modifier,
                    color = CouiTheme.colorScheme.accent,
                )
            } else {
                MaterialCircularProgressIndicator(
                    progress = { progress },
                    modifier = modifier,
                    color = CouiTheme.colorScheme.accent,
                )
            }
            return
        }
        if (progress == null) {
            MaterialCircularProgressIndicator(
                modifier = modifier,
                color = CouiTheme.colorScheme.accent,
                strokeWidth = strokeWidth,
            )
        } else {
            MaterialCircularProgressIndicator(
                progress = { progress },
                modifier = modifier,
                color = CouiTheme.colorScheme.accent,
                strokeWidth = strokeWidth,
            )
        }
    }

    @Composable
    override fun LinearProgressIndicator(
        modifier: Modifier,
        progress: Float?,
        color: Color,
        trackColor: Color,
    ) {
        val resolvedColor = color.takeOrElse { CouiTheme.colorScheme.accent }
        val resolvedTrackColor = trackColor.takeOrElse { MaterialTheme.colorScheme.surfaceContainerHighest }
        if (progress == null) {
            MaterialLinearProgressIndicator(
                modifier = modifier,
                color = resolvedColor,
                trackColor = resolvedTrackColor,
            )
            return
        }
        MaterialLinearProgressIndicator(
            progress = { progress },
            modifier = modifier,
            color = resolvedColor,
            trackColor = resolvedTrackColor,
        )
    }

    @Composable
    override fun Surface(
        modifier: Modifier,
        color: Color,
        shape: Shape,
        onClick: (() -> Unit)?,
        content: @Composable () -> Unit,
    ) {
        val resolvedColor = color.takeOrElse { CouiTheme.colorScheme.surface }
        if (onClick == null) {
            MaterialSurface(
                modifier = modifier,
                shape = shape,
                color = resolvedColor,
                content = content,
            )
        } else {
            MaterialSurface(
                onClick = onClick,
                modifier = modifier,
                shape = shape,
                color = resolvedColor,
                content = content,
            )
        }
    }

    @Composable
    override fun HorizontalDivider(
        modifier: Modifier,
        color: Color,
    ) {
        MaterialHorizontalDivider(
            modifier = modifier,
            color = color.takeOrElse { CouiTheme.colorScheme.outlineVariant },
        )
    }
}

// 图标门面，默认颜色跟随当前设计系统
@Composable
fun AppIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    LocalAppComponents.current.primitives.Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

@Composable
fun AppIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    LocalAppComponents.current.primitives.Icon(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

@Composable
fun AppCircularProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    strokeWidth: Dp? = null,
) {
    LocalAppComponents.current.primitives.CircularProgressIndicator(
        modifier = modifier,
        progress = progress,
        strokeWidth = strokeWidth,
    )
}

@Composable
fun AppLinearProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    LocalAppComponents.current.primitives.LinearProgressIndicator(
        modifier = modifier,
        progress = progress,
        color = color,
        trackColor = trackColor,
    )
}

// 表面门面，颜色缺省时跟随当前设计系统
@Composable
fun AppSurface(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    LocalAppComponents.current.primitives.Surface(
        modifier = modifier,
        color = color,
        shape = shape,
        onClick = onClick,
        content = content,
    )
}

// 分隔线门面
@Composable
fun AppHorizontalDivider(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    LocalAppComponents.current.primitives.HorizontalDivider(
        modifier = modifier,
        color = color,
    )
}
