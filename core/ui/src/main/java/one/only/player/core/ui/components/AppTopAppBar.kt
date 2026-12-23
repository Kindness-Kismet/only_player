package one.only.player.core.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.core.model.TopBarStyle
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalGlassTopBar = staticCompositionLocalOf { false }

// 毛玻璃表面：模糊 backdrop 后叠加 surface 蒙层，参数与底栏保持一致
@Composable
fun Modifier.surfaceBlur(
    backdrop: Backdrop?,
    shape: Shape = RectangleShape,
): Modifier {
    if (backdrop == null) return this
    return textureBlur(
        backdrop = backdrop,
        shape = shape,
        blurRadius = 25f,
        colors = BlurDefaults.blurColors(
            blendColors = listOf(
                BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(alpha = 0.8f)),
            ),
        ),
    )
}

private val GlassControlSpacing = 8.dp

@Composable
fun AppTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surface,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    onTitleDoubleClick: (() -> Unit)? = null,
) {
    val backdrop = LocalTopBarBackdrop.current
    val isGlass = LocalTopBarStyle.current == TopBarStyle.HYPER_OS_4
    val spacing = if (isGlass) GlassControlSpacing else 0.dp
    var startWidth by remember { mutableIntStateOf(0) }
    var endWidth by remember { mutableIntStateOf(0) }
    // 两侧按较宽的一组预留空间，长标题截断后仍可居中。
    val sideWidth = with(LocalDensity.current) { maxOf(startWidth, endWidth).toDp() }
    val startControls: @Composable () -> Unit = {
        Box(modifier = Modifier.widthIn(min = sideWidth)) {
            TopBarControls(spacing, Modifier.onSizeChanged { startWidth = it.width }) {
                navigationIcon()
            }
        }
    }
    val endControls: @Composable RowScope.() -> Unit = {
        Box(modifier = Modifier.widthIn(min = sideWidth), contentAlignment = Alignment.CenterEnd) {
            TopBarControls(spacing, Modifier.onSizeChanged { endWidth = it.width }, actions)
        }
    }
    Box {
        if (isGlass) {
            HyperOsTopAppBar(
                title = title,
                modifier = modifier,
                navigationIcon = startControls,
                actions = endControls,
                scrollBehavior = scrollBehavior,
            )
        } else {
            TopAppBar(
                title = title,
                modifier = modifier.surfaceBlur(backdrop),
                color = if (backdrop != null) Color.Transparent else color,
                navigationIcon = startControls,
                actions = endControls,
                scrollBehavior = scrollBehavior,
            )
        }
        // Miuix 内部标题不暴露手势入口，用透明覆盖层承接双击；避开两侧控制列，折叠带以下整行覆盖大标题。
        if (onTitleDoubleClick != null) {
            val controlPadding = if (isGlass) {
                GlassTopAppBarDefaults.HorizontalPadding
            } else {
                TopAppBarDefaults.NavigationIconPadding
            }
            val doubleTapModifier = Modifier.pointerInput(onTitleDoubleClick) {
                detectTapGestures(onDoubleTap = { onTitleDoubleClick() })
            }
            Box(
                Modifier
                    .matchParentSize()
                    .padding(start = controlPadding + sideWidth, end = controlPadding + sideWidth)
                    .then(doubleTapModifier)
                    .testTag("top_bar_title_double_tap"),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .padding(top = TopAppBarDefaults.CollapsedHeight)
                    .then(doubleTapModifier)
                    .testTag("top_bar_expanded_title_double_tap"),
            )
        }
    }
}

@Composable
fun AppSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    titleModifier: Modifier = Modifier,
    isTitleStartAligned: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val backdrop = LocalTopBarBackdrop.current
    val isGlass = LocalTopBarStyle.current == TopBarStyle.HYPER_OS_4
    val spacing = if (isGlass) GlassControlSpacing else 0.dp
    val controlPadding = if (isGlass) GlassTopAppBarDefaults.HorizontalPadding else TopAppBarDefaults.ActionIconPadding
    val barContent: @Composable RowScope.() -> Unit = {
        SmallTopBarContent(
            title = title,
            titleModifier = titleModifier,
            isTitleStartAligned = isTitleStartAligned,
            controlPadding = controlPadding,
            spacing = spacing,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
    if (isGlass) {
        HyperOsTopAppBar(
            title = "",
            modifier = modifier,
            isExpandable = false,
            actions = barContent,
        )
        return
    }
    SmallTopAppBar(
        title = "",
        modifier = modifier.surfaceBlur(backdrop),
        color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
        actions = barContent,
    )
}

@Composable
private fun SmallTopBarContent(
    title: String,
    titleModifier: Modifier,
    isTitleStartAligned: Boolean,
    controlPadding: Dp,
    spacing: Dp,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Layout(
        // 原生操作槽已带尾侧内边距，补齐首侧使两侧内容对称贴边。
        modifier = Modifier.fillMaxWidth().padding(start = controlPadding),
        content = {
            TopBarControls(spacing) { navigationIcon() }
            TopBarControls(spacing, content = actions)
            Text(
                text = title,
                modifier = titleModifier,
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = MiuixTheme.textStyles.title3.fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) { (start, end, titleText), constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val startControls = start.measure(looseConstraints)
        val endControls = end.measure(looseConstraints)
        val controlSpacing = TopAppBarDefaults.TitleControlSpacing.roundToPx()
        val width = constraints.maxWidth
        // 居左时标题紧跟导航控件；居中时两侧按较宽控件预留对称空间。
        val leadingControlsX = if (startControls.width > 0) {
            startControls.width + controlSpacing
        } else {
            TopAppBarDefaults.TitlePadding.roundToPx()
        }
        val titleMaxWidth = if (isTitleStartAligned) {
            (width - leadingControlsX - endControls.width - controlSpacing).coerceAtLeast(0)
        } else {
            (width - 2 * (maxOf(startControls.width, endControls.width) + controlSpacing)).coerceAtLeast(0)
        }
        val titleContent = titleText.measure(looseConstraints.copy(maxWidth = titleMaxWidth))
        val titleX = if (isTitleStartAligned) leadingControlsX else (width - titleContent.width) / 2
        val height = maxOf(startControls.height, endControls.height, titleContent.height).coerceAtLeast(constraints.minHeight)
        layout(width, height) {
            startControls.placeRelative(x = 0, y = (height - startControls.height) / 2)
            titleContent.placeRelative(x = titleX, y = (height - titleContent.height) / 2)
            endControls.placeRelative(x = width - endControls.width, y = (height - endControls.height) / 2)
        }
    }
}

@Composable
private fun TopBarControls(
    spacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun HyperOsTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    isExpandable: Boolean = true,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: ScrollBehavior? = null,
) {
    val backdrop = LocalTopBarBackdrop.current
    CompositionLocalProvider(LocalGlassTopBar provides true) {
        GlassTopAppBar(
            title = title,
            // 保持未滚动时的按钮材质与图标可见，标题折叠仍跟随滚动。
            isContentScrolled = true,
            modifier = modifier.surfaceBlur(backdrop),
            expandable = isExpandable,
            backgroundAlpha = { if (backdrop == null) 1f else 0f },
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            buttonShadow = null,
        )
    }
}
