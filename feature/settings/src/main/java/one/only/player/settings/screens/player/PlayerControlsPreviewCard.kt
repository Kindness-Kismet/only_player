package one.only.player.settings.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.core.model.CenteredBottomTimeStyle
import one.only.player.core.model.PlayerControl
import one.only.player.core.model.PlayerControlsLayout
import one.only.player.core.model.isCentered
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.icon
import one.only.player.core.ui.extensions.id
import one.only.player.core.ui.extensions.label
import one.only.player.core.ui.extensions.playerCornerControlsCapacity
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val PreviewBackground = Color(0xFF161616)
private val PreviewGlyphTint = Color.White.copy(alpha = 0.78f)
private val PreviewTileBackground = Color.White.copy(alpha = 0.08f)
private const val PREVIEW_MENU_COLUMNS = 4

// 预览的三种视角，横竖屏只影响控制栏宽度
internal enum class ControlsPreviewLayout {
    PORTRAIT,
    LANDSCAPE,
    MENU,
}

@Composable
internal fun PlayerControlsPreviewCard(
    layout: ControlsPreviewLayout,
    topRightControls: List<PlayerControl>,
    bottomRightControls: List<PlayerControl>,
    menuControls: List<PlayerControl>,
    controlsLayout: PlayerControlsLayout = PlayerControlsLayout.CLASSIC,
    centeredBottomTimeStyle: CenteredBottomTimeStyle = CenteredBottomTimeStyle.STACKED,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = layout.previewWidth())
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(PreviewBackground)
                .testTag("preview_customize_controls")
                .semantics { contentDescription = "preview_customize_controls" }
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (layout) {
                ControlsPreviewLayout.PORTRAIT,
                ControlsPreviewLayout.LANDSCAPE,
                -> {
                    val isPortrait = layout == ControlsPreviewLayout.PORTRAIT
                    val capacity = playerCornerControlsCapacity(
                        isPortrait = isPortrait,
                        controlsLayout = controlsLayout,
                    )
                    CustomizePreviewTopBar(
                        topRightControls = topRightControls,
                        maxVisibleControls = capacity.topRight,
                    )
                    CustomizePreviewCenterArea(
                        isPortrait = isPortrait,
                        controlsLayout = controlsLayout,
                    )
                    CustomizePreviewSeekbar(
                        isSeekbarSides = controlsLayout.isCentered &&
                            centeredBottomTimeStyle == CenteredBottomTimeStyle.SEEKBAR_SIDES,
                    )
                    CustomizePreviewBottomBar(
                        controlsLayout = controlsLayout,
                        centeredBottomTimeStyle = centeredBottomTimeStyle,
                        bottomRightControls = bottomRightControls,
                        maxVisibleControls = capacity.bottomRight,
                    )
                }

                ControlsPreviewLayout.MENU -> CustomizePreviewMenu(menuControls = menuControls)
            }
        }
    }
}

// 菜单面板本身铺满宽度，竖屏窄框下同样完整展开
private fun ControlsPreviewLayout.previewWidth(): Dp = when (this) {
    ControlsPreviewLayout.PORTRAIT -> 320.dp
    ControlsPreviewLayout.LANDSCAPE, ControlsPreviewLayout.MENU -> 720.dp
}

@Composable
internal fun ControlsPreviewLayout.label(): String = when (this) {
    ControlsPreviewLayout.PORTRAIT -> stringResource(R.string.customize_controls_layout_portrait)
    ControlsPreviewLayout.LANDSCAPE -> stringResource(R.string.customize_controls_layout_landscape)
    ControlsPreviewLayout.MENU -> stringResource(R.string.customize_controls_layout_menu)
}

@Composable
private fun CustomizePreviewTopBar(
    topRightControls: List<PlayerControl>,
    maxVisibleControls: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PreviewGlyph(imageVector = AppIcons.ArrowBack)
        MiuixText(
            text = stringResource(R.string.customize_controls_preview),
            color = PreviewGlyphTint,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        PreviewCornerControls(
            controls = topRightControls,
            maxVisibleControls = maxVisibleControls,
        )
        PreviewGlyph(imageVector = AppIcons.Menu)
    }
}

@Composable
private fun CustomizePreviewCenterArea(
    isPortrait: Boolean,
    controlsLayout: PlayerControlsLayout,
) {
    val areaHeight = if (isPortrait) 88.dp else 56.dp
    if (!controlsLayout.isCentered) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(areaHeight),
        )
        return
    }

    val isPill = controlsLayout == PlayerControlsLayout.CENTERED_FLOATING_PILL
    val hasPlayCircle = controlsLayout != PlayerControlsLayout.CENTERED_MINIMAL
    val gap = when {
        isPill -> 8.dp
        isPortrait -> 14.dp
        else -> 24.dp
    }
    val rowModifier = if (isPill) {
        Modifier
            .clip(CircleShape)
            .background(Color(0xFF1B1C20).copy(alpha = 0.90f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(areaHeight),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewCenterButton(
                imageVector = AppIcons.SkipPrevious,
                buttonSize = 24.dp,
                iconSize = 14.dp,
                hasCircle = false,
                isPrimary = false,
            )
            PreviewCenterButton(
                imageVector = AppIcons.Play,
                buttonSize = if (isPill) 30.dp else 36.dp,
                iconSize = if (hasPlayCircle) 18.dp else 24.dp,
                hasCircle = hasPlayCircle,
                isPrimary = true,
                isPill = isPill,
            )
            PreviewCenterButton(
                imageVector = AppIcons.SkipNext,
                buttonSize = 24.dp,
                iconSize = 14.dp,
                hasCircle = false,
                isPrimary = false,
            )
        }
    }
}

