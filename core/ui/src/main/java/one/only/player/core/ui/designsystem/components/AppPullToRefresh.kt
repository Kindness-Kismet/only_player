package one.only.player.core.ui.designsystem.components

import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh

// 下拉刷新控件契约
interface AppPullToRefreshComponents {
    @Composable
    fun PullToRefresh(
        isRefreshing: Boolean,
        onRefresh: () -> Unit,
        modifier: Modifier,
        scrollBehavior: AppScrollBehavior?,
        refreshTexts: List<String>,
        content: @Composable () -> Unit,
    )
}

internal object MiuixPullToRefreshComponents : AppPullToRefreshComponents {
    @Composable
    override fun PullToRefresh(
        isRefreshing: Boolean,
        onRefresh: () -> Unit,
        modifier: Modifier,
        scrollBehavior: AppScrollBehavior?,
        refreshTexts: List<String>,
        content: @Composable () -> Unit,
    ) {
        MiuixPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            topAppBarScrollBehavior = scrollBehavior?.stock,
            refreshTexts = refreshTexts,
        ) {
            content()
        }
    }
}

// COUI 暂无下拉刷新控件，临时复用 Miuix 实现
internal object CouiPullToRefreshComponents : AppPullToRefreshComponents {
    @Composable
    override fun PullToRefresh(
        isRefreshing: Boolean,
        onRefresh: () -> Unit,
        modifier: Modifier,
        scrollBehavior: AppScrollBehavior?,
        refreshTexts: List<String>,
        content: @Composable () -> Unit,
    ) {
        MiuixPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            topAppBarScrollBehavior = scrollBehavior?.stock,
            color = rememberAppColors().primary,
            refreshTexts = refreshTexts,
        ) {
            content()
        }
    }
}

internal object Material3PullToRefreshComponents : AppPullToRefreshComponents {
    @Composable
    override fun PullToRefresh(
        isRefreshing: Boolean,
        onRefresh: () -> Unit,
        modifier: Modifier,
        scrollBehavior: AppScrollBehavior?,
        refreshTexts: List<String>,
        content: @Composable () -> Unit,
    ) {
        // Material3 下拉刷新无文字指示与顶栏协同参数，忽略 refreshTexts 与 scrollBehavior
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
        ) {
            content()
        }
    }
}

// 下拉刷新门面
@Composable
fun AppPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    scrollBehavior: AppScrollBehavior? = null,
    refreshTexts: List<String> = emptyList(),
    content: @Composable () -> Unit,
) {
    LocalAppComponents.current.pullToRefresh.PullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        scrollBehavior = scrollBehavior,
        refreshTexts = refreshTexts,
        content = content,
    )
}
