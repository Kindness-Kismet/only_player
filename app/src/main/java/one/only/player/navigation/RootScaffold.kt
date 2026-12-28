@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package one.only.player.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable
import one.only.player.core.model.HyperOsBottomBarDefaults
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.ui.R as UiR
import one.only.player.core.ui.components.isTvDevice
import one.only.player.core.ui.components.surfaceBlur
import one.only.player.core.ui.components.tvFocusRing
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.LocalRootBottomBarPadding
import one.only.player.core.ui.navigation.LocalIsNavEntryCovered
import one.only.player.ui.component.FloatingBottomBar
import one.only.player.ui.component.FloatingBottomBarItem
import one.only.player.ui.component.HyperOsBottomBar
import top.yukonga.miuix.kmp.basic.DividerDefaults
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDefaults
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 根 Tab 定义，每项对应一个顶级导航目的地
enum class RootDestination(
    val labelRes: Int,
    val tag: String,
) {
    HOME(UiR.string.tab_home, "root_tab_home"),
    CLOUD(UiR.string.tab_cloud, "root_tab_cloud"),
    FAVORITES(UiR.string.tab_favorites, "root_tab_favorites"),
    SETTINGS(UiR.string.tab_settings, "root_tab_settings"),
    ;

    fun icon(isSelected: Boolean): ImageVector = when (this) {
        HOME -> if (isSelected) AppIcons.HomeFilled else AppIcons.HomeLine
        CLOUD -> if (isSelected) AppIcons.CloudFilled else AppIcons.CloudLine
        FAVORITES -> if (isSelected) AppIcons.FavoritesFilled else AppIcons.FavoritesLine
        SETTINGS -> if (isSelected) AppIcons.SettingsFilled else AppIcons.SettingsLine
    }
}

@Serializable
data object RootPagerRoute

// 底栏与分页只渲染可见目的地，隐藏项连页面一起移除
@Composable
fun rememberVisibleRootDestinations(shouldShowCloudTab: Boolean): List<RootDestination> = remember(shouldShowCloudTab) {
    RootDestination.entries.filter { it != RootDestination.CLOUD || shouldShowCloudTab }
}

