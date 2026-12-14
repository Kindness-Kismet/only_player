package one.only.player.core.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import kotlin.reflect.KClass

// 路由到页面内容的注册表，与导航宿主解耦
class AppNavRegistry {

    private val entries = mutableMapOf<KClass<*>, @Composable (NavKey) -> Unit>()

    @Suppress("UNCHECKED_CAST")
    fun <T : NavKey> screen(route: KClass<T>, content: @Composable (T) -> Unit) {
        entries[route] = { key -> content(key as T) }
    }

    @Composable
    fun Content(key: NavKey) {
        entries[key::class]?.invoke(key)
    }
}
