package one.only.player.core.ui.designsystem.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonDefaults as MaterialButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.theme.CouiTheme
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

// 按钮控件契约
interface AppButtonComponents {
    @Composable
    fun TextButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        isDestructive: Boolean,
    )

    @Composable
    fun Button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
    )

    @Composable
    fun Button(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        content: @Composable () -> Unit,
    )
}

internal object MiuixButtonComponents : AppButtonComponents {
    @Composable
    override fun TextButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        isDestructive: Boolean,
    ) {
        MiuixTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = isEnabled,
            colors = if (isPrimary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
        )
    }

    @Composable
    override fun Button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
    ) {
        MiuixButton(
            onClick = onClick,
            modifier = modifier,
            enabled = isEnabled,
        ) {
            MiuixText(text = text)
        }
    }

    @Composable
    override fun Button(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        content: @Composable () -> Unit,
    ) {
        MiuixButton(
            onClick = onClick,
            modifier = modifier,
            enabled = isEnabled,
        ) {
            content()
        }
    }
}

internal object CouiButtonComponents : AppButtonComponents {
    @Composable
    override fun TextButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        isDestructive: Boolean,
    ) {
        // 破坏性操作渲染为次按钮并将内容色换为对话框 destructive 色（与库 Dialog 一致）
        if (isDestructive) {
            CouiButton(
                text = text,
                onClick = onClick,
                modifier = modifier,
                enabled = isEnabled,
                style = CouiButtonStyle.Secondary,
                colors = CouiButtonDefaults.secondaryColors().copy(
                    content = CouiDialogDefaults.colors(CouiTheme.isDark).destructive,
                ),
            )
            return
        }
        CouiButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = isEnabled,
            style = if (isPrimary) CouiButtonStyle.Primary else CouiButtonStyle.Transparent,
        )
    }

    @Composable
    override fun Button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
    ) {
        CouiButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = isEnabled,
            style = CouiButtonStyle.Primary,
        )
    }

    @Composable
    override fun Button(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        content: @Composable () -> Unit,
    ) {
        CouiButton(
            onClick = onClick,
            modifier = modifier,
            enabled = isEnabled,
            style = if (isPrimary) CouiButtonStyle.Primary else CouiButtonStyle.Transparent,
            contentPadding = PaddingValues(0.dp),
        ) {
            content()
        }
    }
}

internal object Material3ButtonComponents : AppButtonComponents {
    @Composable
    override fun TextButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        isDestructive: Boolean,
    ) {
        // 破坏性操作用 error 色文本按钮，其余模式保持各自语气
        if (isDestructive) {
            MaterialTextButton(
                onClick = onClick,
                modifier = modifier,
                enabled = isEnabled,
                colors = MaterialButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                MaterialText(text = text)
            }
            return
        }
        if (isPrimary) {
            MaterialButton(onClick = onClick, modifier = modifier, enabled = isEnabled) {
                MaterialText(text = text)
            }
            return
        }
        MaterialTextButton(onClick = onClick, modifier = modifier, enabled = isEnabled) {
            MaterialText(text = text)
        }
    }

    @Composable
    override fun Button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
    ) {
        MaterialButton(onClick = onClick, modifier = modifier, enabled = isEnabled) {
            MaterialText(text = text)
        }
    }

    @Composable
    override fun Button(
        onClick: () -> Unit,
        modifier: Modifier,
        isEnabled: Boolean,
        isPrimary: Boolean,
        content: @Composable () -> Unit,
    ) {
        MaterialButton(onClick = onClick, modifier = modifier, enabled = isEnabled) {
            content()
        }
    }
}

// 文字按钮门面
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
) {
    LocalAppComponents.current.button.TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        isEnabled = isEnabled,
        isPrimary = isPrimary,
        isDestructive = isDestructive,
    )
}

// 实心按钮门面
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    LocalAppComponents.current.button.Button(
        text = text,
        onClick = onClick,
        modifier = modifier,
        isEnabled = isEnabled,
    )
}

// 内容按钮门面（图标等自定义内容）；COUI 分支为可形变胶囊按钮
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isPrimary: Boolean = false,
    content: @Composable () -> Unit,
) {
    LocalAppComponents.current.button.Button(
        onClick = onClick,
        modifier = modifier,
        isEnabled = isEnabled,
        isPrimary = isPrimary,
        content = content,
    )
}
