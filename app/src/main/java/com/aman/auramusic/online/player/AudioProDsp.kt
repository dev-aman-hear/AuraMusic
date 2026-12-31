package com.aman.auramusic.online.player

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal class AudioProDsp {
    var left = 0.0
        private set
    var right = 0.0
        private set

    private val filters = Array(7) { Biquad() }
    private var count = 0
    private var applied: AudioProSettings? = null
    private var rate = 0
    private var width = 1.0
    private var crossfeed = 0.0
    private var lowPass = 0.0
    private var lowSide = 0.0
    private var trimL = 1.0
    private var trimR = 1.0
    private var protect = false
    private var release = 0.0
    private var gain = 1.0

    fun configure(settings: AudioProSettings, sampleRate: Int) {
        if (sampleRate == rate && settings == applied) return
        reset()
        applied = settings
        rate = sampleRate
        count = 0
        val active = settings.active && sampleRate > 0
        width = if (active) settings.width.coerceIn(0, 160) / 100.0 else 1.0
        crossfeed = if (active) settings.crossfeed.coerceIn(0, 50) / 100.0 else 0.0
        trimL = if (active) settings.left.coerceIn(0, 100) / 100.0 else 1.0
        trimR = if (active) settings.right.coerceIn(0, 100) / 100.0 else 1.0
        protect = active && settings.protect
        if (!active) return
        lowPass = 1.0 - exp(-2.0 * PI * 700.0 / rate)
        release = 1.0 - exp(-1.0 / (0.1 * rate))
        for (band in settings.bands) {
            if (count == 5) break
            if (band.gain == 0 || band.hz >= rate * 0.5 || !band.q.isFinite()) continue
            filters[count++].peak(angle(band.hz), band.gain, band.q.toDouble().coerceIn(0.3, 10.0))
        }
        if (settings.bass != 0) filters[count++].shelf(angle(120), settings.bass, high = false)
        if (settings.treble != 0 && rate > 12000) {
            filters[count++].shelf(angle(6000), settings.treble, high = true)
        }
    }

    private fun angle(hz: Int) = 2.0 * PI * min(hz.coerceIn(20, 20000).toDouble(), rate * 0.49) / rate

    fun reset() {
        for (filter in filters) filter.clear()
        lowSide = 0.0
        gain = 1.0
        left = 0.0
        right = 0.0
    }

    fun process(l: Double, r: Double, stereo: Boolean) {
        var x = if (l.isFinite()) l else 0.0
        var y = if (stereo && r.isFinite()) r else 0.0
        for (i in 0 until count) {
            val filter = filters[i]
            x = filter.apply(x, 0)
            if (stereo) y = filter.apply(y, 1)
        }
        if (stereo) {
            if (width != 1.0 || crossfeed != 0.0) {
                val mid = (x + y) * 0.5
                var side = (x - y) * 0.5 * width
                if (crossfeed != 0.0) {
                    lowSide += lowPass * (side - lowSide)
                    side -= 2.0 * crossfeed * lowSide
                }
                x = mid + side
                y = mid - side
            }
            x *= trimL
            y *= trimR
        } else {
            y = x
        }
        if (!x.isFinite() || !y.isFinite()) {
            reset()
            return
        }
        if (protect) {
            val peak = max(abs(x), abs(y))
            val ceiling = if (peak > 0.98) 0.98 / peak else 1.0
            gain = min(ceiling, gain + (1.0 - gain) * release)
            x *= gain
            y *= gain
        }
        left = x
        right = y
    }

    private class Biquad {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private val z1 = DoubleArray(2)
        private val z2 = DoubleArray(2)

        fun clear() {
            z1.fill(0.0)
            z2.fill(0.0)
        }

        fun peak(w: Double, db: Int, q: Double) {
            val a = 10.0.pow(db.coerceIn(-12, 12) / 40.0)
            val alpha = sin(w) / (2.0 * q)
            val a0 = 1.0 + alpha / a
            b0 = (1.0 + alpha * a) / a0
            b1 = -2.0 * cos(w) / a0
            b2 = (1.0 - alpha * a) / a0
            a1 = b1
            a2 = (1.0 - alpha / a) / a0
        }

        fun shelf(w: Double, db: Int, high: Boolean) {
            val a = 10.0.pow(db.coerceIn(-12, 12) / 40.0)
            val sign = if (high) 1.0 else -1.0
            val c = sign * cos(w)
            val beta = sqrt(2.0 * a) * sin(w)
            val sum = a + 1.0
            val diff = a - 1.0
            val a0 = sum - diff * c + beta
            b0 = a * (sum + diff * c + beta) / a0
            b1 = -sign * 2.0 * a * (diff + sum * c) / a0
            b2 = a * (sum + diff * c - beta) / a0
            a1 = sign * 2.0 * (diff - sum * c) / a0
            a2 = (sum - diff * c - beta) / a0
        }

        fun apply(x: Double, channel: Int): Double {
            val y = b0 * x + z1[channel]
            z1[channel] = b1 * x - a1 * y + z2[channel]
            z2[channel] = b2 * x - a2 * y
            return y
        }
    }
}
