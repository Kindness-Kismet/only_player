package one.only.player.feature.player.ui.controls

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.extensions.copy
import one.only.player.feature.player.ui.MenuRoute
import one.only.player.feature.player.ui.PlayerControlBinding
import one.only.player.feature.player.ui.PlayerGlyph
import one.only.player.feature.player.ui.PlayerModeIcon
import one.only.player.feature.player.ui.panel.playerControlsDock
import one.only.player.feature.player.ui.panel.rememberPlayerControlsColorScheme

@Composable
internal fun ControlsTopModernView(
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    applyDock: Boolean = false,
    showButtonContainer: Boolean = true,
    title: String,
    onBackClick: () -> Unit,
    onMenuClick: () -> Unit,
    topRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    // MIUIX 复刻上游原版顶栏, 不走门面底衬与玻璃
    if (LocalDesignSystem.current == DesignSystem.MIUIX) {
        LegacyControlsTopModernView(
            modifier = modifier,
            title = title,
            onBackClick = onBackClick,
            onMenuClick = onMenuClick,
            topRightControls = topRightControls,
            bindings = bindings,
            maxVisibleControls = maxVisibleControls,
            onOpenPanel = onOpenPanel,
        )
        return
    }
    val systemBarsPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val colorScheme = rememberPlayerControlsColorScheme(applyDock = applyDock)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(systemBarsPadding.copy(bottom = 0.dp))
            .then(if (applyDock) Modifier.padding(horizontal = 12.dp, vertical = 4.dp) else Modifier)
            .then(
                if (applyDock) {
                    Modifier.playerControlsDock(
                        dark = colorScheme.isDarkTheme,
                        fallbackColor = colorScheme.dockFallbackColor,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = if (applyDock) 8.dp else 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerChromeIconButton(
            modifier = Modifier.testTag("btn_back"),
            chipContainerColor = colorScheme.chipContainerColor,
            showContainer = showButtonContainer,
            onClick = onBackClick,
        ) {
            PlayerModeIcon(
                glyph = PlayerGlyph.Back,
                contentDescription = stringResource(R.string.navigate_up),
                modifier = Modifier.size(24.dp),
                tint = contentColor,
            )
        }
        AppText(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            text = title,
            role = AppTextRole.BODY1,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        PlayerCornerControls(
            controls = topRightControls,
            bindings = bindings,
            maxVisibleControls = maxVisibleControls,
            contentColor = colorScheme.contentColor,
            chipContainerColor = colorScheme.chipContainerColor,
            showContainer = showButtonContainer,
            onOpenPanel = onOpenPanel,
        )
        PlayerChromeIconButton(
            modifier = Modifier.testTag("btn_menu"),
            chipContainerColor = colorScheme.chipContainerColor,
            showContainer = showButtonContainer,
            onClick = onMenuClick,
        ) {
            PlayerModeIcon(
                glyph = PlayerGlyph.Menu,
                contentDescription = stringResource(R.string.menu),
                modifier = Modifier.size(24.dp),
                tint = contentColor,
            )
        }
    }
}