@Composable
private fun PreviewCenterButton(
    imageVector: ImageVector,
    buttonSize: Dp,
    iconSize: Dp,
    hasCircle: Boolean,
    isPrimary: Boolean,
    isPill: Boolean = false,
) {
    val circleModifier = if (hasCircle) {
        val fillColor = when {
            isPrimary && isPill -> Color(0xFFB0BDE3).copy(alpha = 0.18f)
            isPrimary -> Color(0xFF181A20).copy(alpha = 0.80f)
            else -> Color(0xFF181A20).copy(alpha = 0.68f)
        }
        val borderColor = if (isPrimary && isPill) {
            Color(0xFFB0BDE3).copy(alpha = 0.22f)
        } else {
            Color.White.copy(alpha = 0.15f)
        }
        Modifier
            .clip(CircleShape)
            .background(fillColor)
            .border(1.dp, borderColor, CircleShape)
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .size(buttonSize)
            .then(circleModifier),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            imageVector = imageVector,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun CustomizePreviewSeekbar(isSeekbarSides: Boolean) {
    if (!isSeekbarSides) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
        )
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MiuixText(
            text = "12:34",
            color = PreviewGlyphTint,
            style = MiuixTheme.textStyles.footnote2,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
        )
        MiuixText(
            text = "45:00",
            color = PreviewGlyphTint.copy(alpha = 0.65f),
            style = MiuixTheme.textStyles.footnote2,
            maxLines = 1,
        )
    }
}

@Composable
private fun CustomizePreviewBottomBar(
    controlsLayout: PlayerControlsLayout,
    centeredBottomTimeStyle: CenteredBottomTimeStyle,
    bottomRightControls: List<PlayerControl>,
    maxVisibleControls: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!controlsLayout.isCentered) {
            PreviewGlyph(imageVector = AppIcons.Play)
            PreviewGlyph(imageVector = AppIcons.SkipPrevious)
            PreviewGlyph(imageVector = AppIcons.SkipNext)
        } else if (centeredBottomTimeStyle == CenteredBottomTimeStyle.INLINE) {
            MiuixText(
                text = "12:34 / 45:00",
                color = PreviewGlyphTint,
                style = MiuixTheme.textStyles.footnote2,
                maxLines = 1,
                modifier = Modifier.padding(start = 4.dp),
            )
        } else if (centeredBottomTimeStyle == CenteredBottomTimeStyle.STACKED) {
            Column(modifier = Modifier.padding(start = 4.dp)) {
                MiuixText(
                    text = "12:34",
                    color = PreviewGlyphTint,
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                )
                MiuixText(
                    text = "45:00",
                    color = PreviewGlyphTint.copy(alpha = 0.6f),
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        PreviewCornerControls(
            controls = bottomRightControls,
            maxVisibleControls = maxVisibleControls,
        )
    }
}

@Composable
private fun PreviewCornerControls(
    controls: List<PlayerControl>,
    maxVisibleControls: Int,
) {
    Row(
        modifier = Modifier
            .widthIn(max = PreviewControlSize * maxVisibleControls)
            .horizontalScroll(rememberScrollState()),
    ) {
        controls.forEach { control ->
            PreviewControlButton(control = control)
        }
    }
}

// 顶部呈现分段双岛首屏预览，下方保留完整网格以便对照全部菜单项顺序。
@Composable
private fun CustomizePreviewMenu(menuControls: List<PlayerControl>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomizePreviewTwinIsland(menuControls = menuControls)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            menuControls.chunked(PREVIEW_MENU_COLUMNS).forEach { rowControls ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowControls.forEach { control ->
                        PreviewMenuTile(
                            control = control,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(PREVIEW_MENU_COLUMNS - rowControls.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizePreviewTwinIsland(menuControls: List<PlayerControl>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(PreviewTileBackground)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            menuControls.forEach { control ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixIcon(
                        imageVector = control.icon(),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                    MiuixText(
                        text = control.label(),
                        color = PreviewGlyphTint,
                        style = MiuixTheme.textStyles.footnote2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(PreviewTileBackground)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixIcon(
                imageVector = AppIcons.DashBoard,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
            MiuixIcon(
                imageVector = AppIcons.Close,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun PreviewMenuTile(
    control: PlayerControl,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PreviewTileBackground)
            .testTag("preview_menu_${control.id}")
            .semantics { contentDescription = "preview_menu_${control.id}" }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MiuixIcon(
            imageVector = control.icon(),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.size(4.dp))
        MiuixText(
            text = control.label(),
            color = PreviewGlyphTint,
            style = MiuixTheme.textStyles.footnote2,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewControlButton(control: PlayerControl) {
    Box(
        modifier = Modifier
            .size(PreviewControlSize)
            .testTag("preview_control_${control.id}")
            .semantics { contentDescription = "preview_control_${control.id}" },
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            imageVector = control.icon(),
            contentDescription = control.label(),
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

private val PreviewControlSize = 32.dp

@Composable
private fun PreviewGlyph(imageVector: ImageVector) {
    MiuixIcon(
        imageVector = imageVector,
        contentDescription = null,
        tint = PreviewGlyphTint,
        modifier = Modifier
            .padding(4.dp)
            .size(18.dp),
    )
}
