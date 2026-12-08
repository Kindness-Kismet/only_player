package one.only.player.core.common

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class FileLogStore(
    context: Context,
    private val maxSizeBytes: Long = MAX_LOG_SIZE_BYTES,
) {
    private val logFile = File(context.filesDir, LOG_FILE_NAME)
    private val exportLogFile = File(context.cacheDir, EXPORT_LOG_FILE_NAME)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val dateScratch = Date()
    private val ioLock = Any()
    private val pendingEntries = ConcurrentLinkedQueue<PendingEntry>()
    private val pendingCount = AtomicInteger(0)
    private val isDrainScheduled = AtomicBoolean(false)
    private val writerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "OnlyPlayer-FileLogStore").apply { isDaemon = true }
    }
    private var isParentDirReady = false
    private var trackedFileSizeBytes = -1L

    fun append(
        level: String,
        tag: String,
        message: String,
        throwable: String? = null,
    ) {
        enqueue(
            PendingEntry(
                timestampMs = System.currentTimeMillis(),
                level = level,
                tag = tag,
                message = message,
                throwable = throwable,
            ),
        )
    }

    fun read(): String = synchronized(ioLock) {
        drainPendingLocked()
        if (!logFile.exists()) return@synchronized ""
        logFile.readText()
    }

    fun readTail(maxBytes: Long): String = synchronized(ioLock) {
        drainPendingLocked()
        if (!logFile.exists()) return@synchronized ""
        readTailText(maxBytes.coerceAtLeast(0L))
    }

    fun clear(): Boolean = synchronized(ioLock) {
        clearPendingEntries()
        val isCleared = runCatching {
            if (logFile.exists()) logFile.writeText("")
            trackedFileSizeBytes = 0L
        }.isSuccess
        if (isCleared) runCatching { exportLogFile.delete() }
        isCleared
    }

    fun exportFile(content: String): File = synchronized(ioLock) {
        drainPendingLocked()
        exportLogFile.parentFile?.mkdirs()
        exportLogFile.writeText(content)
        exportLogFile
    }

    private fun enqueue(entry: PendingEntry) {
        while (pendingCount.get() >= MAX_PENDING_ENTRIES) {
            if (pendingEntries.poll() == null) break
            pendingCount.decrementAndGet()
        }
        pendingEntries.offer(entry)
        pendingCount.incrementAndGet()
        scheduleDrain()
    }

    private fun scheduleDrain() {
        if (!isDrainScheduled.compareAndSet(false, true)) return
        runCatching {
            writerExecutor.execute {
                drainPendingOnWorker()
            }
        }.onFailure {
            isDrainScheduled.set(false)
        }
    }

    private fun drainPendingOnWorker() {
        try {
            synchronized(ioLock) {
                drainPendingLocked()
            }
        } finally {
            isDrainScheduled.set(false)
            if (pendingEntries.isNotEmpty()) {
                scheduleDrain()
            }
        }
    }

    private fun clearPendingEntries() {
        while (pendingEntries.poll() != null) {
            pendingCount.decrementAndGet()
        }
    }

    private fun drainPendingLocked() {
        val first = pendingEntries.poll() ?: return
        pendingCount.decrementAndGet()

        val batch = buildString(INITIAL_BATCH_CAPACITY) {
            appendFormatted(first)
            while (true) {
                val next = pendingEntries.poll() ?: break
                pendingCount.decrementAndGet()
                appendFormatted(next)
            }
        }
        val bytes = batch.toByteArray(StandardCharsets.UTF_8)
        ensureParentDir()
        if (trackedFileSizeBytes < 0L) {
            trackedFileSizeBytes = if (logFile.exists()) logFile.length() else 0L
        }

        BufferedOutputStream(FileOutputStream(logFile, true)).use { output ->
            output.write(bytes)
        }
        trackedFileSizeBytes += bytes.size
        trimToMaxSizeLocked()
    }

    private fun StringBuilder.appendFormatted(entry: PendingEntry) {
        dateScratch.time = entry.timestampMs
        append(dateFormat.format(dateScratch))
        append(' ')
        append(entry.level)
        append('/')
        append(entry.tag)
        append(": ")
        append(entry.message)
        entry.throwable?.let {
            appendLine()
            append(it)
        }
        appendLine()
    }

    private fun ensureParentDir() {
        if (isParentDirReady) return
        val parent = logFile.parentFile
        if (parent == null || parent.exists() || parent.mkdirs()) {
            isParentDirReady = true
        }
    }

    // 超出上限时裁至目标水位，避免满容量后每条日志都触发整文件重写。
    private fun trimToMaxSizeLocked() {
        if (trackedFileSizeBytes <= maxSizeBytes) return

        val actualLength = logFile.length()
        if (actualLength <= maxSizeBytes) {
            trackedFileSizeBytes = actualLength
            return
        }

        val targetBytes = ((maxSizeBytes * TRIM_TARGET_NUMERATOR) / TRIM_TARGET_DENOMINATOR).coerceAtLeast(1L)
        val trimmed = readTailText(targetBytes)
        val trimmedBytes = trimmed.toByteArray(StandardCharsets.UTF_8)
        BufferedOutputStream(FileOutputStream(logFile, false)).use { output ->
            output.write(trimmedBytes)
        }
        trackedFileSizeBytes = trimmedBytes.size.toLong()
    }

    private fun readTailText(maxBytes: Long): String {
        if (maxBytes <= 0L) return ""

        val length = logFile.length()
        val start = (length - maxBytes).coerceAtLeast(0L)
        val size = (length - start).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val bytes = ByteArray(size)
        RandomAccessFile(logFile, "r").use { input ->
            input.seek(start)
            input.readFully(bytes)
        }
        val tail = bytes.toString(StandardCharsets.UTF_8)
        val firstLineBreakIndex = tail.indexOf('\n')
        return if (start > 0L && firstLineBreakIndex >= 0) tail.drop(firstLineBreakIndex + 1) else tail
    }

    private data class PendingEntry(
        val timestampMs: Long,
        val level: String,
        val tag: String,
        val message: String,
        val throwable: String?,
    )

    companion object {
        private const val LOG_FILE_NAME = "only_player.log"
        private const val EXPORT_LOG_FILE_NAME = "only_player_sanitized.log"
        private const val MAX_PENDING_ENTRIES = 2048
        private const val INITIAL_BATCH_CAPACITY = 512
        private const val TRIM_TARGET_NUMERATOR = 3L
        private const val TRIM_TARGET_DENOMINATOR = 4L
        const val MAX_LOG_SIZE_BYTES = 1L * 1024L * 1024L
    }
}
