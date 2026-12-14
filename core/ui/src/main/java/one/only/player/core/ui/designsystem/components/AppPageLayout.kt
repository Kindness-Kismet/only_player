package one.only.player.core.ui.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.designsystem.LocalAppComponents

// COUI 的 Group 自带水平边距和组间距，顶部间距由页面预留
interface AppPageLayoutComponents {
    @Composable
    fun horizontalPadding(stock: Dp): Dp

    @Composable
    fun topPadding(stock: Dp): Dp

    @Composable
    fun listSpacing(stock: Dp): Dp
}

internal object MiuixPageLayoutComponents : AppPageLayoutComponents {
    @Composable
    override fun horizontalPadding(stock: Dp): Dp = stock

    @Composable
    override fun topPadding(stock: Dp): Dp = stock

    @Composable
    override fun listSpacing(stock: Dp): Dp = stock
}

internal object CouiPageLayoutComponents : AppPageLayoutComponents {
    @Composable
    override fun horizontalPadding(stock: Dp): Dp = 0.dp

    @Composable
    override fun topPadding(stock: Dp): Dp = stock

    @Composable
    override fun listSpacing(stock: Dp): Dp = 0.dp
}

internal object Material3PageLayoutComponents : AppPageLayoutComponents {
    @Composable
    override fun horizontalPadding(stock: Dp): Dp = stock

    @Composable
    override fun topPadding(stock: Dp): Dp = stock

    @Composable
    override fun listSpacing(stock: Dp): Dp = stock
}

@Composable
fun appPageHorizontalPadding(stock: Dp = 16.dp): Dp = LocalAppComponents.current.pageLayout.horizontalPadding(stock)

@Composable
fun appPageTopPadding(stock: Dp): Dp = LocalAppComponents.current.pageLayout.topPadding(stock)

@Composable
fun appListSpacing(stock: Dp): Dp = LocalAppComponents.current.pageLayout.listSpacing(stock)
