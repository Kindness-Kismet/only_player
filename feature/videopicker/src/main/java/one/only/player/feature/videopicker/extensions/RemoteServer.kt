package one.only.player.feature.videopicker.extensions

import java.security.MessageDigest
import one.only.player.core.model.RemoteServer

private val HEX_CHARS = "0123456789abcdef".toCharArray()

internal fun RemoteServer.remoteThumbnailCacheIdentity(): String {
    val value = listOf(
        protocol.name,
        host,
        port?.toString().orEmpty(),
        path,
        username,
        isProxyEnabled.toString(),
        proxyHost,
        proxyPort?.toString().orEmpty(),
    ).joinToString(separator = "\u0000")
    val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    val chars = CharArray(bytes.size * 2)
    for (index in bytes.indices) {
        val valueByte = bytes[index].toInt() and 0xFF
        chars[index * 2] = HEX_CHARS[valueByte ushr 4]
        chars[index * 2 + 1] = HEX_CHARS[valueByte and 0x0F]
    }
    return String(chars)
}
