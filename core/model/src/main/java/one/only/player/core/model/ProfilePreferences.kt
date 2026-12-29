package one.only.player.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ProfilePreferences(
    val quickEntries: List<String> = DEFAULT_QUICK_ENTRIES.map { it.name },
    val toolEntries: List<String> = DEFAULT_TOOL_ENTRIES.map { it.name },
) {
    fun visibleQuickEntries(isRecycleBinEnabled: Boolean): List<AppEntry> = filterEntries(
        rawNames = quickEntries,
        allowed = ALL_QUICK_ENTRIES,
        isRecycleBinEnabled = isRecycleBinEnabled,
    )

    fun visibleToolEntries(isRecycleBinEnabled: Boolean): List<AppEntry> = filterEntries(
        rawNames = toolEntries,
        allowed = ALL_TOOL_ENTRIES,
        isRecycleBinEnabled = isRecycleBinEnabled,
    )

    fun toggleQuickEntry(entry: AppEntry): ProfilePreferences = toggleEntry(
        entry = entry,
        rawNames = quickEntries,
        allowed = ALL_QUICK_ENTRIES,
    ) { copy(quickEntries = it) }

    fun toggleToolEntry(entry: AppEntry): ProfilePreferences = toggleEntry(
        entry = entry,
        rawNames = toolEntries,
        allowed = ALL_TOOL_ENTRIES,
    ) { copy(toolEntries = it) }

    fun moveQuickEntry(
        entry: AppEntry,
        offset: Int,
        isRecycleBinEnabled: Boolean,
    ): ProfilePreferences = moveEntry(
        entry = entry,
        offset = offset,
        visible = visibleQuickEntries(isRecycleBinEnabled),
        rawNames = quickEntries,
        allowed = ALL_QUICK_ENTRIES,
    ) { copy(quickEntries = it) }

    fun moveToolEntry(
        entry: AppEntry,
        offset: Int,
        isRecycleBinEnabled: Boolean,
    ): ProfilePreferences = moveEntry(
        entry = entry,
        offset = offset,
        visible = visibleToolEntries(isRecycleBinEnabled),
        rawNames = toolEntries,
        allowed = ALL_TOOL_ENTRIES,
    ) { copy(toolEntries = it) }

    private fun toggleEntry(
        entry: AppEntry,
        rawNames: List<String>,
        allowed: List<AppEntry>,
        update: (List<String>) -> ProfilePreferences,
    ): ProfilePreferences {
        if (entry !in allowed) return this
        val current = rawNames.mapNotNull { name -> allowed.firstOrNull { it.name == name } }.distinct()
        val updated = if (entry in current) current - entry else current + entry
        return update(updated.map { it.name })
    }

    private fun moveEntry(
        entry: AppEntry,
        offset: Int,
        visible: List<AppEntry>,
        rawNames: List<String>,
        allowed: List<AppEntry>,
        update: (List<String>) -> ProfilePreferences,
    ): ProfilePreferences {
        if (offset == 0) return this
        val currentIndex = visible.indexOf(entry)
        val targetIndex = currentIndex + offset
        if (currentIndex < 0 || targetIndex !in visible.indices) return this

        val reorderedVisible = visible.toMutableList().apply {
            add(targetIndex, removeAt(currentIndex))
        }
        // 保留未显示于当前筛选条件（例如暂关回收站）的持久化条目顺序。
        val preservedHidden = rawNames
            .mapNotNull { name -> allowed.firstOrNull { it.name == name } }
            .distinct()
            .filter { it !in visible }
        return update((reorderedVisible + preservedHidden).map { it.name })
    }

    private fun filterEntries(
        rawNames: List<String>,
        allowed: List<AppEntry>,
        isRecycleBinEnabled: Boolean,
    ): List<AppEntry> = rawNames
        .mapNotNull { name -> allowed.firstOrNull { it.name == name } }
        .distinct()
        .filter { it != AppEntry.RECYCLE_BIN || isRecycleBinEnabled }

    companion object {
        val DEFAULT_QUICK_ENTRIES = listOf(
            AppEntry.PLAYLISTS,
            AppEntry.HISTORY,
            AppEntry.FAVORITES,
            AppEntry.RECYCLE_BIN,
        )
        val DEFAULT_TOOL_ENTRIES = listOf(
            AppEntry.OPEN_FILE,
            AppEntry.STREAM,
            AppEntry.EQUALIZER,
            AppEntry.VIEW_SETTINGS,
            AppEntry.SEARCH,
        )
        val ALL_QUICK_ENTRIES = listOf(
            AppEntry.PLAYLISTS,
            AppEntry.HISTORY,
            AppEntry.FAVORITES,
            AppEntry.RECYCLE_BIN,
            AppEntry.CLOUD,
            AppEntry.LOCAL,
        )
        val ALL_TOOL_ENTRIES = listOf(
            AppEntry.OPEN_FILE,
            AppEntry.STREAM,
            AppEntry.EQUALIZER,
            AppEntry.VIEW_SETTINGS,
            AppEntry.SEARCH,
        )
    }
}
