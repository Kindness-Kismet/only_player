package one.only.player.feature.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.feature.player.ui.panel.FloatingPlayerPanel
import one.only.player.feature.player.ui.panel.LocalFloatingPlayerPanelState
import one.only.player.feature.player.ui.panel.rememberFloatingPlayerPanelState
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens

@Composable
fun BoxScope.OverlayView(
    modifier: Modifier = Modifier,
    shouldShow: Boolean,
    title: String,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val panelState = LocalFloatingPlayerPanelState.current ?: rememberFloatingPlayerPanelState()
    FloatingPlayerPanel(
        modifier = modifier,
        shouldShow = shouldShow,
        title = title,
        panelState = panelState,
        testTag = testTag,
        contentPadding = contentPadding,
        content = content,
    )
}

@Preview
@Composable
private fun PreviewOverlayView() {
    OnlyPlayerTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            OverlayView(title = "Selector view", shouldShow = true) {
                val tokens = rememberPlayerPanelTokens()
                AppText(
                    text = "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Lorem ipsum",
                    color = tokens.contentColor,
                )
            }
        }
    }
}
