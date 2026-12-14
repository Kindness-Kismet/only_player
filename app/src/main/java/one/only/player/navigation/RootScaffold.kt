package one.only.player.navigation

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar as MaterialNavigationBar
import androidx.compose.material3.NavigationBarItem as MaterialNavigationBarItem
import androidx.compose.material3.NavigationRail as MaterialNavigationRail
import androidx.compose.material3.NavigationRailItem as MaterialNavigationRailItem
import androidx.compose.material3.Text as MaterialText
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.navigation.CouiNavigationBarAction
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.navigation.NavigationBar as CouiNavigationBar
import com.itos.coui.theme.CouiTheme
import kotlinx.serialization.Serializable
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.HyperOsBottomBarDefaults
import one.only.player.core.model.Material3NavigationBarStyle
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.ui.R as UiR
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.surfaceBlur
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.LocalMaterial3NavigationBarStyle
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.core.ui.extensions.LocalRootBottomBarPadding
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
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector,
    val tag: String,
) {
    HOME(UiR.string.tab_home, AppIcons.HomeLine, AppIcons.HomeFilled, "root_tab_home"),
    CLOUD(UiR.string.tab_cloud, AppIcons.CloudLine, AppIcons.CloudFilled, "root_tab_cloud"),
    FAVORITES(UiR.string.tab_favorites, AppIcons.FavoritesLine, AppIcons.FavoritesFilled, "root_tab_favorites"),
    SETTINGS(UiR.string.tab_settings, AppIcons.SettingsLine, AppIcons.SettingsFilled, "root_tab_settings"),
}

@Serializable
data object RootPagerRoute : NavKey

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
    showHomeSearchIsland: Boolean = false,
    onHomeSearchIslandClick: () -> Unit = {},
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
    val designSystem = LocalDesignSystem.current
    val floatingBlurBackdrop = if (designSystem == DesignSystem.MIUIX) {
        rememberRootBlurBackdrop(
            navigationBarStyle = navigationBarStyle,
            shouldBlurNavigationBar = shouldBlurNavigationBar,
        )
    } else {
        null
    }
    val couiBackdrop = if (designSystem == DesignSystem.COUI) rememberCouiBackdrop() else null
    // Material3 中大窗口（600dp 起）用导航栏轨替代底栏，内容区不再预留底部栏位
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val useMaterialRail = designSystem == DesignSystem.MATERIAL3 && screenWidthDp >= 600
    // 超大窗口下内容限宽 840dp 居中于 Rail 右侧剩余空间
    val railContentExtraPadding = if (useMaterialRail) {
        ((screenWidthDp - 80 - 840).coerceAtLeast(0) / 2).dp
    } else {
        0.dp
    }

    Box(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = (if (useMaterialRail) 80.dp else 0.dp) + railContentExtraPadding,
                    end = railContentExtraPadding,
                )
                .then(
                    when {
                        couiBackdrop != null -> Modifier.couiBackdrop(couiBackdrop)
                        floatingBlurBackdrop != null -> Modifier.layerBackdrop(floatingBlurBackdrop)
                        else -> Modifier
                    },
                ),
            state = rootNavigationState.pagerState,
            // 首帧只组合首页，优先显示已缓存的媒体内容。
            beyondViewportPageCount = 0,
            key = { page -> destinations[page] },
        ) { page ->
            CompositionLocalProvider(LocalRootBottomBarPadding provides bottomBarPadding) {
                content(destinations[page])
            }
        }
        if (useMaterialRail) {
            MaterialNavigationRail(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight(),
                containerColor = rememberAppColors().surfaceContainer,
            ) {
                destinations.forEach { destination ->
                    MaterialNavigationRailItem(
                        selected = rootNavigationState.selectedDestination == destination,
                        onClick = { rootNavigationState.animateTo(destination) },
                        icon = {
                            AppIcon(
                                imageVector = if (rootNavigationState.selectedDestination == destination) {
                                    destination.selectedIcon
                                } else {
                                    destination.unselectedIcon
                                },
                                contentDescription = null,
                            )
                        },
                        label = { MaterialText(text = stringResource(destination.labelRes)) },
                        modifier = Modifier.testTag(destination.tag),
                    )
                }
            }
        } else {
            RootBottomBar(
                currentRoot = rootNavigationState.selectedDestination,
                destinations = destinations,
                navigationBarStyle = navigationBarStyle,
                floatingBlurBackdrop = floatingBlurBackdrop,
                couiBackdrop = couiBackdrop,
                hyperOsBottomBarWidthPercent = hyperOsBottomBarWidthPercent,
                hyperOsMinimumHeight = hyperOsMinimumHeight,
                onHyperOsHeightChange = { hyperOsMeasuredHeight = it },
                onTabSelected = rootNavigationState::animateTo,
                showHomeSearchIsland = showHomeSearchIsland,
                onHomeSearchIslandClick = onHomeSearchIslandClick,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
fun rememberRootBottomBarPadding(
    navigationBarStyle: NavigationBarStyle,
    hyperOsMeasuredHeight: Dp = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP.dp,
): PaddingValues {
    val designSystem = LocalDesignSystem.current
    // 内容区底部预留：系统导航栏 + 底栏高度，避免导航栏遮挡内容。
    val navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding: Dp = when {
        designSystem == DesignSystem.MATERIAL3 &&
            LocalConfiguration.current.screenWidthDp >= 600 -> 0.dp

        designSystem == DesignSystem.COUI -> {
            // COUI 胶囊高 56dp，额外预留上下间距
            navigationBarsBottom + 68.dp
        }

        designSystem == DesignSystem.MATERIAL3 -> when (LocalMaterial3NavigationBarStyle.current) {
            Material3NavigationBarStyle.STANDARD -> navigationBarsBottom + MATERIAL3_NAV_BAR_HEIGHT
            Material3NavigationBarStyle.FLOATING -> navigationBarsBottom + MATERIAL3_FLOATING_NAV_BAR_RESERVED_HEIGHT
        }

        else -> {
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
            bottomInset + navigationBarHeight
        }
    }
    return remember(bottomPadding) { PaddingValues(bottom = bottomPadding) }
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
    couiBackdrop: CouiBackdrop? = null,
    hyperOsBottomBarWidthPercent: Int = HyperOsBottomBarDefaults.DEFAULT_WIDTH_PERCENT,
    hyperOsMinimumHeight: Dp = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP.dp,
    onHyperOsHeightChange: (Dp) -> Unit = {},
    onTabSelected: (RootDestination) -> Unit,
    showHomeSearchIsland: Boolean = false,
    onHomeSearchIslandClick: () -> Unit = {},
) {
    if (LocalDesignSystem.current == DesignSystem.MATERIAL3) {
        Material3RootBottomBar(
            currentRoot = currentRoot,
            destinations = destinations,
            modifier = modifier,
            onTabSelected = onTabSelected,
        )
        return
    }
    if (LocalDesignSystem.current == DesignSystem.COUI) {
        CouiRootBottomBar(
            currentRoot = currentRoot,
            destinations = destinations,
            backdrop = couiBackdrop,
            modifier = modifier,
            onTabSelected = onTabSelected,
            showHomeSearchIsland = showHomeSearchIsland,
            onHomeSearchIslandClick = onHomeSearchIslandClick,
        )
        return
    }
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
                    onClick = { onTabSelected(target) },
                )
            }
        }
    }
}

