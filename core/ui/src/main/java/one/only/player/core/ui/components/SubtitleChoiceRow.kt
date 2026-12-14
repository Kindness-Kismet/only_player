package one.only.player.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.rememberAppColors

@Composable
fun SubtitleChoiceRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    val colors = rememberAppColors()
    val contentColor = if (isSelected) colors.onPrimary else colors.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) colors.primary else colors.surfaceContainer)
            .selectable(selected = isSelected, enabled = isEnabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            modifier = Modifier.weight(1f),
            text = title,
            color = contentColor,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (isSelected) {
            AppIcon(
                modifier = Modifier.padding(start = 12.dp).size(20.dp),
                imageVector = AppIcons.Check,
                contentDescription = null,
                tint = contentColor,
            )
        }
    }
}
