package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.TopAppBar as MaterialTopAppBar
import androidx.compose.material3.TopAppBarDefaults as MaterialTopAppBarDefaults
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
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBar as CouiTopAppBar
import one.only.player.core.model.Material3TopBarStyle
import one.only.player.core.model.TopBarStyle
import one.only.player.core.ui.designsystem.LocalAppComponents
import one.only.player.core.ui.designsystem.LocalMaterial3TopBarStyle
import one.only.player.core.ui.designsystem.components.AppScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalGlassTopBar = staticCompositionLocalOf { false }

private val GlassControlSpacing = 8.dp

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

// 顶栏控件契约
interface AppTopBarComponents {
    @Composable
    fun TopAppBar(
        title: String,
        modifier: Modifier,
        color: Color,
        titlePadding: Dp,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
        scrollBehavior: AppScrollBehavior?,
    )

    @Composable
    fun SmallTopAppBar(
        title: String,
        modifier: Modifier,
        titleModifier: Modifier,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
    )
}

internal object MiuixTopBarComponents : AppTopBarComponents {
    @Composable
    override fun TopAppBar(
        title: String,
        modifier: Modifier,
        color: Color,
        titlePadding: Dp,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
        scrollBehavior: AppScrollBehavior?,
    ) {
        MiuixBlurTopAppBar(
            title = title,
            modifier = modifier,
            color = color,
            titlePadding = titlePadding,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior?.stock,
        )
    }

