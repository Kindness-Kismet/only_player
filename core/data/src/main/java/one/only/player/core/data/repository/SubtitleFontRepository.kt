package one.only.player.core.data.repository

import android.graphics.Typeface
import android.net.Uri
import kotlinx.coroutines.flow.StateFlow
import one.only.player.core.model.SubtitleFontLibrary

interface SubtitleFontRepository {
    val state: StateFlow<ExternalSubtitleFontState>

    val source: StateFlow<ExternalSubtitleFontSource?>

    val library: StateFlow<SubtitleFontLibrary>

    suspend fun importFonts(uris: List<Uri>)

    suspend fun importDirectory(uri: Uri)

    suspend fun selectFont(id: String?)

    suspend fun removeFont(id: String)

    suspend fun clearFont()
}

data class ExternalSubtitleFontState(
    val isAvailable: Boolean = false,
    val displayName: String = "",
)

data class ExternalSubtitleFontSource(
    val fonts: List<ExternalSubtitleFontFile>,
    val revision: Long = 0L,
    val typeface: Typeface? = null,
) {
    val absolutePath: String?
        get() = fonts.firstOrNull()?.absolutePath
}

data class ExternalSubtitleFontFile(
    val displayName: String,
    val absolutePath: String,
)
