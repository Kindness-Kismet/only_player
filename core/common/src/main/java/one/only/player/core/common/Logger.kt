package one.only.player.core.common

import android.content.Context
import android.util.Log

object Logger {
    private var fileLogStore: FileLogStore? = null

    @Volatile
    private var isEnabled: Boolean = true

    fun initialize(context: Context) {
        fileLogStore = FileLogStore(context)
    }

    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }

    fun debug(tag: String, message: String) {
        if (!isEnabled) return
        val sanitizedMessage = sanitize(message)
        runCatching { Log.d("Logger - $tag", sanitizedMessage) }
        writeToFile("D", tag, sanitizedMessage)
    }

    fun info(tag: String, message: String) {
        if (!isEnabled) return
        val sanitizedMessage = sanitize(message)
        runCatching { Log.i("Logger - $tag", sanitizedMessage) }
        writeToFile("I", tag, sanitizedMessage)
    }

    fun error(
        tag: String,
        message: String,
        throwable: Throwable? = null,
        shouldWriteToFile: Boolean = true,
    ) {
        if (!isEnabled) return
        val sanitizedMessage = sanitize(message)
        val sanitizedThrowable = throwable?.stackTraceToString()?.let(::sanitize)
        val logcatMessage = buildString {
            append(sanitizedMessage)
            sanitizedThrowable?.let {
                appendLine()
                append(it)
            }
        }
        runCatching { Log.e("Logger - $tag", logcatMessage) }
        if (shouldWriteToFile) writeToFile("E", tag, sanitizedMessage, sanitizedThrowable)
    }

    fun readLogs(): String = runCatching { sanitize(fileLogStore?.read().orEmpty()) }.getOrDefault("")

    fun readLogPreview(maxBytes: Long = DEFAULT_LOG_PREVIEW_BYTES): String = runCatching {
        sanitize(fileLogStore?.readTail(maxBytes).orEmpty())
    }.getOrDefault("")

    fun clearLogs(): Boolean = runCatching { fileLogStore?.clear() == true }.getOrDefault(false)

    fun exportFile() = exportFile(readLogs())

    fun exportFile(content: String) = runCatching { fileLogStore?.exportFile(sanitize(content)) }.getOrNull()

    fun flushPendingLogsForCrash(): String = runCatching {
        sanitize(fileLogStore?.flushPendingBestEffort().orEmpty())
    }.getOrDefault("")

    private fun writeToFile(
        level: String,
        tag: String,
        message: String,
        throwable: String? = null,
    ) {
        runCatching {
            fileLogStore?.append(
                level = level,
                tag = tag,
                message = message,
                throwable = throwable,
            )
        }
    }

    fun sanitize(text: String): String {
        if (text.isEmpty()) return text

        var sanitized = text
        if (sanitized.contains("://")) {
            sanitized = sanitized.replace(URL_PATTERN, "<url>")
        }
        if (sanitized.indexOf('/') >= 0) {
            sanitized = sanitized.replace(ANDROID_PATH_PATTERN, "<path>")
        }
        if (sanitized.contains(":\\")) {
            sanitized = sanitized.replace(WINDOWS_PATH_PATTERN, "<path>")
        }
        if (sanitized.indexOf('@') >= 0) {
            sanitized = sanitized.replace(EMAIL_PATTERN, "<email>")
        }
        if (hasIpv4Candidate(sanitized)) {
            sanitized = sanitized.replace(IPV4_PATTERN, "<ip>")
        }
        if (sanitized.contains("host=")) {
            sanitized = sanitized.replace(HOST_FIELD_PATTERN, "host=<host>")
        }
        return sanitized
    }

    private fun hasIpv4Candidate(text: String): Boolean {
        var dotCount = 0
        var hasDigit = false
        for (index in text.indices) {
            val ch = text[index]
            if (ch == '.') {
                dotCount++
                if (dotCount >= 3 && hasDigit) return true
            } else if (ch in '0'..'9') {
                hasDigit = true
            }
        }
        return false
    }

    private const val DEFAULT_LOG_PREVIEW_BYTES = 4L * 1024L

    private val URL_PATTERN = Regex("""(?i)\b(?:https?|ftp|smb|file|content)://\S+""")
    private val ANDROID_PATH_PATTERN = Regex("""(?<![\w.])/(?:storage|sdcard|data|mnt|system|vendor|product|apex|proc|dev|cache)(?:/[^\s)\]}>,;]*)*""")
    private val WINDOWS_PATH_PATTERN = Regex("""(?i)\b[A-Z]:\\[^\s)\]}>,;]*""")
    private val EMAIL_PATTERN = Regex("""\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}\b""", RegexOption.IGNORE_CASE)
    private val IPV4_PATTERN = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
    private val HOST_FIELD_PATTERN = Regex("""\bhost=[^\s]+""")
}
