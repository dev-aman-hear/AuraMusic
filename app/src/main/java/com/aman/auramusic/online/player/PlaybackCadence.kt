package com.aman.auramusic.online.player

internal fun progressDelayMs(visible: Boolean, party: Boolean, looping: Boolean, remainingMs: Long, fadeMs: Long): Long =
    if (visible || party || looping || remainingMs in 1..(fadeMs + 1000L)) 150L else 750L

internal fun fadeGain(positionMs: Long, durationMs: Long, fadeMs: Long): Float {
    if (durationMs <= 0 || fadeMs <= 0) return 1f
    val window = minOf(durationMs / 3, fadeMs).coerceAtLeast(1)
    val remaining = durationMs - positionMs.coerceAtLeast(0)
    if (remaining >= window) return 1f
    return kotlin.math.sin(remaining.coerceAtLeast(0).toDouble() / window * Math.PI / 2).toFloat().coerceAtLeast(0.08f)
}
