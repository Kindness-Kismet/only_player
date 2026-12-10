package one.only.player.core.common

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.core.content.ContextCompat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

val storagePermission = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.READ_MEDIA_VIDEO
    else -> Manifest.permission.READ_EXTERNAL_STORAGE
}

const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

@ChecksSdkIntAtLeast(api = 37)
fun needsLocalNetworkPermission(): Boolean = Build.VERSION.SDK_INT >= 37

fun hasLocalNetworkPermission(context: Context): Boolean {
    if (!needsLocalNetworkPermission()) return true
    return ContextCompat.checkSelfPermission(context, LOCAL_NETWORK_PERMISSION) ==
        PackageManager.PERMISSION_GRANTED
}

fun hasManageExternalStorageAccess(): Boolean = Environment.isExternalStorageManager()

fun createManageExternalStorageAccessIntent(context: Context): Intent {
    val manageAppIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    return manageAppIntent.takeIf {
        it.resolveActivity(context.packageManager) != null
    } ?: Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

object Utils {

    fun pxToDp(px: Float): Float = px / Resources.getSystem().displayMetrics.density

    fun formatDurationMillis(millis: Long): String {
        val totalSeconds = millis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString(if (hours > 0L) 8 else 5) {
            if (hours > 0L) {
                appendTwoDigits(hours)
                append(':')
            }
            appendTwoDigits(minutes)
            append(':')
            appendTwoDigits(seconds)
        }
    }

    fun formatDurationMillisSign(millis: Long): String = if (millis >= 0) {
        "+${formatDurationMillis(millis)}"
    } else {
        "-${formatDurationMillis(abs(millis))}"
    }

    fun formatFileSize(size: Long): String {
        if (size < KB_BYTES) return "$size B"
        val decimalSeparator = DecimalFormatSymbols.getInstance().decimalSeparator
        return when {
            size < MB_BYTES -> formatScaledTwoDecimals(size / KB_BYTES.toDouble(), decimalSeparator, " KB")
            size < GB_BYTES -> formatScaledTwoDecimals(size / MB_BYTES.toDouble(), decimalSeparator, " MB")
            else -> formatScaledTwoDecimals(size / GB_BYTES.toDouble(), decimalSeparator, " GB")
        }
    }

    fun formatBitrate(bitrate: Long): String? {
        if (bitrate <= 0) {
            return null
        }

        val kiloBitrate = bitrate.toDouble() / 1000.0
        val megaBitrate = kiloBitrate / 1000.0
        val gigaBitrate = megaBitrate / 1000.0

        return when {
            gigaBitrate >= 1.0 -> String.format("%.1f Gbps", gigaBitrate)
            megaBitrate >= 1.0 -> String.format("%.1f Mbps", megaBitrate)
            kiloBitrate >= 1.0 -> String.format("%.1f kbps", kiloBitrate)
            else -> String.format("%d bps", bitrate)
        }
    }

    fun formatFrameRate(frameRate: Double): String = String.format(Locale.US, "%.3f fps", frameRate)
        .replace(TRAILING_ZERO_FPS_REGEX, " fps")
        .replace(". fps", " fps")

    fun formatLanguage(language: String?): String? = language?.let { lang -> Locale.forLanguageTag(lang).displayLanguage.takeIf { it.isNotEmpty() } }

    private fun StringBuilder.appendTwoDigits(value: Long) {
        if (value in 0L..9L) append('0')
        append(value)
    }

    private fun formatScaledTwoDecimals(
        value: Double,
        decimalSeparator: Char,
        suffix: String,
    ): String {
        val scaled = (value * 100.0).roundToLong()
        val whole = scaled / 100L
        val fraction = abs(scaled % 100L)
        return buildString(12) {
            if (scaled < 0L && whole == 0L) append('-')
            append(whole)
            append(decimalSeparator)
            if (fraction < 10L) append('0')
            append(fraction)
            append(suffix)
        }
    }

    private const val KB_BYTES = 1024L
    private const val MB_BYTES = KB_BYTES * 1024L
    private const val GB_BYTES = MB_BYTES * 1024L
    private val TRAILING_ZERO_FPS_REGEX = Regex("0+ fps$")
}
