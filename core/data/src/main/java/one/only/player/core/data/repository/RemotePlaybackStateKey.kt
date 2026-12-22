package one.only.player.core.data.repository

import android.net.Uri

const val REMOTE_PLAYBACK_STATE_PREFIX = "onlyplayer://remote"
private val SUPPORTED_REMOTE_PROTOCOLS = setOf("webdav", "smb", "ftp")

// 远程播放历史条目的解析结果，字段与状态键各段一一对应
data class RemotePlaybackStateRef(
    val protocol: String,
    val serverId: Long,
    val filePath: String,
)

fun parseRemotePlaybackStateKey(key: String): RemotePlaybackStateRef? {
    val prefix = "$REMOTE_PLAYBACK_STATE_PREFIX/"
    if (!key.startsWith(prefix)) return null
    val remainder = key.removePrefix(prefix)
    val protocol = remainder.substringBefore('/', missingDelimiterValue = "")
    if (protocol !in SUPPORTED_REMOTE_PROTOCOLS) return null
    val afterProtocol = remainder.substringAfter('/', missingDelimiterValue = "")
    val serverId = afterProtocol
        .substringBefore('/', missingDelimiterValue = "")
        .toLongOrNull()
        ?.takeIf { it > 0L }
        ?: return null
    val filePath = afterProtocol.substringAfter('/', missingDelimiterValue = "")
        .takeIf { it.isNotBlank() }
        ?: return null
    return RemotePlaybackStateRef(protocol = protocol, serverId = serverId, filePath = filePath)
}

fun buildRemotePlaybackStateKey(
    remoteProtocol: String?,
    remoteServerId: Long?,
    remoteFilePath: String?,
): String? {
    val protocol = remoteProtocol?.lowercase()?.takeIf { it in SUPPORTED_REMOTE_PROTOCOLS } ?: return null
    val serverId = remoteServerId?.takeIf { it > 0L } ?: return null
    val normalizedPath = remoteFilePath.normalizeRemotePlaybackPath() ?: return null
    return "$REMOTE_PLAYBACK_STATE_PREFIX/$protocol/$serverId$normalizedPath"
}

fun buildPlaybackStateCandidates(
    originalUri: String,
    remoteProtocol: String?,
    remoteServerId: Long?,
    remoteFilePath: String?,
): List<String> {
    val stableKey = buildRemotePlaybackStateKey(
        remoteProtocol = remoteProtocol,
        remoteServerId = remoteServerId,
        remoteFilePath = remoteFilePath,
    )
    return listOfNotNull(stableKey, originalUri).distinct()
}

fun String.isRemotePlaybackStateKey(): Boolean = startsWith("$REMOTE_PLAYBACK_STATE_PREFIX/")

private fun String?.normalizeRemotePlaybackPath(): String? {
    val raw = this?.trim().orEmpty()
    if (raw.isBlank()) return null
    val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw)
    val normalized = decoded
        .replace(Regex("/+"), "/")
        .removeSuffix("/")
        .takeIf { it.isNotBlank() && it != "/" }
        ?: return null
    return if (normalized.startsWith('/')) normalized else "/$normalized"
}
