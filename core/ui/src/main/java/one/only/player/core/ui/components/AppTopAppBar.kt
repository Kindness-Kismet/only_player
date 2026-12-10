package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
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

// 将居中避让边界放在视口外，使收起标题靠起始侧，同时保留正常文字宽度。
private val StartAlignedTitleBoundary = Dp.Infinity

@Composable
fun AppTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surface,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
) {
    val backdrop = LocalTopBarBackdrop.current
    val endActions: @Composable RowScope.() -> Unit = {
        navigationIcon()
        actions()
    }
    if (LocalTopBarStyle.current == TopBarStyle.HYPER_OS_4) {
        HyperOsTopAppBar(
            title = title,
            modifier = modifier,
            actions = endActions,
            scrollBehavior = scrollBehavior,
        )
        return
    }
    TopAppBar(
        title = title,
        modifier = modifier.surfaceBlur(backdrop),
        color = if (backdrop != null) Color.Transparent else color,
        navigationIconPadding = 0.dp,
        actions = endActions,
        scrollBehavior = scrollBehavior,
        centerObstructionStart = StartAlignedTitleBoundary,
    )
}

@Composable
fun AppSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    titleModifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val backdrop = LocalTopBarBackdrop.current
    val barContent: @Composable RowScope.() -> Unit = {
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = TopAppBarDefaults.TitlePadding, end = TopAppBarDefaults.TitleControlSpacing)
                .then(titleModifier),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = MiuixTheme.textStyles.title3.fontSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        navigationIcon()
        actions()
    }
    if (LocalTopBarStyle.current == TopBarStyle.HYPER_OS_4) {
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
private fun HyperOsTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    isExpandable: Boolean = true,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: ScrollBehavior? = null,
) {
    val backdrop = LocalTopBarBackdrop.current
    // 补齐玻璃顶栏的固定导航留白，按像素取整后仍与大标题同线。
    val leadingSpace = with(LocalDensity.current) {
        (
            TopAppBarDefaults.TitlePadding.roundToPx() -
                GlassTopAppBarDefaults.HorizontalPadding.roundToPx() -
                TopAppBarDefaults.TitleControlSpacing.roundToPx()
            ).toDp()
    }
    CompositionLocalProvider(LocalGlassTopBar provides true) {
        GlassTopAppBar(
            title = title,
            // 保持未滚动时的按钮材质与图标可见，标题折叠仍跟随滚动。
            isContentScrolled = true,
            modifier = modifier,
            expandable = isExpandable,
            backdrop = backdrop,
            progressiveBlur = backdrop != null,
            navigationIcon = {
                if (isExpandable) Spacer(Modifier.width(leadingSpace))
            },
            centerObstructionStart = StartAlignedTitleBoundary,
            actions = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            },
            scrollBehavior = scrollBehavior,
            buttonShadow = null,
        )
    }
}
