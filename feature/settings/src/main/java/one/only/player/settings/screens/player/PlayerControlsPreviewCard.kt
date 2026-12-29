package one.only.player.settings.screens.player

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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

private val PreviewSkyColors = listOf(
    Color(0xFF2C3E68),
    Color(0xFF53466F),
    Color(0xFF2B2439),
)
private val PreviewOrbColor = Color(0xFFD9A8FF)
private val PreviewRidgeFar = Color(0xFF181B2A)
private val PreviewRidgeNear = Color(0xFF0E1018)
private val PreviewGlyphTint = Color.White.copy(alpha = 0.88f)
private val PreviewTileBackground = Color.White.copy(alpha = 0.12f)
private const val PREVIEW_MENU_COLUMNS = 4
private const val PREVIEW_PROGRESS_FRACTION = 0.36f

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
    val frameShape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = layout.previewWidth())
                .fillMaxWidth()
                .clip(frameShape)
                .background(Brush.linearGradient(PreviewSkyColors))
                .border(1.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.14f), frameShape)
                .testTag("preview_customize_controls")
                .semantics { contentDescription = "preview_customize_controls" },
        ) {
            CinemaPreviewBackdrop(
                isDimmed = layout == ControlsPreviewLayout.MENU,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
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
}

@Composable
private fun CinemaPreviewBackdrop(
    isDimmed: Boolean,
    modifier: Modifier = Modifier,
) {
    // 绘制抽象日落山影与上下压暗遮罩，直观检验控件叠在视频画面上的对比度。
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val layerAlpha = if (isDimmed) 0.42f else 0.72f
            val orbCenter = Offset(w * 0.72f, h * 0.34f)
            val orbRadius = minOf(w, h) * 0.16f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(PreviewOrbColor.copy(alpha = 0.42f * layerAlpha), Color.Transparent),
                    center = orbCenter,
                    radius = orbRadius * 2.1f,
                ),
                radius = orbRadius * 2.1f,
                center = orbCenter,
            )
            drawCircle(
                color = PreviewOrbColor.copy(alpha = 0.36f * layerAlpha),
                radius = orbRadius * 0.8f,
                center = orbCenter,
            )
            val farRidge = Path().apply {
                moveTo(0f, h * 0.78f)
                quadraticTo(w * 0.24f, h * 0.50f, w * 0.48f, h * 0.71f)
                quadraticTo(w * 0.74f, h * 0.90f, w, h * 0.62f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(farRidge, PreviewRidgeFar.copy(alpha = 0.82f * layerAlpha))
            val nearRidge = Path().apply {
                moveTo(0f, h * 0.86f)
                quadraticTo(w * 0.34f, h * 0.66f, w * 0.64f, h * 0.82f)
                quadraticTo(w * 0.84f, h * 0.92f, w, h * 0.74f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(nearRidge, PreviewRidgeNear.copy(alpha = 0.92f * layerAlpha))
        }
        if (isDimmed) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.36f)),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f)))),
            )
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
    ControlsPreviewLayout.PORTRAIT -> stringResource(R.string.portrait)
    ControlsPreviewLayout.LANDSCAPE -> stringResource(R.string.customize_controls_layout_landscape)
    ControlsPreviewLayout.MENU -> stringResource(R.string.customize_controls_menu)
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

    val gap = if (isPortrait) 14.dp else 24.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(areaHeight),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewCenterButton(
                imageVector = AppIcons.SkipPrevious,
                buttonSize = 24.dp,
                iconSize = 14.dp,
            )
            PreviewCenterButton(
                imageVector = AppIcons.Play,
                buttonSize = 36.dp,
                iconSize = 24.dp,
            )
            PreviewCenterButton(
                imageVector = AppIcons.SkipNext,
                buttonSize = 24.dp,
                iconSize = 14.dp,
            )
        }
    }
}

@Composable
private fun PreviewCenterButton(
    imageVector: ImageVector,
    buttonSize: Dp,
    iconSize: Dp,
) {
    Box(
        modifier = Modifier.size(buttonSize),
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
        PreviewProgressTrack(modifier = Modifier.fillMaxWidth())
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
        PreviewProgressTrack(modifier = Modifier.weight(1f))
        MiuixText(
            text = "45:00",
            color = PreviewGlyphTint.copy(alpha = 0.7f),
            style = MiuixTheme.textStyles.footnote2,
            maxLines = 1,
        )
    }
}

@Composable
private fun PreviewProgressTrack(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.height(10.dp),
    ) {
        val centerY = size.height / 2f
        val trackHeight = 3.5.dp.toPx()
        val activeX = size.width * PREVIEW_PROGRESS_FRACTION
        drawLine(
            color = Color.White.copy(alpha = 0.26f),
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = trackHeight,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.94f),
            start = Offset(0f, centerY),
            end = Offset(activeX, centerY),
            strokeWidth = trackHeight,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawCircle(
            color = Color.White,
            radius = 4.5.dp.toPx(),
            center = Offset(activeX, centerY),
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
