package one.only.player.core.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

// 页面导航入口，隔离返回栈实现
class AppNavigator(
    private val backStack: NavBackStack<NavKey>,
) {

    fun navigate(route: NavKey, launchSingleTop: Boolean = false) {
        if (launchSingleTop && backStack.lastOrNull() == route) return
        backStack.add(route)
    }

    fun navigateUp() {
        if (backStack.size <= 1) return
        backStack.removeAt(backStack.lastIndex)
    }

    // 与 Nav2 一致按路由类型回退，不比较参数值
    fun popBackStack(route: NavKey, inclusive: Boolean = false) {
        val routeIndex = backStack.indexOfLast { it::class == route::class }
        if (routeIndex < 0) return
        val firstRemovedIndex = if (inclusive) routeIndex else routeIndex + 1
        repeat(backStack.size - firstRemovedIndex) {
            backStack.removeAt(backStack.lastIndex)
        }
    }
}
