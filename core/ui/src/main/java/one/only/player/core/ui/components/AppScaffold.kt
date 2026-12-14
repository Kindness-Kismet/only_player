package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold as MaterialScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.theme.CouiTheme
import one.only.player.core.model.TopBarStyle
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 顶栏模糊总开关，由 app 层根据外观设置 Provide
val LocalTopBarBlur = staticCompositionLocalOf { false }
val LocalTopBarStyle = staticCompositionLocalOf { TopBarStyle.STANDARD }

// 当前页面的顶栏 backdrop，由 AppScaffold 在模糊启用时 Provide
val LocalTopBarBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

// COUI Scaffold 的顶栏槽位自带正文源，门面据此选择原生顶栏
val LocalCouiTopBarBackdropAvailable = staticCompositionLocalOf { false }

// 页面骨架控件契约
interface AppScaffoldComponents {
    @Composable
    fun Scaffold(
        modifier: Modifier,
        topBar: @Composable () -> Unit,
        containerColor: Color,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    )
}

internal object MiuixScaffoldComponents : AppScaffoldComponents {
    // 与底栏一致的毛玻璃 Scaffold：内容捕获 backdrop，顶栏经 AppTopAppBar 采样
    @Composable
    override fun Scaffold(
        modifier: Modifier,
        topBar: @Composable () -> Unit,
        containerColor: Color,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        val shouldBlur = LocalTopBarBlur.current && isRuntimeShaderSupported()
        val surfaceColor = MiuixTheme.colorScheme.surface
        val backdrop = if (shouldBlur) {
            rememberLayerBackdrop(backgroundColor = surfaceColor)
        } else {
            null
        }
        // 切换模糊时保持组合结构，保留页面滚动与输入状态。
        CompositionLocalProvider(LocalTopBarBackdrop provides backdrop) {
            MiuixScaffold(
                modifier = modifier,
                topBar = topBar,
                containerColor = containerColor.takeOrElse { surfaceColor },
                contentWindowInsets = contentWindowInsets,
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                ) {
                    content(innerPadding)
                }
            }
        }
    }
}

internal object CouiScaffoldComponents : AppScaffoldComponents {
    @Composable
    override fun Scaffold(
        modifier: Modifier,
        topBar: @Composable () -> Unit,
        containerColor: Color,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        CouiScaffold(
            modifier = modifier,
            topBar = {
                CompositionLocalProvider(LocalCouiTopBarBackdropAvailable provides true) {
                    topBar()
                }
            },
            containerColor = containerColor.takeOrElse { CouiTheme.colorScheme.background },
            windowInsets = contentWindowInsets,
            content = content,
        )
    }
}

internal object Material3ScaffoldComponents : AppScaffoldComponents {
    @Composable
    override fun Scaffold(
        modifier: Modifier,
        topBar: @Composable () -> Unit,
        containerColor: Color,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        MaterialScaffold(
            modifier = modifier,
            topBar = topBar,
            containerColor = containerColor.takeOrElse { MaterialTheme.colorScheme.background },
            contentWindowInsets = contentWindowInsets,
            content = content,
        )
    }
}

// 页面骨架，按当前设计系统选择对应容器
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    containerColor: Color = Color.Unspecified,
    contentWindowInsets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    content: @Composable (PaddingValues) -> Unit,
) {
    LocalAppComponents.current.scaffold.Scaffold(
        modifier = modifier,
        topBar = topBar,
        containerColor = containerColor,
        contentWindowInsets = contentWindowInsets,
        content = content,
    )
}
