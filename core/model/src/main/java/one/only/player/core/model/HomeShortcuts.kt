package one.only.player.core.model

import kotlinx.serialization.Serializable

// 名称用于持久化和控件标识，展示顺序独立于枚举序号。
enum class AppEntry {
    HOME,
    LOCAL,
    CLOUD,
    FAVORITES,
    SETTINGS,
    PLAYLISTS,
    HISTORY,
    RECYCLE_BIN,
    STREAM,
    OPEN_FILE,
    EQUALIZER,
    VIEW_SETTINGS,
    SEARCH,
    NAVIGATION,
}

@Serializable
data class HomeShortcuts(
    val pinned: List<String> = defaults.map { it.name },
) {
    fun visible(isRecycleBinEnabled: Boolean): List<AppEntry> {
        val candidates = available(isRecycleBinEnabled)
        val entries = pinned.mapNotNull { name -> candidates.find { it.name == name } }
        return (entries + defaults).distinct().take(defaults.size)
    }

    // 选中已有快捷入口时交换两格，保持同一行内不重复。
    fun assign(
        slot: Int,
        entry: AppEntry,
        isRecycleBinEnabled: Boolean,
    ): HomeShortcuts {
        val entries = visible(isRecycleBinEnabled).toMutableList()
        if (entry !in available(isRecycleBinEnabled)) return this
        val previous = entries.indexOf(entry)
        if (previous >= 0) entries[previous] = entries[slot]
        entries[slot] = entry
        return HomeShortcuts(entries.map { it.name })
    }

    companion object {
        private val defaults = listOf(AppEntry.FAVORITES, AppEntry.HISTORY, AppEntry.OPEN_FILE)
        val library = listOf(
            AppEntry.LOCAL,
            AppEntry.CLOUD,
            AppEntry.FAVORITES,
            AppEntry.HISTORY,
            AppEntry.PLAYLISTS,
            AppEntry.RECYCLE_BIN,
        )
        val tools = listOf(
            AppEntry.OPEN_FILE,
            AppEntry.STREAM,
            AppEntry.EQUALIZER,
            AppEntry.VIEW_SETTINGS,
            AppEntry.SEARCH,
            AppEntry.SETTINGS,
        )

        fun available(isRecycleBinEnabled: Boolean): List<AppEntry> = (library + tools).filter {
            it != AppEntry.RECYCLE_BIN || isRecycleBinEnabled
        }
    }
}
