package one.only.player.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppButton
import one.only.player.feature.player.LocalControlsVisibilityState
import one.only.player.feature.player.ui.MenuRoute
import one.only.player.feature.player.ui.PlayerControlAction
import one.only.player.feature.player.ui.PlayerControlBinding
import one.only.player.feature.player.ui.PlayerModeIcon
import one.only.player.feature.player.ui.resolve
import one.only.player.feature.player.ui.toPlayerGlyph

// 顶栏和底栏共用：按编排顺序摆出角落按钮
@Composable
internal fun PlayerCornerControls(
    controls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    contentColor: Color,
    chipContainerColor: Color,
    showContainer: Boolean,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    val resolvedBindings = bindings.resolve(controls)
    if (resolvedBindings.isEmpty()) return

    val scrollState = rememberScrollState()
    val controlsVisibilityState = LocalControlsVisibilityState.current
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            controlsVisibilityState?.showControls(duration = Duration.INFINITE)
        } else {
            controlsVisibilityState?.showControls()
        }
    }

    Row(
        modifier = Modifier
            .widthIn(max = PlayerCornerControlSize * maxVisibleControls)
            .horizontalScroll(scrollState),
    ) {
        resolvedBindings.forEach { binding ->
            PlayerCornerControlButton(
                binding = binding,
                contentColor = contentColor,
                chipContainerColor = chipContainerColor,
                showContainer = showContainer,
                onClick = {
                    when (val action = binding.action) {
                        is PlayerControlAction.OpenPanel -> onOpenPanel(action.route)
                        is PlayerControlAction.Execute -> action.onExecute()
                    }
                },
            )
        }
    }
}

@Composable
internal fun PlayerCornerControlButton(
    binding: PlayerControlBinding,
    contentColor: Color,
    chipContainerColor: Color,
    showContainer: Boolean,
    onClick: () -> Unit,
) {
    val (shape, containerColor) = playerChromeShapeAndColor(chipContainerColor)
    // 关闭包裹时一律不加底衬; COUI 原本就不加, 保留图标钮点击以免吞横滑行拖动。
    val effectiveContainerColor = if (LocalDesignSystem.current == DesignSystem.COUI || !showContainer) {
        Color.Transparent
    } else {
        containerColor
    }
    Box(
        modifier = Modifier
            .size(PlayerCornerControlSize)
            .clip(shape)
            .background(effectiveContainerColor),
        contentAlignment = Alignment.Center,
    ) {
        AppIconButton(
            modifier = Modifier
                .size(PlayerCornerControlSize)
                .testTag(binding.cornerTestTag),
            onClick = onClick,
            isEnabled = binding.isEnabled,
        ) {
            PlayerModeIcon(
                glyph = binding.control.toPlayerGlyph(),
                contentDescription = binding.label,
                modifier = Modifier.size(24.dp),
                tint = if (binding.isEnabled) contentColor else contentColor.copy(alpha = 0.4f),
            )
        }
    }
}

private val PlayerCornerControlSize = 48.dp

@Composable
internal fun PlayerChromeIconButton(
    modifier: Modifier = Modifier,
    chipContainerColor: Color,
    showContainer: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    // COUI 模式改用可形变胶囊按钮本身作为底衬（透明样式无底色，形变与跟手光完整呈现）
    if (LocalDesignSystem.current == DesignSystem.COUI && showContainer) {
        AppButton(
            onClick = onClick,
            modifier = modifier.size(PlayerCornerControlSize),
        ) {
            content()
        }
        return
    }
    val (shape, containerColor) = playerChromeShapeAndColor(chipContainerColor)
    Box(
        modifier = modifier
            .size(PlayerCornerControlSize)
            .clip(shape)
            .background(if (showContainer) containerColor else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        AppIconButton(onClick = onClick) { content() }
    }
}

// 播放器浮动按钮形状按设计系统区分, 底色由控件颜色派发按浅暗成对传入
@Composable
internal fun playerChromeShapeAndColor(containerColor: Color): Pair<Shape, Color> {
    val shape = when (LocalDesignSystem.current) {
        DesignSystem.MATERIAL3 -> CircleShape
        DesignSystem.MIUIX -> CircleShape
        DesignSystem.COUI -> RoundedCornerShape(12.dp)
    }
    return shape to containerColor
}
