package one.only.player.feature.player.extensions

import kotlin.time.Duration

fun Duration.formatted(): String = toComponents { hours, minutes, seconds, nanoseconds ->
    if (hours > 0) {
        "$hours:${minutes.padStartWith0()}:${seconds.padStartWith0()}"
    } else {
        "${minutes.padStartWith0()}:${seconds.padStartWith0()}"
    }
}

fun Long.formatAbLoopTimestamp(): String {
    val safeMs = coerceAtLeast(0L)
    val totalTenths = safeMs / 100L
    val tenths = totalTenths % 10L
    val totalSeconds = totalTenths / 10L
    val seconds = totalSeconds % 60L
    val totalMinutes = totalSeconds / 60L
    val minutes = totalMinutes % 60L
    val hours = totalMinutes / 60L
    return if (hours > 0L) {
        "$hours:${minutes.padStartWith0()}:${seconds.padStartWith0()}.$tenths"
    } else {
        "${minutes.padStartWith0()}:${seconds.padStartWith0()}.$tenths"
    }
}

fun Long.formatAbLoopDurationShort(): String {
    val safeMs = coerceAtLeast(0L)
    val totalTenths = safeMs / 100L
    val totalSeconds = totalTenths / 10L
    return if (totalSeconds < 60L) {
        "$totalSeconds.${totalTenths % 10L}s"
    } else {
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        "${minutes}m${seconds.padStartWith0()}s"
    }
}

private fun Number.padStartWith0() = this.toString().padStart(2, '0')
