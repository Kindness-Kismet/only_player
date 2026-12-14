package one.only.player.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 极简悬浮岛首屏：按自定义 MENU 排序横向排列胶囊控件，点击触发平滑生长展开。
@Composable
internal fun MenuMiniIslandContent(
    menuControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    onNavigate: (MenuRoute) -> Unit,
    onDismiss: () -> Unit,
) {
    val tiles = bindings.resolve(menuControls)

    LazyRow(
        modifier = Modifier
            .fillMaxSize()
            .testTag("panel_menu_mini_island"),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = tiles,
            key = PlayerControlBinding::menuTestTag,
        ) { binding ->
            MiniIslandCapsuleButton(
                binding = binding,
                onClick = {
                    when (val action = binding.action) {
                        is PlayerControlAction.OpenPanel -> onNavigate(action.route)
                        is PlayerControlAction.Execute -> {
                            action.onExecute()
                            onDismiss()
                        }
                    }
                },
            )
        }
    }
}

// 全部菜单网格：由副岛展开按钮触发，一屏浏览全部自定义控件。
@Composable
internal fun MenuRootContent(
    menuControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    onNavigate: (MenuRoute) -> Unit,
    onDismiss: () -> Unit,
) {
    val tiles = bindings.resolve(menuControls)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 92.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = tiles,
            key = PlayerControlBinding::menuTestTag,
        ) { binding ->
            MenuTileButton(
                binding = binding,
                onClick = {
                    when (val action = binding.action) {
                        is PlayerControlAction.OpenPanel -> onNavigate(action.route)
                        is PlayerControlAction.Execute -> {
                            action.onExecute()
                            onDismiss()
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun MiniIslandCapsuleButton(
    binding: PlayerControlBinding,
    onClick: () -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    val contentAlpha = if (binding.isEnabled) 1f else 0.4f
    Row(
        modifier = Modifier
            .testTag(binding.menuTestTag)
            .semantics { contentDescription = binding.menuTestTag }
            .height(42.dp)
            .clip(CircleShape)
            .background(tokens.itemColor)
            .clickable(
                enabled = binding.isEnabled,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(
            imageVector = binding.icon,
            contentDescription = null,
            tint = tokens.itemContentColor.copy(alpha = contentAlpha),
            modifier = Modifier.size(18.dp),
        )
        MiuixText(
            text = binding.label,
            color = tokens.itemContentColor.copy(alpha = contentAlpha),
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuTileButton(
    binding: PlayerControlBinding,
    onClick: () -> Unit,
) {
    val tokens = rememberPlayerPanelTokens()
    val shape = RoundedCornerShape(tokens.tileCornerRadius)
    val contentAlpha = if (binding.isEnabled) 1f else 0.4f
    Column(
        modifier = Modifier
            .testTag(binding.menuTestTag)
            .semantics { contentDescription = binding.menuTestTag }
            .fillMaxWidth()
            .height(84.dp)
            .clip(shape)
            .background(tokens.itemColor)
            .clickable(
                enabled = binding.isEnabled,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PlayerModeIcon(
            glyph = binding.control.toPlayerGlyph(),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = tokens.itemContentColor.copy(alpha = contentAlpha),
        )
        Spacer(modifier = Modifier.size(6.dp))
        AppText(
            text = binding.label,
            color = tokens.itemContentColor.copy(alpha = contentAlpha),
            role = AppTextRole.FOOTNOTE1,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
