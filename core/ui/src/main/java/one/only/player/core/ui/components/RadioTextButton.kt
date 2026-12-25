package one.only.player.core.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RadioTextButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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

// 整行保留满宽按压反馈，删除图标拥有独立圆形点击容器，互不误触。
@Composable
fun PresetDeleteOptionRow(
    text: String,
    isSelected: Boolean,
    deleteContentDescription: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    deleteButtonTestTag: String? = null,
) {
    val colorScheme = MiuixTheme.colorScheme
    val titleColor = BasicComponentDefaults.titleColor(
        color = if (isSelected) colorScheme.primary else colorScheme.onSurface,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BasicComponent(
            modifier = modifier
                .fillMaxWidth()
                .squircleClip(16.dp),
            title = text,
            titleColor = titleColor,
            insideMargin = PaddingValues(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            onClick = onClick,
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = isSelected,
                        onClick = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .then(if (deleteButtonTestTag != null) Modifier.testTag(deleteButtonTestTag) else Modifier)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colorScheme.onBackground.copy(alpha = 0.08f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = onDelete,
                            )
                            .semantics { contentDescription = deleteContentDescription },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            imageVector = AppIcons.Delete,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            },
        )
    }
}
