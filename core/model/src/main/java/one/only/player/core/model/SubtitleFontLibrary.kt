package one.only.player.core.model

data class SubtitleFontInfo(
    val id: String,
    val name: String,
)

data class SubtitleFontLibrary(
    val fonts: List<SubtitleFontInfo> = emptyList(),
    val selectedId: String? = null,
) {
    val selectedFont: SubtitleFontInfo? get() = fonts.find { it.id == selectedId }
}