// 标准底栏只消费系统实际占用的空间，导航栏隐藏时不补最小间距。
@Composable
private fun standardBottomBarInsets(): WindowInsets = WindowInsets.navigationBars
    .union(WindowInsets.displayCutout)
    .union(WindowInsets.captionBar)
    .only(WindowInsetsSides.Bottom)

// Material3 底栏：标准导航栏或带圆角悬浮样式
@Composable
private fun Material3RootBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    modifier: Modifier = Modifier,
    onTabSelected: (RootDestination) -> Unit,
) {
    val containerColor = rememberAppColors().surfaceContainer
    val items: @Composable RowScope.() -> Unit = {
        destinations.forEach { destination ->
            MaterialNavigationBarItem(
                selected = currentRoot == destination,
                onClick = { onTabSelected(destination) },
                icon = {
                    AppIcon(
                        imageVector = if (currentRoot == destination) {
                            destination.selectedIcon
                        } else {
                            destination.unselectedIcon
                        },
                        contentDescription = null,
                    )
                },
                label = { MaterialText(text = stringResource(destination.labelRes)) },
                modifier = Modifier.testTag(destination.tag),
            )
        }
    }
    when (LocalMaterial3NavigationBarStyle.current) {
        Material3NavigationBarStyle.STANDARD -> MaterialNavigationBar(
            modifier = modifier,
            containerColor = containerColor,
            content = items,
        )

        Material3NavigationBarStyle.FLOATING -> MaterialNavigationBar(
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(28.dp)),
            containerColor = containerColor,
            tonalElevation = 6.dp,
            windowInsets = WindowInsets(0, 0, 0, 0),
            content = items,
        )
    }
}

