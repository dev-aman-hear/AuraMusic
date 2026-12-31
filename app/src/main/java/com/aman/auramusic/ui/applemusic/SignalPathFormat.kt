package com.aman.auramusic.ui.applemusic

import android.media.AudioFormat

internal fun signalRate(hz: Int): String {
    if (hz <= 0) return "Unknown rate"
    val fraction = (hz % 1000).toString().padStart(3, '0').trimEnd('0')
    return "${hz / 1000}${if (fraction.isEmpty()) "" else ".$fraction"} kHz"
}

private fun pcmDepth(encoding: Int): String? = when (encoding) {
    AudioFormat.ENCODING_PCM_8BIT -> "8-bit"
    AudioFormat.ENCODING_PCM_16BIT -> "16-bit"
    AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
    AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
    AudioFormat.ENCODING_PCM_FLOAT -> "32-bit float"
    else -> null
}

internal fun trackDescription(rate: Int, encoding: Int, channels: Int): String = listOfNotNull(
    pcmDepth(encoding)?.let { "$it PCM" } ?: "Other encoding",
    signalRate(rate),
    channels.takeIf { it > 0 }?.let { "$it ch" }
).joinToString(" · ")

internal fun advertisedFormats(rates: IntArray, encodings: IntArray): String {
    val highest = rates.maxOrNull()?.takeIf { it > 0 }
    val depths = encodings.map(::pcmDepth).filterNotNull().distinct()
    return listOfNotNull(
        highest?.let { "Up to ${signalRate(it)}" },
        depths.takeIf { it.isNotEmpty() }?.joinToString(", ", postfix = " PCM")
    ).joinToString(" · ").ifEmpty { "Not reported" }
}
