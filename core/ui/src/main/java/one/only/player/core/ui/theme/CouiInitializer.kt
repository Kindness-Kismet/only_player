package one.only.player.core.ui.theme

import com.itos.coui.material3.CouiMaterial3Style
import com.itos.coui.theme.Coui

// COUI 的进程级初始化，每个进程只允许调用一次
fun initializeCoui() {
    Coui.initialize(defaultStyle = CouiMaterial3Style(useHctColors = true))
}