@Composable
fun RootScaffold(
    rootNavigationState: RootNavigationState,
    modifier: Modifier = Modifier,
    navigationBarStyle: NavigationBarStyle = NavigationBarStyle.STANDARD,
    shouldBlurNavigationBar: Boolean = true,
    hyperOsBottomBarWidthPercent: Int = HyperOsBottomBarDefaults.DEFAULT_WIDTH_PERCENT,
    hyperOsBottomBarHeightDp: Int = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP,
    content: @Composable (RootDestination) -> Unit,
) {
    val destinations = rootNavigationState.destinations
    LaunchedEffect(rootNavigationState) {
        snapshotFlow { rootNavigationState.pagerState.currentPage }.collect {
            rootNavigationState.syncPage()
        }
    }
    LaunchedEffect(destinations) {
        rootNavigationState.clampToDestinations()
    }
    val hyperOsMinimumHeight = hyperOsBottomBarHeightDp.coerceIn(HyperOsBottomBarDefaults.heightDpRange).dp
    var hyperOsMeasuredHeight by remember(hyperOsMinimumHeight) { mutableStateOf(hyperOsMinimumHeight) }
    val bottomBarPadding = rememberRootBottomBarPadding(navigationBarStyle, hyperOsMeasuredHeight)
    val floatingBlurBackdrop = rememberRootBlurBackdrop(
        navigationBarStyle = navigationBarStyle,
        shouldBlurNavigationBar = shouldBlurNavigationBar,
    )
    val isTv = isTvDevice()
    // 底栏 UP 的落点：底栏与分页是兄弟节点，需显式指向当前页内容容器。
    val pageContentFocusRequester = remember { FocusRequester() }
    // 内容容器为 Focusability.Always，被上层页面覆盖时须退出焦点搜索。
    val isCovered = LocalIsNavEntryCovered.current

    Box(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
            modifier = Modifier
                .fillMaxSize()
                .then(if (floatingBlurBackdrop != null) Modifier.layerBackdrop(floatingBlurBackdrop) else Modifier),
            state = rootNavigationState.pagerState,
            // 首帧只组合首页，优先显示已缓存的媒体内容。
            beyondViewportPageCount = 0,
            key = { page -> destinations[page] },
        ) { page ->
            CompositionLocalProvider(LocalRootBottomBarPadding provides bottomBarPadding) {
                if (isTv) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(pageContentFocusRequester)
                            .focusable(enabled = !isCovered),
                    ) {
                        content(destinations[page])
                    }
                } else {
                    content(destinations[page])
                }
            }
        }
        RootBottomBar(
            currentRoot = rootNavigationState.selectedDestination,
            destinations = destinations,
            navigationBarStyle = navigationBarStyle,
            floatingBlurBackdrop = floatingBlurBackdrop,
            hyperOsBottomBarWidthPercent = hyperOsBottomBarWidthPercent,
            hyperOsMinimumHeight = hyperOsMinimumHeight,
            onHyperOsHeightChange = { hyperOsMeasuredHeight = it },
            onTabSelected = rootNavigationState::animateTo,
            contentFocusRequester = if (isTv) pageContentFocusRequester else null,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
fun rememberRootBottomBarPadding(
    navigationBarStyle: NavigationBarStyle,
    hyperOsMeasuredHeight: Dp = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP.dp,
): PaddingValues {
    // 内容区底部预留系统导航栏 + 底栏高度，内容保持完整可见。
    val navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInset = when (navigationBarStyle) {
        NavigationBarStyle.STANDARD -> standardBottomBarInsets().asPaddingValues().calculateBottomPadding()
        NavigationBarStyle.HYPER_OS_4 ->
            WindowInsets.navigationBars
                .union(WindowInsets.displayCutout)
                .union(WindowInsets.captionBar)
                .asPaddingValues()
                .calculateBottomPadding()
        NavigationBarStyle.FLOATING, NavigationBarStyle.MIUIX -> navigationBarsBottom
    }
    val navigationBarHeight = when (navigationBarStyle) {
        NavigationBarStyle.STANDARD -> NAV_BAR_CONTENT_HEIGHT + DividerDefaults.Thickness
        NavigationBarStyle.FLOATING -> FLOATING_NAV_BAR_RESERVED_HEIGHT
        NavigationBarStyle.HYPER_OS_4 -> hyperOsMeasuredHeight + 22.dp
        NavigationBarStyle.MIUIX -> {
            // 最小高度和底部间距与 Miuix 0.9.4 原生悬浮栏一致。
            val bottomSpacing = if (navigationBarsBottom > 0.dp) 26.dp else 36.dp
            val captionBarBottom = WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()
            val contentHeight = FloatingNavigationBarDefaults.IconSize + FloatingNavigationBarDefaults.IconPadding * 2
            maxOf(52.dp, contentHeight + captionBarBottom) + bottomSpacing
        }
    }
    return remember(bottomInset, navigationBarHeight) {
        PaddingValues(bottom = bottomInset + navigationBarHeight)
    }
}

@Composable
fun rememberRootBlurBackdrop(
    navigationBarStyle: NavigationBarStyle,
    shouldBlurNavigationBar: Boolean,
): LayerBackdrop? {
    if (!navigationBarStyle.canBlurBackground || !shouldBlurNavigationBar || !isRuntimeShaderSupported()) return null

    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}

@Composable
fun RootBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    navigationBarStyle: NavigationBarStyle,
    floatingBlurBackdrop: Backdrop?,
    modifier: Modifier = Modifier,
    hyperOsBottomBarWidthPercent: Int = HyperOsBottomBarDefaults.DEFAULT_WIDTH_PERCENT,
    hyperOsMinimumHeight: Dp = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP.dp,
    onHyperOsHeightChange: (Dp) -> Unit = {},
    contentFocusRequester: FocusRequester? = null,
    onTabSelected: (RootDestination) -> Unit,
) {
    if (navigationBarStyle == NavigationBarStyle.HYPER_OS_4) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).union(WindowInsets.captionBar).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            HyperOsBottomBar(
                currentRoot = currentRoot,
                destinations = destinations,
                backdrop = floatingBlurBackdrop,
                minimumHeight = hyperOsMinimumHeight,
                onHeightChange = onHyperOsHeightChange,
                onTabSelected = onTabSelected,
                modifier = Modifier
                    .fillMaxWidth(hyperOsBottomBarWidthPercent.coerceIn(HyperOsBottomBarDefaults.widthPercentRange) / 100f)
                    .testTag("root_navigation_bar_hyperos4"),
            )
        }
        return
    }
    if (navigationBarStyle == NavigationBarStyle.FLOATING) {
        FloatingRootBottomBar(
            currentRoot = currentRoot,
            destinations = destinations,
            blurBackdrop = floatingBlurBackdrop,
            modifier = modifier,
            contentFocusRequester = contentFocusRequester,
            onTabSelected = onTabSelected,
        )
        return
    }

    if (navigationBarStyle == NavigationBarStyle.MIUIX) {
        MiuixFloatingRootBottomBar(
            currentRoot = currentRoot,
            destinations = destinations,
            modifier = modifier,
            onTabSelected = onTabSelected,
        )
        return
    }

    val barColor = if (floatingBlurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface
    val isTv = isTvDevice()
    val bottomBarFocusRequester = remember { FocusRequester() }
    if (isTv) {
        LaunchedEffect(Unit) { bottomBarFocusRequester.requestFocus() }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .surfaceBlur(floatingBlurBackdrop)
            .background(barColor)
            .windowInsetsPadding(standardBottomBarInsets()),
    ) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal))
                .selectableGroup(),
        ) {
            destinations.forEach { target ->
                RootNavigationBarItem(
                    destination = target,
                    isSelected = currentRoot == target,
                    focusRequester = if (currentRoot == target) bottomBarFocusRequester else null,
                    upFocusRequester = contentFocusRequester,
                    onClick = { onTabSelected(target) },
                )
            }
        }
    }
}

