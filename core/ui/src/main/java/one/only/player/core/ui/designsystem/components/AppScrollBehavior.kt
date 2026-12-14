package one.only.player.core.ui.designsystem.components

import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.CouiTopAppBarScrollBehavior
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior

// 跨设计系统的滚动行为，页面只消费 nestedScrollConnection
@Stable
class AppScrollBehavior internal constructor(
    val nestedScrollConnection: NestedScrollConnection,
    // 过渡期供 Miuix 组件（如下拉刷新）使用，COUI 化后移除
    val stock: ScrollBehavior?,
    internal val coui: CouiTopAppBarScrollBehavior?,
    internal val material3: TopAppBarScrollBehavior? = null,
)

// 滚动行为契约
interface AppScrollBehaviorComponents {
    @Composable
    fun rememberScrollBehavior(): AppScrollBehavior
}

internal object MiuixScrollBehaviorComponents : AppScrollBehaviorComponents {
    @Composable
    override fun rememberScrollBehavior(): AppScrollBehavior {
        val stock = MiuixScrollBehavior()
        return remember(stock) {
            AppScrollBehavior(
                nestedScrollConnection = stock.nestedScrollConnection,
                stock = stock,
                coui = null,
            )
        }
    }
}

internal object CouiScrollBehaviorComponents : AppScrollBehaviorComponents {
    @Composable
    override fun rememberScrollBehavior(): AppScrollBehavior {
        val coui = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        return remember(coui) {
            AppScrollBehavior(
                nestedScrollConnection = coui.state.nestedScrollConnection,
                stock = null,
                coui = coui,
            )
        }
    }
}

internal object Material3ScrollBehaviorComponents : AppScrollBehaviorComponents {
    @Composable
    override fun rememberScrollBehavior(): AppScrollBehavior {
        val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        return remember(behavior) {
            AppScrollBehavior(
                nestedScrollConnection = behavior.nestedScrollConnection,
                stock = null,
                coui = null,
                material3 = behavior,
            )
        }
    }
}

@Composable
fun rememberAppScrollBehavior(): AppScrollBehavior = LocalAppComponents.current.scrollBehavior.rememberScrollBehavior()
