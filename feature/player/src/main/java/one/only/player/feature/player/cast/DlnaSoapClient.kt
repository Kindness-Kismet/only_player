package one.only.player.feature.player.cast

import android.util.Xml
import java.io.IOException
import java.io.StringReader
import java.util.Locale
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser

// UPnP AVTransport:1 与 RenderingControl:1 SOAP 协议客户端。
class DlnaSoapClient(
    private val httpClient: OkHttpClient = defaultSoapHttpClient(),
) {
    data class PositionInfo(
        val positionMs: Long,
        val durationMs: Long,
    )

    fun setAvTransportUri(
        device: CastDevice,
        mediaUrl: String,
        title: String,
        mimeType: String,
        durationMs: Long = 0L,
    ) {
        val didl = buildDidlLiteMetadata(
            mediaUrl = mediaUrl,
            title = title,
            mimeType = mimeType,
            durationMs = durationMs,
        )
        val args = buildString {
            append("<InstanceID>0</InstanceID>")
            append("<CurrentURI>").append(escapeXml(mediaUrl)).append("</CurrentURI>")
            append("<CurrentURIMetaData>").append(escapeXml(didl)).append("</CurrentURIMetaData>")
        }
        invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "SetAVTransportURI",
            argumentsXml = args,
        )
    }

    fun play(device: CastDevice) {
        invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "Play",
            argumentsXml = "<InstanceID>0</InstanceID><Speed>1</Speed>",
        )
    }

    fun pause(device: CastDevice) {
        invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "Pause",
            argumentsXml = "<InstanceID>0</InstanceID>",
        )
    }

    fun stop(device: CastDevice) {
        invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "Stop",
            argumentsXml = "<InstanceID>0</InstanceID>",
        )
    }

    fun seek(
        device: CastDevice,
        positionMs: Long,
    ) {
        val target = formatDlnaTime(positionMs)
        val args = "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>$target</Target>"
        invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "Seek",
            argumentsXml = args,
        )
    }

    fun getPositionInfo(device: CastDevice): PositionInfo {
        val responseXml = invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "GetPositionInfo",
            argumentsXml = "<InstanceID>0</InstanceID>",
        )
        val values = extractTagValues(responseXml, setOf("RelTime", "TrackDuration"))
        return PositionInfo(
            positionMs = parseDlnaTimeMs(values["RelTime"]),
            durationMs = parseDlnaTimeMs(values["TrackDuration"]),
        )
    }

    fun getTransportState(device: CastDevice): CastTransportState {
        val responseXml = invokeSoap(
            controlUrl = device.avTransportControlUrl,
            serviceType = SERVICE_AV_TRANSPORT,
            action = "GetTransportInfo",
            argumentsXml = "<InstanceID>0</InstanceID>",
        )
        val state = extractTagValues(responseXml, setOf("CurrentTransportState"))["CurrentTransportState"]
            ?.uppercase(Locale.ROOT)
            .orEmpty()
        return when (state) {
            "PLAYING" -> CastTransportState.PLAYING
            "PAUSED_PLAYBACK", "PAUSED_RECORDING" -> CastTransportState.PAUSED
            "TRANSITIONING" -> CastTransportState.BUFFERING
            else -> CastTransportState.STOPPED
        }
    }

    fun getVolume(device: CastDevice): Int? {
        val controlUrl = device.renderingControlUrl ?: return null
        val responseXml = invokeSoap(
            controlUrl = controlUrl,
            serviceType = SERVICE_RENDERING_CONTROL,
            action = "GetVolume",
            argumentsXml = "<InstanceID>0</InstanceID><Channel>Master</Channel>",
        )
        return extractTagValues(responseXml, setOf("CurrentVolume"))["CurrentVolume"]
            ?.toIntOrNull()
            ?.coerceIn(0, 100)
    }

    fun setVolume(
        device: CastDevice,
        volume: Int,
    ) {
        val controlUrl = device.renderingControlUrl ?: return
        val clamped = volume.coerceIn(0, 100)
        invokeSoap(
            controlUrl = controlUrl,
            serviceType = SERVICE_RENDERING_CONTROL,
            action = "SetVolume",
            argumentsXml = "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredVolume>$clamped</DesiredVolume>",
        )
    }

    fun getMute(device: CastDevice): Boolean? {
        val controlUrl = device.renderingControlUrl ?: return null
        val responseXml = invokeSoap(
            controlUrl = controlUrl,
            serviceType = SERVICE_RENDERING_CONTROL,
            action = "GetMute",
            argumentsXml = "<InstanceID>0</InstanceID><Channel>Master</Channel>",
        )
        val raw = extractTagValues(responseXml, setOf("CurrentMute"))["CurrentMute"]?.lowercase(Locale.ROOT)
            ?: return null
        return raw == "1" || raw == "true"
    }

    fun setMute(
        device: CastDevice,
        isMuted: Boolean,
    ) {
        val controlUrl = device.renderingControlUrl ?: return
        val value = if (isMuted) "1" else "0"
        invokeSoap(
            controlUrl = controlUrl,
            serviceType = SERVICE_RENDERING_CONTROL,
            action = "SetMute",
            argumentsXml = "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredMute>$value</DesiredMute>",
        )
    }

    private fun invokeSoap(
        controlUrl: String,
        serviceType: String,
        action: String,
        argumentsXml: String,
    ): String {
        val envelope = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" ")
            append("s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">")
            append("<s:Body>")
            append("<u:").append(action).append(" xmlns:u=\"").append(serviceType).append("\">")
            append(argumentsXml)
            append("</u:").append(action).append(">")
            append("</s:Body>")
            append("</s:Envelope>")
        }

        val request = Request.Builder()
            .url(controlUrl)
            .header("SOAPACTION", "\"$serviceType#$action\"")
            .post(envelope.toRequestBody(XML_MEDIA_TYPE))
            .build()

        return httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("DLNA SOAP $action failed with HTTP ${response.code}")
            }
            body
        }
    }

    private fun buildDidlLiteMetadata(
        mediaUrl: String,
        title: String,
        mimeType: String,
        durationMs: Long,
    ): String = buildString {
        append("<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" ")
        append("xmlns:dc=\"http://purl.org/dc/elements/1.1/\" ")
        append("xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">")
        append("<item id=\"0\" parentID=\"-1\" restricted=\"1\">")
        append("<dc:title>").append(escapeXml(title)).append("</dc:title>")
        append("<upnp:class>object.item.videoItem</upnp:class>")
        append("<res protocolInfo=\"http-get:*:").append(escapeXml(mimeType)).append(":*\"")
        if (durationMs > 0L) {
            append(" duration=\"").append(formatDlnaTime(durationMs)).append("\"")
        }
        append(">")
        append(escapeXml(mediaUrl))
        append("</res>")
        append("</item>")
        append("</DIDL-Lite>")
    }

    private fun extractTagValues(
        xml: String,
        targetTags: Set<String>,
    ): Map<String, String> {
        val result = HashMap<String, String>(targetTags.size)
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml))
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    val localName = parser.name.substringAfter(':')
                    if (localName in targetTags) {
                        result[localName] = runCatching { parser.nextText().trim() }.getOrDefault("")
                    }
                }
                eventType = parser.next()
            }
        }
        return result
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    companion object {
        private const val SERVICE_AV_TRANSPORT = "urn:schemas-upnp-org:service:AVTransport:1"
        private const val SERVICE_RENDERING_CONTROL = "urn:schemas-upnp-org:service:RenderingControl:1"
        private val XML_MEDIA_TYPE = "text/xml; charset=utf-8".toMediaType()

        fun formatDlnaTime(positionMs: Long): String {
            val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }

        fun parseDlnaTimeMs(text: String?): Long {
            if (text.isNullOrBlank() || text.equals("NOT_IMPLEMENTED", ignoreCase = true)) return 0L
            val parts = text.trim().split(':')
            if (parts.size != 3) return 0L
            val hours = parts[0].toLongOrNull() ?: return 0L
            val minutes = parts[1].toLongOrNull() ?: return 0L
            val secondsPart = parts[2].substringBefore('.')
            val seconds = secondsPart.toLongOrNull() ?: return 0L
            val fractionText = parts[2].substringAfter('.', missingDelimiterValue = "")
            val millis = fractionText.take(3).padEnd(3, '0').toLongOrNull() ?: 0L
            return ((hours * 3600L + minutes * 60L + seconds) * 1000L) + millis
        }

        fun defaultSoapHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }
}