    @Composable
    override fun SmallTopAppBar(
        title: String,
        modifier: Modifier,
        titleModifier: Modifier,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
    ) {
        MiuixBlurSmallTopAppBar(
            title = title,
            modifier = modifier,
            titleModifier = titleModifier,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}

internal object CouiTopBarComponents : AppTopBarComponents {
    @Composable
    override fun TopAppBar(
        title: String,
        modifier: Modifier,
        color: Color,
        titlePadding: Dp,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
        scrollBehavior: AppScrollBehavior?,
    ) {
        CouiTopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }

    @Composable
    override fun SmallTopAppBar(
        title: String,
        modifier: Modifier,
        titleModifier: Modifier,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
    ) {
        CouiTopAppBar(
            title = title,
            modifier = modifier,
            titleModifier = titleModifier,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}

internal object Material3TopBarComponents : AppTopBarComponents {
    @Composable
    override fun TopAppBar(
        title: String,
        modifier: Modifier,
        color: Color,
        titlePadding: Dp,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
        scrollBehavior: AppScrollBehavior?,
    ) {
        val containerColor = color.takeOrElse { MaterialTheme.colorScheme.surface }
        val colors = MaterialTopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = containerColor,
        )
        val behavior = scrollBehavior?.material3
        when (LocalMaterial3TopBarStyle.current) {
            Material3TopBarStyle.SMALL -> MaterialTopAppBar(
                title = { MaterialText(text = title) },
                modifier = modifier,
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = behavior,
            )

            Material3TopBarStyle.MEDIUM -> MediumTopAppBar(
                title = { MaterialText(text = title) },
                modifier = modifier,
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = behavior,
            )

            Material3TopBarStyle.LARGE -> LargeTopAppBar(
                title = { MaterialText(text = title) },
                modifier = modifier,
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = behavior,
            )

            Material3TopBarStyle.CENTER_ALIGNED -> CenterAlignedTopAppBar(
                title = { MaterialText(text = title) },
                modifier = modifier,
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = behavior,
            )
        }
    }

    @Composable
    override fun SmallTopAppBar(
        title: String,
        modifier: Modifier,
        titleModifier: Modifier,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
    ) {
        MaterialTopAppBar(
            title = { MaterialText(text = title, modifier = titleModifier) },
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}

// 顶栏门面，按当前设计系统选择对应实现
@Composable
fun AppTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    titlePadding: Dp = TopAppBarDefaults.TitlePadding,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: AppScrollBehavior? = null,
) {
    LocalAppComponents.current.topAppBar.TopAppBar(
        title = title,
        modifier = modifier,
        color = color,
        titlePadding = titlePadding,
        navigationIcon = navigationIcon,
        actions = actions,
        scrollBehavior = scrollBehavior,
    )
}

// SmallTopAppBar 的毛玻璃包装
@Composable
fun AppSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    LocalAppComponents.current.topAppBar.SmallTopAppBar(
        title = title,
        modifier = modifier,
        titleModifier = titleModifier,
        navigationIcon = navigationIcon,
        actions = actions,
    )
}

// TopAppBar 的毛玻璃包装，模糊关闭时行为与 miuix TopAppBar 一致
@Composable
private fun MiuixBlurTopAppBar(
    title: String,
    modifier: Modifier,
    color: Color,
    titlePadding: Dp,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: ScrollBehavior?,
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
    if (isGlass) {
        HyperOsTopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = startControls,
            actions = endControls,
            scrollBehavior = scrollBehavior,
        )
        return
    }
    MiuixTopAppBar(
        title = title,
        modifier = modifier.surfaceBlur(backdrop),
        color = color.takeOrElse { MiuixTheme.colorScheme.surface }.let {
            if (backdrop != null) Color.Transparent else it
        },
        navigationIcon = startControls,
        actions = endControls,
        scrollBehavior = scrollBehavior,
    )
}

// COUI 顶栏依赖 Scaffold 提供的正文源；缺失时退回不带材质的标题行
@Composable
private fun CouiTopAppBar(
    title: String,
    modifier: Modifier,
    titleModifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    if (!LocalCouiTopBarBackdropAvailable.current) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            navigationIcon()
            CouiText(
                text = title,
                kind = CouiTextKind.TopBar,
                color = CouiTheme.colorScheme.onSurface,
                modifier = titleModifier,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        return
    }
    // 顶栏作用域内图标按钮统一渲染为 COUI melt ball
    CompositionLocalProvider(LocalCouiTopBarButton provides true) {
        CouiTopAppBar(
            modifier = modifier,
            title = {
                androidx.compose.foundation.layout.Box(modifier = titleModifier) {
                    CouiText(text = title, kind = CouiTextKind.TopBar)
                }
            },
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}

@Composable
private fun MiuixBlurSmallTopAppBar(
    title: String,
    modifier: Modifier,
    titleModifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val backdrop = LocalTopBarBackdrop.current
    val isGlass = LocalTopBarStyle.current == TopBarStyle.HYPER_OS_4
    val spacing = if (isGlass) GlassControlSpacing else 0.dp
    val controlPadding = if (isGlass) GlassTopAppBarDefaults.HorizontalPadding else TopAppBarDefaults.ActionIconPadding
    val barContent: @Composable RowScope.() -> Unit = {
        CenteredSmallTopBarContent(
            title = title,
            titleModifier = titleModifier,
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
    MiuixSmallTopAppBar(
        title = "",
        modifier = modifier.surfaceBlur(backdrop),
        color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
        actions = barContent,
    )
}

@Composable
private fun CenteredSmallTopBarContent(
    title: String,
    titleModifier: Modifier,
    controlPadding: Dp,
    spacing: Dp,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Layout(
        // 原生操作槽已带尾侧内边距，补齐首侧以保持标题位于顶栏中央。
        modifier = Modifier.fillMaxWidth().padding(start = controlPadding),
        content = {
            TopBarControls(spacing) { navigationIcon() }
            TopBarControls(spacing, content = actions)
            MiuixText(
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
        val sideSpace = maxOf(startControls.width, endControls.width) + TopAppBarDefaults.TitleControlSpacing.roundToPx()
        val width = constraints.maxWidth
        val centeredTitle = titleText.measure(looseConstraints.copy(maxWidth = (width - 2 * sideSpace).coerceAtLeast(0)))
        val height = maxOf(startControls.height, endControls.height, centeredTitle.height).coerceAtLeast(constraints.minHeight)
        layout(width, height) {
            startControls.placeRelative(x = 0, y = (height - startControls.height) / 2)
            centeredTitle.placeRelative(x = (width - centeredTitle.width) / 2, y = (height - centeredTitle.height) / 2)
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
