package one.only.player.core.ui.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.itos.coui.topappbar.TopAppBarButton
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.IconButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults

// COUI 顶栏作用域标记：作用域内图标按钮渲染为可拖拽位移的 melt ball
val LocalCouiTopBarButton = staticCompositionLocalOf { false }

// 图标按钮控件契约
interface AppIconButtonComponents {
    @Composable
    fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isHeldDown: Boolean,
        minWidth: Dp?,
        minHeight: Dp?,
        cornerRadius: Dp?,
        content: @Composable () -> Unit,
    )
}

internal object MiuixIconButtonComponents : AppIconButtonComponents {
    @Composable
    override fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isHeldDown: Boolean,
        minWidth: Dp?,
        minHeight: Dp?,
        cornerRadius: Dp?,
        content: @Composable () -> Unit,
    ) {
        if (!LocalGlassTopBar.current) {
            MiuixIconButton(
                onClick = onClick,
                modifier = modifier,
                enabled = isEnabled,
                holdDownState = isHeldDown,
                cornerRadius = cornerRadius ?: IconButtonDefaults.CornerRadius,
                minHeight = minHeight ?: IconButtonDefaults.MinHeight,
                minWidth = minWidth ?: IconButtonDefaults.MinWidth,
                content = content,
            )
            return
        }

        val heldOverlay = GlassTopAppBarDefaults.buttonPressedOverlay()
        val disabledModifier = if (isEnabled) {
            Modifier
        } else {
            Modifier
                .semantics { disabled() }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                }
        }
        GlassIconButton(
            onClick = { if (isEnabled) onClick() },
            modifier = modifier
                .then(disabledModifier)
                .graphicsLayer { alpha = if (isEnabled) 1f else 0.38f },
            shadow = null,
        ) {
            Box(
                modifier = Modifier
                    .size(GlassTopAppBarDefaults.ButtonSize)
                    .drawBehind { if (isHeldDown) drawCircle(heldOverlay) },
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

internal object CouiIconButtonComponents : AppIconButtonComponents {
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Composable
    override fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isHeldDown: Boolean,
        minWidth: Dp?,
        minHeight: Dp?,
        cornerRadius: Dp?,
        content: @Composable () -> Unit,
    ) {
        // 顶栏作用域内使用 COUI 上游 melt ball 按钮，其余场景保持普通图标按钮
        if (LocalCouiTopBarButton.current && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            TopAppBarButton(
                modifier = modifier,
                onClick = onClick,
                enabled = isEnabled,
            ) {
                content()
            }
        } else {
            MaterialIconButton(
                onClick = onClick,
                modifier = modifier,
                enabled = isEnabled,
                content = content,
            )
        }
    }
}

// Material3 与 COUI 共用 Material IconButton 实现
internal val Material3IconButtonComponents: AppIconButtonComponents = CouiIconButtonComponents

@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isHeldDown: Boolean = false,
    minWidth: Dp? = null,
    minHeight: Dp? = null,
    cornerRadius: Dp? = null,
    content: @Composable () -> Unit,
) {
    LocalAppComponents.current.iconButton.IconButton(
        onClick = onClick,
        modifier = modifier,
        isEnabled = isEnabled,
        isHeldDown = isHeldDown,
        minWidth = minWidth,
        minHeight = minHeight,
        cornerRadius = cornerRadius,
        content = content,
    )
}
