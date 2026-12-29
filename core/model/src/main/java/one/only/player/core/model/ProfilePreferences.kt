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

    fun setQuickEntries(
        entries: List<AppEntry>,
        isRecycleBinEnabled: Boolean,
    ): ProfilePreferences = replaceVisibleEntries(
        entries = entries,
        visible = visibleQuickEntries(isRecycleBinEnabled),
        rawNames = quickEntries,
        allowed = ALL_QUICK_ENTRIES,
    ) { copy(quickEntries = it) }

    fun setToolEntries(
        entries: List<AppEntry>,
        isRecycleBinEnabled: Boolean,
    ): ProfilePreferences = replaceVisibleEntries(
        entries = entries,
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

    private fun replaceVisibleEntries(
        entries: List<AppEntry>,
        visible: List<AppEntry>,
        rawNames: List<String>,
        allowed: List<AppEntry>,
        update: (List<String>) -> ProfilePreferences,
    ): ProfilePreferences {
        val visibleSet = visible.toSet()
        val reorderedVisible = entries.filter { it in allowed && it in visibleSet }.distinct()
        val missingVisible = visible.filterNot(reorderedVisible::contains)
        // 保留暂不可见（如回收站关闭）但已启用的持久化条目顺序。
        val preservedHidden = rawNames
            .mapNotNull { name -> allowed.firstOrNull { it.name == name } }
            .distinct()
            .filterNot(visibleSet::contains)
        return update((reorderedVisible + missingVisible + preservedHidden).map { it.name })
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
