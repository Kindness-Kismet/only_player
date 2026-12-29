package one.only.player.core.ui.designsystem

import androidx.compose.ui.graphics.vector.ImageVector

// 参考外框与顶/底栏横线双色调设计，区分顶栏样式与底栏样式图标。
object BarStyleIcons {
    val TopBar: ImageVector by lazy {
        vectorIcon(
            name = "BarStyleIcons.TopBar",
            paths = listOf(
                strokePath("M9 2.5H15Q22 2.5 22 9.5V14.5Q22 21.5 15 21.5H9Q2 21.5 2 14.5V9.5Q2 2.5 9 2.5Z", width = 1.8f, alpha = 0.5f),
                strokePath("M3 8.5H21", width = 1.8f),
            ),
            scale = 0.9f,
        )
    }

    val BottomBar: ImageVector by lazy {
        vectorIcon(
            name = "BarStyleIcons.BottomBar",
            paths = listOf(
                strokePath("M9 2.5H15Q22 2.5 22 9.5V14.5Q22 21.5 15 21.5H9Q2 21.5 2 14.5V9.5Q2 2.5 9 2.5Z", width = 1.8f, alpha = 0.5f),
                strokePath("M3 15.5H21", width = 1.8f),
            ),
            scale = 0.9f,
        )
    }
}