// 标准底栏只消费系统实际占用的空间，导航栏隐藏时最小间距为零。
@Composable
private fun standardBottomBarInsets(): WindowInsets = WindowInsets.navigationBars
    .union(WindowInsets.displayCutout)
    .union(WindowInsets.captionBar)
    .only(WindowInsetsSides.Bottom)

@Composable
private fun MiuixFloatingRootBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    modifier: Modifier = Modifier,
    onTabSelected: (RootDestination) -> Unit,
) {
    // 原生组件将 modifier 用于内部导航条，外层单独承接底部对齐。
    Box(modifier = modifier.testTag("root_navigation_bar_miuix")) {
        FloatingNavigationBar {
            destinations.forEach { target ->
                FloatingNavigationBarItem(
                    modifier = Modifier.testTag(target.tag),
                    selected = currentRoot == target,
                    onClick = { onTabSelected(target) },
                    icon = target.icon(isSelected = currentRoot == target),
                    label = stringResource(target.labelRes),
                )
            }
        }
    }
}

@Composable
private fun FloatingRootBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    blurBackdrop: Backdrop?,
    modifier: Modifier = Modifier,
    contentFocusRequester: FocusRequester? = null,
    onTabSelected: (RootDestination) -> Unit,
) {
    val navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // 仅在模糊关闭时创建空 backdrop，模糊开启时省去一层 GraphicsLayer。
    val backdrop = blurBackdrop ?: rememberLayerBackdrop()
    val selectedIndex = destinations.indexOf(currentRoot).coerceAtLeast(0)
    val isTv = isTvDevice()
    val bottomBarFocusRequester = remember { FocusRequester() }
    if (isTv) {
        LaunchedEffect(Unit) { bottomBarFocusRequester.requestFocus() }
    }

    FloatingBottomBar(
        modifier = modifier.padding(bottom = navigationBarsBottom + 12.dp),
        selectedIndex = { selectedIndex },
        onSelected = { index -> destinations.getOrNull(index)?.let(onTabSelected) },
        backdrop = backdrop,
        tabsCount = destinations.size,
        isBlurEnabled = blurBackdrop != null,
    ) {
        destinations.forEach { target ->
            val label = stringResource(target.labelRes)
            val tvFocusModifier = if (isTv) {
                Modifier
                    .then(if (currentRoot == target) Modifier.focusRequester(bottomBarFocusRequester) else Modifier)
                    .focusProperties { up = contentFocusRequester ?: FocusRequester.Default }
                    .tvFocusRing(shape = RoundedCornerShape(16.dp))
            } else {
                Modifier
            }
            FloatingBottomBarItem(
                onClick = { onTabSelected(target) },
                modifier = Modifier
                    .defaultMinSize(minWidth = 76.dp)
                    .testTag(target.tag)
                    .then(tvFocusModifier),
            ) {
                // 图标恒用 onSurface，选中态由上层 tint 采样药丸表现
                Icon(
                    imageVector = target.icon(isSelected = currentRoot == target),
                    contentDescription = label,
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = label,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RowScope.RootNavigationBarItem(
    destination: RootDestination,
    isSelected: Boolean,
    itemHeight: androidx.compose.ui.unit.Dp = NAV_BAR_CONTENT_HEIGHT,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val tint = if (isSelected) {
        MiuixTheme.colorScheme.onSurfaceContainer
    } else {
        MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.45f)
    }
    val label = stringResource(destination.labelRes)
    val tvFocusModifier = if (isTvDevice()) {
        Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties { up = upFocusRequester ?: FocusRequester.Default }
            .tvFocusRing(shape = RoundedCornerShape(12.dp))
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .height(itemHeight)
            .weight(1f)
            .testTag(destination.tag)
            .then(tvFocusModifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = destination.icon(isSelected = isSelected),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(26.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val NAV_BAR_CONTENT_HEIGHT = 72.dp
private val FLOATING_NAV_BAR_RESERVED_HEIGHT = 76.dp
