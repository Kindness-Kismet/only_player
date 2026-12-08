package one.only.player.core.data.model

import one.only.player.core.model.SubtitleFontInfo

// 文件名由内容摘要生成，选择独立于集合顺序。
data class ExternalSubtitleFontMeta(
    val fonts: List<SubtitleFontInfo> = emptyList(),
    val selectedId: String? = null,
)
