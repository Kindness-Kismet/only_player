package one.only.player.core.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import one.only.player.core.ui.designsystem.AppIcons

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClickablePreferenceItem(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    isEnabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    PreferenceItem(
        title = title,
        description = description,
        value = value,
        icon = icon,
        modifier = modifier,
        isEnabled = isEnabled,
        onClick = onClick,
        onLongClick = onLongClick,
        showArrow = true,
    )
}

@Preview
@Composable
private fun ClickablePreferenceItemPreview() {
    ClickablePreferenceItem(
        title = "Title",
        description = "Description of the preference item goes here.",
        icon = AppIcons.DoubleTap,
        onClick = {},
        isEnabled = false,
    )
}
