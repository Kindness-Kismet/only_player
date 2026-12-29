package one.only.player.core.ui.navigation

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.LocalOwnersProvider
import androidx.navigation.compose.rememberNavController
import androidx.navigation.createGraph
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun rememberMiuixNavController(): NavHostController {
    val navigator = remember { MiuixNavigator() }
    return rememberNavController(navigator)
}

fun NavHostController.miuixBackStack(): List<NavBackStackEntry> = navigatorProvider
    .getNavigator<MiuixNavigator>("miuix")
    .backStack.value

fun NavHostController.popBackStackWithTransition(route: Any) {
    navigatorProvider.getNavigator<MiuixNavigator>("miuix").popToWithTransition {
        popBackStack(route, inclusive = false)
    }
}

@Composable
fun MiuixNavHost(
    navController: NavHostController,
    startDestination: Any,
    modifier: Modifier = Modifier,
    shouldEnablePredictiveBack: Boolean = false,
    route: KClass<*>? = null,
    typeMap: Map<KType, NavType<*>> = emptyMap(),
    builder: NavGraphBuilder.() -> Unit,
) {
    val graph = remember(navController, startDestination, route, typeMap, builder) {
        navController.createGraph(startDestination, route, typeMap, builder)
    }
    MiuixNavHost(navController, graph, modifier, shouldEnablePredictiveBack)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun MiuixNavHost(
    navController: NavHostController,
    graph: NavGraph,
    modifier: Modifier = Modifier,
    shouldEnablePredictiveBack: Boolean = false,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    navController.setViewModelStore(viewModelStoreOwner.viewModelStore)
    navController.graph = graph

    val navigator = navController.navigatorProvider.getNavigator<MiuixNavigator>("miuix")
    val displayRevision = navigator.displayRevision
    // 重建展示栈后从当前导航状态订阅，保留单步返回转场。
    val entries by key(displayRevision) { navigator.backStack.collectAsState() }
    val saveableStateHolder = rememberSaveableStateHolder()
    val gestureGate = remember { MiuixNavigationGestureGate() }
    val entryContents = remember(navController, navigator) {
        mutableMapOf<String, @Composable (NavBackStackEntry, CompositionLocalContext, Boolean) -> Unit>()
    }
    val canNavigateBack by rememberUpdatedState(entries.size > 1)
    val isPredictiveBackEnabled by rememberUpdatedState(shouldEnablePredictiveBack)
    val transitions by navigator.transitionsInProgress.collectAsState()
    LaunchedEffect(entries, transitions) {
        val activeIds = (entries + transitions).mapTo(mutableSetOf()) { it.id }
        entryContents.keys.retainAll(activeIds)
    }

    DisposableEffect(navController, lifecycleOwner) {
        navController.setLifecycleOwner(lifecycleOwner)
        onDispose {}
    }
    DisposableEffect(navigator) {
        onDispose { navigator.completeTransitions() }
    }

    if (entries.isEmpty()) return

    // 多层返回只展示目标页和当前页，中间路由不参与动画。
    val displayEntries = navigator.transitionBackStack ?: entries
    // 展示栈身份保持稳定，让离栈页面的渲染资源持续到退出完成。
    val displayBackStack = remember(displayRevision) {
        displayEntries.map<NavBackStackEntry, NavKey>(::MiuixBackStackKey).toMutableStateList()
    }
    SideEffect {
        val target = displayEntries.map<NavBackStackEntry, NavKey>(::MiuixBackStackKey)
        if (displayBackStack != target) {
            Snapshot.withMutableSnapshot {
                displayBackStack.clear()
                displayBackStack.addAll(target)
            }
        }
    }
    LaunchedEffect(navigator, displayRevision) {
        if (navigator.transitionBackStack == null) return@LaunchedEffect
        withFrameNanos {}
        navigator.completePopPreparation(displayRevision)
    }
    val swipeDismiss = if (
        shouldEnablePredictiveBack && !WindowInsets.isImeVisible && !gestureGate.isBlocked(entries.last().id)
    ) {
        NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.None
    }

    key(displayRevision) {
        NavDisplay(
            backStack = displayBackStack,
            modifier = modifier.clipToBounds(),
            onBack = { navController.popBackStack() },
            transition = NavTransitions.MiuixDefault,
            effects = NavDisplayEffects(
                cornerClipRadius = rememberNavSystemCornerRadius(),
                dimAmount = 0.5f,
                backdropColor = MiuixTheme.colorScheme.background,
            ),
        ) {
            entry<MiuixBackStackKey>(contentKey = { it.entry.id }, swipeDismiss = swipeDismiss) { key ->
                // 展示层重建时迁移同一份页面内容，避免重复注册保存状态。
                // 迁移后使用当前展示层的上下文，保持转场与主题同步。
                val content = entryContents.getOrPut(key.entry.id) {
                    movableContentOf { entry: NavBackStackEntry, locals: CompositionLocalContext, isCovered: Boolean ->
                        CompositionLocalProvider(locals) {
                            MiuixEntryContent(
                                entry = entry,
                                isCovered = isCovered,
                                navigator = navigator,
                                saveableStateHolder = saveableStateHolder,
                                gestureGate = gestureGate,
                                shouldEnablePredictiveBack = isPredictiveBackEnabled,
                                canNavigateBack = canNavigateBack,
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
                content(key.entry, currentCompositionLocalContext, entries.lastOrNull() !== key.entry)
            }
        }
    }
}

@Composable
private fun MiuixEntryContent(
    entry: NavBackStackEntry,
    isCovered: Boolean,
    navigator: MiuixNavigator,
    saveableStateHolder: SaveableStateHolder,
    gestureGate: MiuixNavigationGestureGate,
    shouldEnablePredictiveBack: Boolean,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
) {
    val lifecycleState by entry.lifecycle.currentStateAsState()
    // 离栈条目可能被转场缓存重放，生命周期结束后只返回空的 ViewModel Owner。
    if (lifecycleState == Lifecycle.State.DESTROYED || entry.lifecycle.currentState == Lifecycle.State.DESTROYED) return

    val transitionScope = LocalNavTransitionScope.current
    LaunchedEffect(navigator, entry, transitionScope) {
        snapshotFlow { transitionScope.gesture != null }.collect { hasGesture ->
            if (hasGesture && navigator.backStack.value.lastOrNull() == entry) {
                navigator.prepareForBackGesture()
            }
        }
    }
    LaunchedEffect(navigator, entry, transitionScope) {
        snapshotFlow { !transitionScope.isRunning && transitionScope.relativeDepth == 0f }
            .combine(navigator.transitionsInProgress) { isSettled, transitions ->
                isSettled && transitions.isNotEmpty()
            }
            .collect { canComplete ->
                if (
                    canComplete &&
                    navigator.transitionBackStack == null &&
                    !navigator.hasExitingEntries &&
                    !transitionScope.isRunning &&
                    transitionScope.relativeDepth == 0f &&
                    navigator.backStack.value.lastOrNull() == entry
                ) {
                    navigator.completeBackStackTransitions()
                }
            }
    }
    DisposableEffect(navigator, entry) {
        onDispose { navigator.completeTransition(entry) }
    }

    entry.LocalOwnersProvider(saveableStateHolder) {
        // 先注册宿主返回，页面内部的返回处理保持更高优先级。
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = !shouldEnablePredictiveBack && canNavigateBack,
            onBackCompleted = onNavigateBack,
        )
        CompositionLocalProvider(
            LocalMiuixEntryGestureGate provides remember(gestureGate, entry.id) {
                MiuixEntryGestureGate(gestureGate, entry.id)
            },
        ) {
            NavEntryFocusShield(isCovered = isCovered) {
                (entry.destination as MiuixNavigator.Destination).content(entry)
            }
        }
    }
}

private data class MiuixBackStackKey(val entry: NavBackStackEntry) : NavKey
