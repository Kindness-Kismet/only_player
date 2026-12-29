package one.only.player.navigation

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import one.only.player.core.model.AppEntry
import one.only.player.core.model.HyperOsBottomBarDefaults
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.ui.components.AppBottomBar
import one.only.player.core.ui.components.StandardBottomBarContentHeight
import one.only.player.core.ui.components.isTvDevice
import one.only.player.core.ui.components.standardBottomBarInsets
import one.only.player.core.ui.designsystem.icon
import one.only.player.core.ui.designsystem.labelRes
import one.only.player.core.ui.extensions.LocalRootBottomBarPadding
import one.only.player.core.ui.navigation.LocalIsNavEntryCovered
import top.yukonga.miuix.kmp.basic.DividerDefaults
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 根 Tab 定义，每项对应一个顶级导航目的地
enum class RootDestination(val entry: AppEntry) {
    PROFILE(AppEntry.PROFILE),
    LOCAL(AppEntry.LOCAL),
    CLOUD(AppEntry.CLOUD),
    FAVORITES(AppEntry.FAVORITES),
    HISTORY(AppEntry.HISTORY),
    PLAYLISTS(AppEntry.PLAYLISTS),
    ;

    val tag = "root_tab_${entry.name.lowercase()}"
    val labelRes = entry.labelRes

    fun icon(isSelected: Boolean): ImageVector = entry.icon(isSelected)

    companion object {
        fun forEntry(entry: AppEntry): RootDestination = entries.first { it.entry == entry }
    }
}

@Serializable
data object RootPagerRoute

@Composable
fun RootScaffold(
    rootNavigationState: RootNavigationState,
    modifier: Modifier = Modifier,
    navigationBarStyle: NavigationBarStyle = NavigationBarStyle.STANDARD,
    shouldBlurNavigationBar: Boolean = true,
    hyperOsBottomBarWidthPercent: Int = HyperOsBottomBarDefaults.DEFAULT_WIDTH_PERCENT,
    hyperOsBottomBarHeightDp: Int = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP,
    content: @Composable (RootDestination) -> Unit,
) = key(rootNavigationState.destinations) {
    // 编排变化时同步重建分页器和底栏，避免旧页数与新索引混用。
    val destinations = rootNavigationState.destinations
    LaunchedEffect(rootNavigationState) {
        snapshotFlow { rootNavigationState.pagerState.currentPage }.collect {
            rootNavigationState.syncPage()
        }
    }
    val hyperOsMinimumHeight = hyperOsBottomBarHeightDp.coerceIn(HyperOsBottomBarDefaults.heightDpRange).dp
    var hyperOsMeasuredHeight by remember(hyperOsMinimumHeight) { mutableStateOf(hyperOsMinimumHeight) }
    val bottomBarPadding = rememberRootBottomBarPadding(navigationBarStyle, hyperOsMeasuredHeight)
    val floatingBlurBackdrop = rememberRootBlurBackdrop(
        navigationBarStyle = navigationBarStyle,
        shouldBlurNavigationBar = shouldBlurNavigationBar,
    )
    val isTv = isTvDevice()
    // 底栏与分页互为兄弟节点，向上导航显式进入当前页内容。
    val pageContentFocusRequester = remember { FocusRequester() }
    val isCovered = LocalIsNavEntryCovered.current

    Box(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
            modifier = Modifier
                .fillMaxSize()
                .then(if (floatingBlurBackdrop != null) Modifier.layerBackdrop(floatingBlurBackdrop) else Modifier),
            state = rootNavigationState.pagerState,
            // 首帧只组合启动页。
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
        NavigationBarStyle.MIUIX -> navigationBarsBottom
    }
    val navigationBarHeight = when (navigationBarStyle) {
        NavigationBarStyle.STANDARD -> StandardBottomBarContentHeight + DividerDefaults.Thickness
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
    val entries = remember(destinations) { destinations.map(RootDestination::entry) }
    AppBottomBar(
        currentEntry = currentRoot.entry,
        entries = entries,
        navigationBarStyle = navigationBarStyle,
        blurBackdrop = floatingBlurBackdrop,
        modifier = modifier,
        applyWindowInsets = true,
        barTagPrefix = "root",
        hyperOsBottomBarWidthPercent = hyperOsBottomBarWidthPercent,
        hyperOsMinimumHeight = hyperOsMinimumHeight,
        onHyperOsHeightChange = onHyperOsHeightChange,
        contentFocusRequester = contentFocusRequester,
        onEntrySelected = { entry -> onTabSelected(RootDestination.forEntry(entry)) },
    )
}
