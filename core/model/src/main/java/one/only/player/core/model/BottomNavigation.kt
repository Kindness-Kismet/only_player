package one.only.player.core.model

import kotlinx.serialization.Serializable

// 持久化稳定名称，未知入口、重复项和已移除的启动页不能影响分页索引。
@Serializable
data class BottomNavigation(
    val order: List<String> = defaults.map { it.name },
    val startup: String = AppEntry.LOCAL.name,
) {
    val tabs: List<AppEntry>
        get() {
            val allowed = optional + FIXED_TAB
            val normalized = order
                .mapNotNull { name -> allowed.firstOrNull { it.name == name } }
                .distinct()
                .toMutableList()
            if (FIXED_TAB !in normalized) {
                normalized.add(FIXED_TAB)
            }
            if (normalized.size < MIN_TABS) {
                val fallback = optional.firstOrNull { it !in normalized } ?: AppEntry.LOCAL
                normalized.add(0, fallback)
            }
            // 超出上限时优先保留资料页，其余按配置顺序截断。
            return if (normalized.size > MAX_TABS) {
                val trimmedOptional = normalized.filter { it != FIXED_TAB }.take(MAX_TABS - 1)
                val profileIndex = normalized.indexOf(FIXED_TAB).coerceIn(0, trimmedOptional.size)
                trimmedOptional.toMutableList().apply { add(profileIndex, FIXED_TAB) }
            } else {
                normalized
            }
        }

    val startTab: AppEntry
        get() = tabs.firstOrNull { it.name == startup }
            ?: AppEntry.LOCAL.takeIf { it in tabs }
            ?: tabs.first()

    fun arrange(entries: List<AppEntry>): BottomNavigation {
        val allowed = optional + FIXED_TAB
        require(entries.size in MIN_TABS..MAX_TABS && FIXED_TAB in entries) {
            "Profile tab must stay visible in a list of two to five tabs"
        }
        require(entries.distinct() == entries && entries.all { it in allowed }) {
            "Duplicate or unsupported tab"
        }
        val start = startTab.takeIf { it in entries }
            ?: AppEntry.LOCAL.takeIf { it in entries }
            ?: entries.first()
        return BottomNavigation(entries.map { it.name }, start.name)
    }

    fun startOn(entry: AppEntry): BottomNavigation {
        require(entry in tabs) { "Startup page must be a visible tab" }
        return copy(startup = entry.name)
    }

    companion object {
        const val MIN_TABS = 2
        const val MAX_TABS = 5
        val FIXED_TAB = AppEntry.PROFILE
        val optional = listOf(AppEntry.LOCAL, AppEntry.CLOUD, AppEntry.FAVORITES, AppEntry.HISTORY, AppEntry.PLAYLISTS)
        private val defaults = listOf(AppEntry.LOCAL, AppEntry.CLOUD, AppEntry.FAVORITES, AppEntry.PROFILE)
    }
}
