package one.only.player.core.model

import kotlinx.serialization.Serializable

// 持久化稳定名称，未知入口、重复项和已移除的启动页不能影响分页索引。
@Serializable
data class BottomNavigation(
    val order: List<String> = defaults.map { it.name },
    val startup: String = AppEntry.HOME.name,
) {
    val tabs: List<AppEntry>
        get() {
            val others = order
                .mapNotNull { name -> optional.firstOrNull { it.name == name } }
                .distinct()
                .take(MAX_TABS - 1)
                .ifEmpty { listOf(AppEntry.LOCAL) }
            return listOf(AppEntry.HOME) + others
        }

    val startTab: AppEntry
        get() = tabs.firstOrNull { it.name == startup } ?: AppEntry.HOME

    fun arrange(entries: List<AppEntry>): BottomNavigation {
        require(entries.size in MIN_TABS..MAX_TABS && entries.first() == AppEntry.HOME) {
            "Home must lead a list of two to five tabs"
        }
        require(entries.distinct() == entries && entries.drop(1).all { it in optional }) {
            "Duplicate or unsupported tab"
        }
        val start = startTab.takeIf { it in entries } ?: AppEntry.HOME
        return BottomNavigation(entries.map { it.name }, start.name)
    }

    fun startOn(entry: AppEntry): BottomNavigation {
        require(entry in tabs) { "Startup page must be a visible tab" }
        return copy(startup = entry.name)
    }

    companion object {
        const val MIN_TABS = 2
        const val MAX_TABS = 5
        val optional = listOf(AppEntry.LOCAL, AppEntry.CLOUD, AppEntry.FAVORITES, AppEntry.HISTORY, AppEntry.PLAYLISTS)
        private val defaults = listOf(AppEntry.HOME, AppEntry.LOCAL, AppEntry.CLOUD, AppEntry.FAVORITES)
    }
}
