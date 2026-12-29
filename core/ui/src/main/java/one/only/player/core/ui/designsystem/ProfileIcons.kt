package one.only.player.core.ui.designsystem

import androidx.compose.ui.graphics.vector.ImageVector

// 与 Solar Icons 线稿和双色填充规范保持一致，避免手改自动生成的 AppIcons.kt。
internal object ProfileIcons {
    val Line: ImageVector by lazy {
        vectorIcon(
            name = "ProfileIcons.Line",
            paths = listOf(
                strokePath("M8,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z", width = 1.83f),
                strokePath("M4.5 18.5C4.5 15.6 7.86 13.75 12 13.75C16.14 13.75 19.5 15.6 19.5 18.5C19.5 20.0 17.6 21 12 21C6.4 21 4.5 20.0 4.5 18.5Z", width = 1.83f, alpha = 0.5f),
            ),
            scale = 0.92f,
        )
    }

    val Filled: ImageVector by lazy {
        vectorIcon(
            name = "ProfileIcons.Filled",
            paths = listOf(
                fillPath("M8,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z"),
                fillPath("M4.5 18.5C4.5 15.4 7.86 13.5 12 13.5C16.14 13.5 19.5 15.4 19.5 18.5C19.5 20.1 17.6 21.2 12 21.2C6.4 21.2 4.5 20.1 4.5 18.5Z", alpha = 0.5f),
            ),
            scale = 0.92f,
        )
    }
}
