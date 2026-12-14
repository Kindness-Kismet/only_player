package one.only.player.core.ui.designsystem.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.itos.coui.segmentbutton.SegmentedControl
import one.only.player.core.ui.designsystem.LocalAppComponents
import top.yukonga.miuix.kmp.basic.TabRowWithContour

// 分段选择控件契约
interface AppTabRowComponents {
    @Composable
    fun TabRow(
        tabs: List<String>,
        selectedIndex: Int,
        onTabSelected: (Int) -> Unit,
        modifier: Modifier,
    )
}

internal object MiuixTabRowComponents : AppTabRowComponents {
    @Composable
    override fun TabRow(
        tabs: List<String>,
        selectedIndex: Int,
        onTabSelected: (Int) -> Unit,
        modifier: Modifier,
    ) {
        TabRowWithContour(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier,
        )
    }
}

internal object Material3TabRowComponents : AppTabRowComponents {
    @Composable
    override fun TabRow(
        tabs: List<String>,
        selectedIndex: Int,
        onTabSelected: (Int) -> Unit,
        modifier: Modifier,
    ) {
        MaterialTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier,
        )
    }
}

internal object CouiTabRowComponents : AppTabRowComponents {
    @Composable
    override fun TabRow(
        tabs: List<String>,
        selectedIndex: Int,
        onTabSelected: (Int) -> Unit,
        modifier: Modifier,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            CouiTabRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onTabSelected = onTabSelected,
                modifier = modifier,
            )
            return
        }
        MaterialTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier,
        )
    }
}

@RequiresApi(34)
@Composable
private fun CouiTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier,
) {
    SegmentedControl(
        modifier = modifier,
        labels = tabs,
        selectedIndex = selectedIndex.coerceIn(tabs.indices),
        onSelected = onTabSelected,
    )
}

@Composable
private fun MaterialTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier,
) {
    val safeSelectedIndex = if (tabs.isEmpty()) -1 else selectedIndex.coerceIn(tabs.indices)
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        tabs.forEachIndexed { index, label ->
            SegmentedButton(
                selected = index == safeSelectedIndex,
                onClick = { onTabSelected(index) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
            ) {
                MaterialText(text = label, maxLines = 1, softWrap = false)
            }
        }
    }
}

// 分段选择门面：MATERIAL3 用 Material3 分段，MIUIX 用 Miuix，COUI 在 API 34+ 用原生分段，低版本回退 Material3
@Composable
fun AppTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LocalAppComponents.current.tabRow.TabRow(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onTabSelected = onTabSelected,
        modifier = modifier,
    )
}
