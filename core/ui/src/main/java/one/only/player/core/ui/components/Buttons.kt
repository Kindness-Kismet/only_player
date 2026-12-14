package one.only.player.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppTextButton

@Composable
fun DoneButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    AppTextButton(
        text = stringResource(R.string.done),
        onClick = onClick,
        modifier = Modifier
            .testTag("btn_done")
            .then(modifier),
        isEnabled = isEnabled,
        // Material3 基本对话框确认动作用文本按钮，其余模式保持填充强调
        isPrimary = LocalDesignSystem.current != DesignSystem.MATERIAL3,
    )
}

@Composable
fun CancelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    AppTextButton(
        text = stringResource(R.string.cancel),
        onClick = onClick,
        modifier = Modifier
            .testTag("btn_cancel")
            .then(modifier),
        isEnabled = isEnabled,
    )
}
