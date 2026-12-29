package one.only.player.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import one.only.player.core.model.BottomNavigation
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Stable
class RootNavigationState(
    val pagerState: PagerState,
    val destinations: List<RootDestination>,
    private val coroutineScope: CoroutineScope,
    selection: MutableState<RootDestination>,
) {
    var selectedDestination by selection
        private set

    private var navigationJob: Job? = null

    fun animateTo(destination: RootDestination) {
        val targetPage = destinations.indexOf(destination)
        if (targetPage < 0 || destination == selectedDestination) return
        navigationJob?.cancel()
        selectedDestination = destination
        navigationJob = coroutineScope.launch {
            val currentJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(targetPage)
            } finally {
                if (navigationJob == currentJob && currentJob.isActive) {
                    selectedDestination = destinations[pagerState.currentPage]
                }
            }
        }
    }

    fun jumpTo(destination: RootDestination) {
        val targetPage = destinations.indexOf(destination)
        if (targetPage < 0) return
        navigationJob?.cancel()
        navigationJob = null
        selectedDestination = destination
        pagerState.requestScrollToPage(targetPage)
    }

    fun syncPage() {
        if (navigationJob?.isActive == true) return
        selectedDestination = destinations[pagerState.currentPage]
    }
}

@Composable
fun rememberRootNavigationState(navigation: BottomNavigation): RootNavigationState {
    val destinations = remember(navigation) { navigation.tabs.map(RootDestination::forEntry) }
    // 只在首次进入时读取启动页；排序与窗口重建按页面身份保留当前位置。
    val selection = rememberSaveable { mutableStateOf(RootDestination.forEntry(navigation.startTab)) }
    return key(destinations) {
        val initialPage = destinations.indexOf(selection.value).coerceAtLeast(0)
        val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { destinations.size })
        val scope = rememberCoroutineScope()
        remember(pagerState, scope) {
            RootNavigationState(pagerState, destinations, scope, selection).also {
                if (selection.value !in destinations || pagerState.currentPage != initialPage) it.jumpTo(destinations[initialPage])
            }
        }
    }
}
