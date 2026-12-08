package one.only.player.core.model

import java.net.URI
import kotlinx.serialization.Serializable

@Serializable
data class CustomSubtitleSource(
    val id: String,
    val name: String,
    val endpoint: String,
    val itemsPath: String = "data",
    val titlePath: String = "name",
    val downloadPath: String = "url",
    val languagePath: String = "language",
    val formatPath: String = "ext",
    val isEnabled: Boolean = true,
) {
    fun isValid(): Boolean {
        if (id.isBlank() || name.isBlank() || "{name}" !in endpoint) return false
        val uri = runCatching { URI(endpoint.replace("{name}", "video")) }.getOrNull() ?: return false
        return uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && titlePath.isNotBlank() && downloadPath.isNotBlank()
    }
}
