package one.only.player.core.ui.designsystem.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.TextField as MaterialTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.itos.coui.textfield.TextField as CouiTextField
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField

// 输入框控件契约
interface AppTextFieldComponents {
    @Composable
    fun TextField(
        state: TextFieldState,
        modifier: Modifier,
        label: String?,
        singleLine: Boolean,
        isEnabled: Boolean,
        useLabelAsPlaceholder: Boolean,
        inputTransformation: InputTransformation?,
        outputTransformation: OutputTransformation?,
        keyboardOptions: KeyboardOptions,
        onKeyboardAction: KeyboardActionHandler?,
        trailingIcon: (@Composable () -> Unit)?,
    )
}

internal object MiuixTextFieldComponents : AppTextFieldComponents {
    @Composable
    override fun TextField(
        state: TextFieldState,
        modifier: Modifier,
        label: String?,
        singleLine: Boolean,
        isEnabled: Boolean,
        useLabelAsPlaceholder: Boolean,
        inputTransformation: InputTransformation?,
        outputTransformation: OutputTransformation?,
        keyboardOptions: KeyboardOptions,
        onKeyboardAction: KeyboardActionHandler?,
        trailingIcon: (@Composable () -> Unit)?,
    ) {
        MiuixTextField(
            state = state,
            modifier = modifier,
            label = label.orEmpty(),
            useLabelAsPlaceholder = useLabelAsPlaceholder,
            enabled = isEnabled,
            inputTransformation = inputTransformation,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
            outputTransformation = outputTransformation,
            trailingIcon = trailingIcon,
        )
    }
}

internal object CouiTextFieldComponents : AppTextFieldComponents {
    @Composable
    override fun TextField(
        state: TextFieldState,
        modifier: Modifier,
        label: String?,
        singleLine: Boolean,
        isEnabled: Boolean,
        useLabelAsPlaceholder: Boolean,
        inputTransformation: InputTransformation?,
        outputTransformation: OutputTransformation?,
        keyboardOptions: KeyboardOptions,
        onKeyboardAction: KeyboardActionHandler?,
        trailingIcon: (@Composable () -> Unit)?,
    ) {
        CouiTextField(
            modifier = modifier,
            state = state,
            enabled = isEnabled,
            minLines = 1,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            inputTransformation = inputTransformation,
            outputTransformation = outputTransformation,
            title = label.takeIf { !useLabelAsPlaceholder },
            placeholder = label.takeIf { useLabelAsPlaceholder },
        )
    }
}

internal object Material3TextFieldComponents : AppTextFieldComponents {
    @Composable
    override fun TextField(
        state: TextFieldState,
        modifier: Modifier,
        label: String?,
        singleLine: Boolean,
        isEnabled: Boolean,
        useLabelAsPlaceholder: Boolean,
        inputTransformation: InputTransformation?,
        outputTransformation: OutputTransformation?,
        keyboardOptions: KeyboardOptions,
        onKeyboardAction: KeyboardActionHandler?,
        trailingIcon: (@Composable () -> Unit)?,
    ) {
        MaterialTextField(
            state = state,
            modifier = modifier,
            enabled = isEnabled,
            label = if (useLabelAsPlaceholder) {
                null
            } else {
                label?.let { text -> { MaterialText(text = text) } }
            },
            placeholder = if (useLabelAsPlaceholder) {
                label?.let { text -> { MaterialText(text = text) } }
            } else {
                null
            },
            inputTransformation = inputTransformation,
            outputTransformation = outputTransformation,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            trailingIcon = trailingIcon,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
        )
    }
}

// 输入框门面，状态由调用方持有
@Composable
fun AppTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    isEnabled: Boolean = true,
    useLabelAsPlaceholder: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    LocalAppComponents.current.textField.TextField(
        state = state,
        modifier = modifier,
        label = label,
        singleLine = singleLine,
        isEnabled = isEnabled,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        trailingIcon = trailingIcon,
    )
}
