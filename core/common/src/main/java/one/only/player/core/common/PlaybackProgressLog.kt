package one.only.player.core.common

import android.os.Process
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException

class PlaybackProgressLog(
    private val action: String,
    private val context: String,
) {
    val operationId = nextOperationId.incrementAndGet()
    private val startedAtNs = System.nanoTime()

    init {
        record("requested")
    }

    fun record(stage: String, details: String = "") {
        event("$action.$stage", "operationId=$operationId $context $details")
    }

    fun complete(cause: Throwable?, details: String = "") {
        val elapsedMs = (System.nanoTime() - startedAtNs) / 1_000_000L
        val result = "elapsedMs=$elapsedMs $details"
        when (cause) {
            null -> record("completed", result)
            is CancellationException -> record("cancelled", "$result cause=${cause.javaClass.simpleName}")
            else -> Logger.error(
                TAG,
                "progress event=$action.failed pid=${Process.myPid()} operationId=$operationId $context $result",
                cause,
            )
        }
    }

    suspend fun <T> trace(block: suspend () -> T): T {
        try {
            val result = block()
            complete(null)
            return result
        } catch (exception: Exception) {
            complete(exception)
            throw exception
        }
    }

    companion object {
        private const val TAG = "PlaybackProgress"
        private val nextOperationId = AtomicLong()

        // 跨入口关联同一媒体与状态键，日志不保留原始地址、路径和凭据。
        fun mediaId(uri: String?): String {
            if (uri == null) return "none"
            return MessageDigest.getInstance("SHA-256")
                .digest(uri.toByteArray(Charsets.UTF_8))
                .take(8)
                .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
        }

        fun event(event: String, details: String) {
            Logger.info(TAG, "progress event=$event pid=${Process.myPid()} $details")
        }
    }
}
