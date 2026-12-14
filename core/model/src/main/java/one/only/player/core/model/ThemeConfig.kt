package one.only.player.core.model

enum class ThemeConfig {
    SYSTEM,
    OFF,
    ON,
}

// 由主题偏好决定实际深浅模式，SYSTEM 跟随系统
fun ThemeConfig.resolveIsDark(isSystemDarkTheme: Boolean): Boolean = when (this) {
    ThemeConfig.SYSTEM -> isSystemDarkTheme
    ThemeConfig.OFF -> false
    ThemeConfig.ON -> true
}
