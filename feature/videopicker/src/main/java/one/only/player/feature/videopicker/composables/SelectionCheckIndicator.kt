package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.rememberAppColors

@Composable
fun SelectionCheckIndicator(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isSelected) return

    val colors = rememberAppColors()
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(colors.primary)
            .testTag("selection_check_indicator"),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            imageVector = AppIcons.Check,
            contentDescription = null,
            tint = colors.onPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}
