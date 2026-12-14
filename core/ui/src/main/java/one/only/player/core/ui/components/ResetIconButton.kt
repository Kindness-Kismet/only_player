package one.only.player.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon

// 段内 trailing 位置的重置按钮，仅保留图标本体
@Composable
fun ResetIconButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minWidth: Dp? = null,
    minHeight: Dp? = null,
) {
    AppIconButton(
        onClick = onClick,
        isEnabled = enabled,
        modifier = modifier,
        minWidth = minWidth,
        minHeight = minHeight,
    ) {
        AppIcon(
            imageVector = AppIcons.History,
            contentDescription = contentDescription,
        )
    }
}
