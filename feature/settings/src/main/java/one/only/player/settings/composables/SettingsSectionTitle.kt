package one.only.player.settings.composables

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.components.ListSectionTitle

@Composable
internal fun SettingsSectionTitle(text: String) {
    ListSectionTitle(
        modifier = Modifier.fillMaxWidth().semantics { heading() },
        text = text,
        contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp),
    )
}
