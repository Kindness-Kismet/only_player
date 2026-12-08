package one.only.player.core.data.remote.subtitle

import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import one.only.player.core.model.CustomSubtitleSource
import one.only.player.core.model.OnlineSubtitleLanguage
import one.only.player.core.model.OnlineSubtitlePayload
import one.only.player.core.model.OnlineSubtitleProvider
import one.only.player.core.model.OnlineSubtitleResult

@Singleton
class JsonSubtitleClient @Inject constructor() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    suspend fun searchCustom(
        source: CustomSubtitleSource,
        query: String,
        languageCode: String?,
    ): List<OnlineSubtitleResult> {
        require(source.isValid()) { "Invalid custom subtitle source" }
        val url = source.endpoint.replace("{name}", URLEncoder.encode(query, Charsets.UTF_8.name()))
        val responseBody = fetch(url).decodeToString()
        val response = try {
            Json.parseToJsonElement(responseBody)
        } catch (_: SerializationException) {
            // JSON 解析异常包含响应片段，不能沿日志链传出。
            throw SubtitleSearchFailedException("Invalid custom subtitle response")
        }
        val entries = response.atPath(source.itemsPath) as? JsonArray ?: throw SubtitleSearchFailedException("Custom subtitle results are not an array")
        return entries.mapNotNull { item ->
            val download = item.stringAt(source.downloadPath).takeIf(::isHttpsUrl) ?: return@mapNotNull null
            val title = item.stringAt(source.titlePath).takeIf(String::isNotBlank) ?: return@mapNotNull null
            val language = normalizeLanguage(item.stringAt(source.languagePath))
            OnlineSubtitleResult(
                provider = OnlineSubtitleProvider.CUSTOM,
                providerId = download,
                title = title,
                format = item.stringAt(source.formatPath).ifBlank { download.substringBefore('?').substringAfterLast('.', "") },
                languageCode = language,
                languageName = item.stringAt(source.languagePath),
                sourceName = source.name,
            )
        }.filter { matchesLanguage(it.languageCode, languageCode) }.take(MAX_RESULTS)
    }

    suspend fun fetchSubtitle(result: OnlineSubtitleResult): OnlineSubtitlePayload = SubtitlePayloadDecoder.decode(fetch(result.providerId), result.format)

    private suspend fun fetch(url: String): ByteArray {
        require(isHttpsUrl(url)) { "Subtitle API requires HTTPS" }
        return try {
            client.newCall(Request.Builder().url(url).header("User-Agent", "OnlyPlayer/1.0 (Android)").build()).awaitBody { body ->
                SubtitlePayloadDecoder.readCapped { body.byteStream().read(it) }
            }
        } catch (exception: IOException) {
            // 网络异常可能携带裸主机名，只保留故障类型。
            throw SubtitleSearchFailedException("Custom subtitle request failed: ${exception.javaClass.simpleName}")
        }
    }

    private fun JsonElement.atPath(path: String): JsonElement? {
        if (path.isBlank()) return this
        return path.split('.').fold(this as JsonElement?) { current, key ->
            when (current) {
                is JsonObject -> current[key]
                is JsonArray -> key.toIntOrNull()?.let(current::getOrNull)
                else -> null
            }
        }
    }

    private fun JsonElement.stringAt(path: String): String = if (path.isBlank()) "" else (atPath(path) as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun isHttpsUrl(value: String): Boolean = value.toHttpUrlOrNull()?.let { it.isHttps && it.username.isBlank() && it.password.isBlank() } == true

    private fun normalizeLanguage(value: String): String = when {
        "双语" in value || "雙語" in value || (("简" in value || "繁" in value) && ("英" in value || "英文" in value)) -> OnlineSubtitleLanguage.BILINGUAL_CHINESE
        "简" in value || "簡" in value -> OnlineSubtitleLanguage.SIMPLIFIED_CHINESE
        "繁" in value -> OnlineSubtitleLanguage.TRADITIONAL_CHINESE
        "英" in value -> OnlineSubtitleLanguage.ENGLISH
        else -> OnlineSubtitleLanguage.normalize(value)
    }

    private fun matchesLanguage(
        actual: String,
        requested: String?,
    ): Boolean = requested == null ||
        actual == requested ||
        (actual == OnlineSubtitleLanguage.BILINGUAL_CHINESE && requested in setOf(OnlineSubtitleLanguage.SIMPLIFIED_CHINESE, OnlineSubtitleLanguage.ENGLISH))

    private companion object {
        const val MAX_RESULTS = 60
    }
}
