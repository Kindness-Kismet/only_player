package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton as MaterialRadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.Item
import com.itos.coui.radiobutton.RadioButton as CouiRadioButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.squircle.squircleClip

// 单选项契约
interface AppRadioComponents {
    @Composable
    fun RadioTextButton(
        text: String,
        isSelected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
    )
}

internal object MiuixRadioComponents : AppRadioComponents {
    @Composable
    override fun RadioTextButton(
        text: String,
        isSelected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            RadioButtonPreference(
                modifier = modifier.squircleClip(16.dp),
                title = text,
                selected = isSelected,
                radioButtonLocation = RadioButtonLocation.End,
                onClick = onClick,
            )
        }
    }
}

internal object CouiRadioComponents : AppRadioComponents {
    @Composable
    override fun RadioTextButton(
        text: String,
        isSelected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
    ) {
        Item(
            modifier = modifier,
            onClick = onClick,
            trailing = { CouiRadioButton(selected = isSelected) },
        ) {
            CouiText(text = text, kind = CouiTextKind.ItemTitle)
        }
    }
}

internal object Material3RadioComponents : AppRadioComponents {
    @Composable
    override fun RadioTextButton(
        text: String,
        isSelected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = text,
                role = AppTextRole.BODY1,
                modifier = Modifier.weight(1f),
            )
            MaterialRadioButton(selected = isSelected, onClick = null)
        }
    }
}

@Composable
fun RadioTextButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LocalAppComponents.current.radio.RadioTextButton(
        text = text,
        isSelected = isSelected,
        onClick = onClick,
        modifier = modifier,
    )
}
