package one.only.player.feature.player.cast

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Xml
import java.io.IOException
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request
import one.only.player.core.common.Logger
import org.xmlpull.v1.XmlPullParser

// 负责 SSDP 组播扫描与 UPnP MediaRenderer 设备描述解析。
class DlnaDiscovery(
    private val context: Context,
    private val httpClient: OkHttpClient = defaultDiscoveryHttpClient(),
) {
    suspend fun discover(
        timeoutMs: Long = DEFAULT_DISCOVERY_TIMEOUT_MS,
        onDeviceFound: (CastDevice) -> Unit,
    ) {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifiManager?.createMulticastLock("OnlyPlayerDlnaDiscovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        val seenLocations = HashSet<String>()
        val seenIds = HashSet<String>()
        try {
            DatagramSocket().use { socket ->
                socket.reuseAddress = true
                socket.soTimeout = SOCKET_READ_TIMEOUT_MS
                val group = InetAddress.getByName(SSDP_MULTICAST_HOST)

                SEARCH_TARGETS.forEach { target ->
                    val payload = buildMSearchPayload(target).toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(payload, payload.size, group, SSDP_MULTICAST_PORT)
                    socket.send(packet)
                }

                val deadlineMs = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(4096)
                while (currentCoroutineContext().isActive && System.currentTimeMillis() < deadlineMs) {
                    val responsePacket = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(responsePacket)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }

                    val message = String(responsePacket.data, 0, responsePacket.length, Charsets.UTF_8)
                    val location = parseLocationHeader(message) ?: continue
                    if (!seenLocations.add(location)) continue

                    val device = runCatching { fetchDeviceDescription(location) }
                        .onFailure { Logger.debug(TAG, "Skipped non-renderer UPnP location=$location: ${it.message}") }
                        .getOrNull()
                        ?: continue
                    if (seenIds.add(device.id)) {
                        onDeviceFound(device)
                    }
                }
            }
        } catch (exception: IOException) {
            Logger.error(TAG, "SSDP discovery failed", exception)
        } finally {
            runCatching {
                if (multicastLock?.isHeld == true) multicastLock.release()
            }
        }
    }

    fun probeDevice(rawAddress: String): CastDevice {
        val candidateUrls = buildCandidateUrls(rawAddress)
        if (candidateUrls.isEmpty()) {
            throw IllegalArgumentException("Invalid DLNA device address")
        }

        var lastError: Throwable? = null
        for (url in candidateUrls) {
            try {
                return fetchDeviceDescription(url)
            } catch (exception: Exception) {
                lastError = exception
            }
        }
        throw IOException("Unable to load UPnP MediaRenderer from $rawAddress", lastError)
    }

    fun fetchDeviceDescription(locationUrl: String): CastDevice {
        val request = Request.Builder()
            .url(locationUrl)
            .get()
            .build()
        val xml = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("UPnP device description HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
        return parseDeviceXml(locationUrl = locationUrl, xml = xml)
            ?: throw IOException("Device does not expose AVTransport:1 service")
    }

    internal fun buildCandidateUrls(rawAddress: String): List<String> {
        val trimmed = rawAddress.trim()
        if (trimmed.isEmpty()) return emptyList()
        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "http://$trimmed"
        }

        val parsed = runCatching { URI(normalized) }.getOrNull() ?: return emptyList()
        if (parsed.host.isNullOrBlank()) return emptyList()
        val path = parsed.path.orEmpty()
        if (path.isNotBlank() && path != "/") {
            return listOf(normalized)
        }

        val base = normalized.trimEnd('/')
        return listOf(
            "$base/device.xml",
            "$base/description.xml",
            "$base/rootDesc.xml",
        )
    }

    internal fun parseLocationHeader(ssdpResponse: String): String? {
        for (line in ssdpResponse.lineSequence()) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val headerName = line.substring(0, colon).trim()
            if (headerName.equals("LOCATION", ignoreCase = true)) {
                return line.substring(colon + 1).trim().takeIf(String::isNotBlank)
            }
        }
        return null
    }

    internal fun parseDeviceXml(
        locationUrl: String,
        xml: String,
    ): CastDevice? {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var friendlyName = ""
        var modelName = ""
        var udn = ""
        var urlBase = ""
        var isInsideService = false
        var currentServiceType = ""
        var currentControlUrl = ""
        var avTransportControlUrl: String? = null
        var renderingControlUrl: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    when (tag) {
                        "service" -> {
                            isInsideService = true
                            currentServiceType = ""
                            currentControlUrl = ""
                        }

                        "friendlyName" -> if (friendlyName.isEmpty()) friendlyName = safeNextText(parser)
                        "modelName" -> if (modelName.isEmpty()) modelName = safeNextText(parser)
                        "UDN" -> if (udn.isEmpty()) udn = safeNextText(parser)
                        "URLBase" -> if (urlBase.isEmpty()) urlBase = safeNextText(parser)
                        "serviceType" -> if (isInsideService) currentServiceType = safeNextText(parser)
                        "controlURL" -> if (isInsideService) currentControlUrl = safeNextText(parser)
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    if (tag == "service" && isInsideService) {
                        val resolved = resolveControlUrl(locationUrl, urlBase, currentControlUrl)
                        if (currentServiceType.contains("AVTransport", ignoreCase = true) && resolved != null) {
                            avTransportControlUrl = resolved
                        } else if (currentServiceType.contains("RenderingControl", ignoreCase = true) && resolved != null) {
                            renderingControlUrl = resolved
                        }
                        isInsideService = false
                    }
                }
            }
            eventType = parser.next()
        }

        val transportUrl = avTransportControlUrl ?: return null
        val parsedUri = runCatching { URI(locationUrl) }.getOrNull()
        val host = buildString {
            append(parsedUri?.host.orEmpty())
            val port = parsedUri?.port ?: -1
            if (port > 0) append(':').append(port)
        }.ifBlank { locationUrl }

        return CastDevice(
            id = udn.ifBlank { locationUrl },
            friendlyName = friendlyName.ifBlank { modelName.ifBlank { host } },
            modelName = modelName,
            host = host,
            locationUrl = locationUrl,
            avTransportControlUrl = transportUrl,
            renderingControlUrl = renderingControlUrl,
        )
    }

    private fun safeNextText(parser: XmlPullParser): String = runCatching {
        parser.nextText().trim()
    }.getOrDefault("")

    private fun resolveControlUrl(
        locationUrl: String,
        urlBase: String,
        controlUrl: String,
    ): String? {
        if (controlUrl.isBlank()) return null
        val base = urlBase.ifBlank { locationUrl }
        return runCatching { URI(base).resolve(controlUrl).toString() }.getOrNull()
    }

    private fun buildMSearchPayload(searchTarget: String): String = buildString {
        append("M-SEARCH * HTTP/1.1\r\n")
        append("HOST: ").append(SSDP_MULTICAST_HOST).append(':').append(SSDP_MULTICAST_PORT).append("\r\n")
        append("MAN: \"ssdp:discover\"\r\n")
        append("MX: 2\r\n")
        append("ST: ").append(searchTarget).append("\r\n")
        append("USER-AGENT: OnlyPlayer/1.0 UPnP/1.1\r\n")
        append("\r\n")
    }

    companion object {
        private const val TAG = "DlnaDiscovery"
        private const val SSDP_MULTICAST_HOST = "239.255.255.250"
        private const val SSDP_MULTICAST_PORT = 1900
        private const val SOCKET_READ_TIMEOUT_MS = 400
        private const val DEFAULT_DISCOVERY_TIMEOUT_MS = 3_500L

        private val SEARCH_TARGETS = listOf(
            "urn:schemas-upnp-org:device:MediaRenderer:1",
            "urn:schemas-upnp-org:service:AVTransport:1",
        )

        fun defaultDiscoveryHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .build()
    }
}
