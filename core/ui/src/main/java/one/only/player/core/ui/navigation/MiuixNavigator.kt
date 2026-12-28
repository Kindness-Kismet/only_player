package one.only.player.core.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavOptions
import androidx.navigation.Navigator
import kotlinx.coroutines.flow.StateFlow

@Navigator.Name("miuix")
internal class MiuixNavigator : Navigator<MiuixNavigator.Destination>() {
    val backStack: StateFlow<List<NavBackStackEntry>>
        get() = state.backStack

    val transitionsInProgress: StateFlow<Set<NavBackStackEntry>>
        get() = state.transitionsInProgress

    val hasExitingEntries: Boolean
        get() = transitionsInProgress.value.any { transitionEntry ->
            backStack.value.none { it.id == transitionEntry.id }
        }

    var displayRevision by mutableIntStateOf(0)
        private set

    var transitionBackStack by mutableStateOf<List<NavBackStackEntry>?>(null)
        private set

    private var retainedPopEntries = emptyList<NavBackStackEntry>()

    override fun createDestination(): Destination = Destination(this) {}

    override fun navigate(
        entries: List<NavBackStackEntry>,
        navOptions: NavOptions?,
        navigatorExtras: Extras?,
    ) {
        entries.forEach(state::pushWithTransition)
    }

    override fun popBackStack(
        popUpTo: NavBackStackEntry,
        savedState: Boolean,
    ) {
        state.popWithTransition(popUpTo, savedState)
    }

    override fun onLaunchSingleTop(backStackEntry: NavBackStackEntry) {
        state.onLaunchSingleTopWithTransition(backStackEntry)
    }

    fun popToWithTransition(pop: () -> Boolean) {
        val outgoingEntry = backStack.value.lastOrNull() ?: return
        val isOutgoingInTransition = outgoingEntry in transitionsInProgress.value
        // 保留当前页的生命周期，避免批量出栈提前清理退出画面。
        if (!isOutgoingInTransition) state.prepareForTransition(outgoingEntry)
        if (!pop()) {
            if (!isOutgoingInTransition) state.markTransitionComplete(outgoingEntry)
            return
        }

        retainedPopEntries = backStack.value + outgoingEntry
        transitionBackStack = retainedPopEntries
        transitionsInProgress.value.forEach { entry ->
            if (retainedPopEntries.none { it.id == entry.id }) state.markTransitionComplete(entry)
        }
        displayRevision++
    }

    fun completePopPreparation(revision: Int) {
        if (revision == displayRevision) transitionBackStack = null
    }

    fun prepareForBackGesture() {
        backStack.value.takeLast(2).forEach(state::prepareForTransition)
    }

    fun completeTransition(entry: NavBackStackEntry) {
        if (retainedPopEntries.any { it.id == entry.id }) {
            if (transitionBackStack == null && backStack.value.none { it.id == entry.id }) {
                completeBackStackTransitions()
            }
            return
        }
        state.markTransitionComplete(entry)
    }

    fun completeBackStackTransitions() {
        val entries = backStack.value + retainedPopEntries
        retainedPopEntries = emptyList()
        // 退出页不再显示后释放保留条目，取消手势由当前页收尾。
        transitionsInProgress.value.forEach { entry ->
            if (entries.any { it.id == entry.id }) state.markTransitionComplete(entry)
        }
    }

    fun completeTransitions() {
        retainedPopEntries = emptyList()
        transitionBackStack = null
        state.transitionsInProgress.value.forEach(state::markTransitionComplete)
    }

    class Destination(
        navigator: MiuixNavigator,
        val content: @Composable (NavBackStackEntry) -> Unit,
    ) : NavDestination(navigator)
}
