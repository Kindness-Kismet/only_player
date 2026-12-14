package one.only.player.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors

@Composable
fun LogsSelectionContainer(
    logs: String,
    modifier: Modifier = Modifier,
) {
    SelectionContainer(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rememberAppColors().surfaceVariant)
            .padding(2.dp),
    ) {
        AppText(
            text = logs,
            fontFamily = FontFamily.Monospace,
            role = AppTextRole.BODY2,
            modifier = Modifier.padding(4.dp),
        )
    }
}