// COUI 底栏：API 34+ 使用浮动胶囊，低版本退回普通图标栏
@Composable
private fun CouiRootBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    backdrop: CouiBackdrop?,
    modifier: Modifier = Modifier,
    onTabSelected: (RootDestination) -> Unit,
    showHomeSearchIsland: Boolean = false,
    onHomeSearchIslandClick: () -> Unit = {},
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && backdrop != null) {
        CouiFloatingBottomBar(
            currentRoot = currentRoot,
            destinations = destinations,
            backdrop = backdrop,
            modifier = modifier,
            onTabSelected = onTabSelected,
            showHomeSearchIsland = showHomeSearchIsland,
            onHomeSearchIslandClick = onHomeSearchIslandClick,
        )
        return
    }
    CouiSimpleBottomBar(
        currentRoot = currentRoot,
        destinations = destinations,
        modifier = modifier,
        onTabSelected = onTabSelected,
    )
}

@RequiresApi(34)
@Composable
private fun CouiFloatingBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    backdrop: CouiBackdrop,
    modifier: Modifier = Modifier,
    onTabSelected: (RootDestination) -> Unit,
    showHomeSearchIsland: Boolean = false,
    onHomeSearchIslandClick: () -> Unit = {},
) {
    val renderer = remember { runCatching { CouiFloatingRenderer() }.getOrNull() }
    if (renderer == null) {
        CouiSimpleBottomBar(
            currentRoot = currentRoot,
            destinations = destinations,
            modifier = modifier,
            onTabSelected = onTabSelected,
        )
        return
    }
    val labels = destinations.map { destination -> stringResource(destination.labelRes) }
    val items = remember(destinations, labels) {
        destinations.mapIndexed { index, destination ->
            CouiNavigationItem(
                title = labels[index],
                icon = destination.unselectedIcon,
                selectedIcon = destination.selectedIcon,
            )
        }
    }
    CouiNavigationBar(
        modifier = modifier.navigationBarsPadding(),
        backdrop = backdrop,
        renderer = renderer,
        items = items,
        selectedIndex = destinations.indexOf(currentRoot).coerceAtLeast(0),
        // 主页一级页面在底栏右侧放独立搜索岛，二级页面由顶栏搜索承接
        rightAction = CouiNavigationBarAction(
            // COUI 官方搜索图标为模块内部类不可见，退回通用搜索图标
            icon = AppIcons.Search,
            contentDescription = stringResource(UiR.string.search),
            onClick = onHomeSearchIslandClick,
            visible = showHomeSearchIsland,
        ),
        onSelection = { index -> destinations.getOrNull(index)?.let(onTabSelected) },
    )
}

@Composable
private fun CouiSimpleBottomBar(
    currentRoot: RootDestination,
    destinations: List<RootDestination>,
    modifier: Modifier = Modifier,
    onTabSelected: (RootDestination) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CouiTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        destinations.forEach { destination ->
            AppIconButton(
                onClick = { onTabSelected(destination) },
                modifier = Modifier.testTag(destination.tag),
            ) {
                AppIcon(
                    imageVector = if (currentRoot == destination) destination.selectedIcon else destination.unselectedIcon,
                    contentDescription = stringResource(destination.labelRes),
                )
            }
        }
    }
}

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
                    icon = if (currentRoot == target) target.selectedIcon else target.unselectedIcon,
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
    onTabSelected: (RootDestination) -> Unit,
) {
    val navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // 仅在模糊关闭时创建空 backdrop，避免模糊开启时额外分配一层 GraphicsLayer。
    val backdrop = blurBackdrop ?: rememberLayerBackdrop()
    val selectedIndex = destinations.indexOf(currentRoot).coerceAtLeast(0)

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
            FloatingBottomBarItem(
                onClick = { onTabSelected(target) },
                modifier = Modifier
                    .defaultMinSize(minWidth = 76.dp)
                    .testTag(target.tag),
            ) {
                // 图标恒用 onSurface，选中态由上层 tint 采样药丸表现
                Icon(
                    imageVector = if (currentRoot == target) target.selectedIcon else target.unselectedIcon,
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
    onClick: () -> Unit,
) {
    val tint = if (isSelected) {
        MiuixTheme.colorScheme.onSurfaceContainer
    } else {
        MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.45f)
    }
    val label = stringResource(destination.labelRes)

    Column(
        modifier = Modifier
            .height(itemHeight)
            .weight(1f)
            .testTag(destination.tag)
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
            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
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
private val MATERIAL3_NAV_BAR_HEIGHT = 80.dp
private val MATERIAL3_FLOATING_NAV_BAR_RESERVED_HEIGHT = 96.dp
