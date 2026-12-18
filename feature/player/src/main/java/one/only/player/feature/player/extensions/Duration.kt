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
    val totalCentis = safeMs / 10L
    val centis = totalCentis % 100L
    val totalSeconds = totalCentis / 100L
    val seconds = totalSeconds % 60L
    val totalMinutes = totalSeconds / 60L
    val minutes = totalMinutes % 60L
    val hours = totalMinutes / 60L
    return if (hours > 0L) {
        "$hours:${minutes.padStartWith0()}:${seconds.padStartWith0()}.${centis.padStartWith0()}"
    } else {
        "${minutes.padStartWith0()}:${seconds.padStartWith0()}.${centis.padStartWith0()}"
    }
}

fun Long.formatAbLoopDurationShort(): String {
    val safeMs = coerceAtLeast(0L)
    val totalCentis = safeMs / 10L
    val totalSeconds = totalCentis / 100L
    return if (totalSeconds < 60L) {
        "$totalSeconds.${(totalCentis % 100L).padStartWith0()}s"
    } else {
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        "${minutes}m${seconds.padStartWith0()}s"
    }
}

private fun Number.padStartWith0() = this.toString().padStart(2, '0')
