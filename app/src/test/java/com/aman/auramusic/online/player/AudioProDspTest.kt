package com.aman.auramusic.online.player

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProDspTest {
    private val flat = AudioProSettings(
        enabled = true, bands = List(5) { ProBand(1000, 0, 1f) }, left = 100, right = 100,
        width = 100, crossfeed = 0, bass = 0, treble = 0, protect = false
    )
    private val dsp = AudioProDsp()

    @Test fun disabledOrInvalidRateBypassesEffects() {
        val settings = flat.copy(bass = 12, left = 0, crossfeed = 45, protect = true)
        dsp.configure(settings, 48000)
        dsp.process(1.0, 0.0, true)
        dsp.configure(settings.copy(enabled = false), 48000)
        dsp.process(1.0, -0.6, true)
        assertEquals(1.0, dsp.left, 0.0)
        assertEquals(-0.6, dsp.right, 0.0)
        dsp.configure(settings, 0)
        dsp.process(1.0, -0.6, true)
        assertEquals(1.0, dsp.left, 0.0)
        assertEquals(-0.6, dsp.right, 0.0)
    }

    @Test fun stereoControlsPreserveMonoAndTrimEachOutputSeparately() {
        dsp.configure(flat.copy(width = 0, left = 50, right = 25), 48000)
        dsp.process(0.75, 0.25, true)
        assertEquals(0.25, dsp.left, 0.0)
        assertEquals(0.125, dsp.right, 0.0)
        dsp.process(0.75, -0.25, false)
        assertEquals(0.75, dsp.left, 0.0)
        assertEquals(0.75, dsp.right, 0.0)
    }

    @Test fun crossfeedTransfersLowFrequenciesButNotTheWholeSignal() {
        dsp.configure(flat.copy(crossfeed = 50), 48000)
        dsp.process(1.0, 0.0, true)
        assertTrue(dsp.right in 0.01..0.06)
        repeat(500) { dsp.process(1.0, 0.0, true) }
        assertEquals(0.5, dsp.right, 1e-8)
        assertEquals(0.5, dsp.left, 1e-8)
        repeat(500) { dsp.process(if (it % 2 == 0) 1.0 else -1.0, 0.0, true) }
        assertTrue(abs(dsp.right) < 0.03)
    }

    @Test fun filtersRetainHistoryAcrossBuffersButNotFlushOrRateChange() {
        val settings = flat.copy(bass = 6)
        dsp.configure(settings, 48000)
        dsp.process(0.5, 0.0, true)
        dsp.configure(settings.copy(), 48000)
        dsp.process(0.0, 0.0, true)
        assertTrue(abs(dsp.left) > 1e-5)
        assertEquals(0.0, dsp.right, 0.0)
        dsp.reset()
        dsp.process(0.0, 0.0, true)
        assertEquals(0.0, dsp.left, 0.0)
        dsp.process(0.5, 0.0, true)
        dsp.configure(settings, 44100)
        dsp.process(0.0, 0.0, true)
        assertEquals(0.0, dsp.left, 0.0)
    }

    @Test fun peakAndShelfResponsesMatchConfiguredGain() {
        val peak = flat.copy(bands = flat.bands.drop(1) + ProBand(1000, 6, 10f))
        assertEquals(1.995, response(peak, 1000), 0.005)
        assertEquals(1.0, response(peak, 2000), 0.01)
        val shelves = flat.copy(bass = 6, treble = -6)
        assertEquals(1.995, response(shelves, 20), 0.01)
        assertEquals(1.0, response(shelves, 1000), 0.01)
        assertEquals(0.501, response(shelves, 18000), 0.01)
    }

    private fun response(settings: AudioProSettings, hz: Int): Double {
        dsp.configure(settings, 48000)
        dsp.reset()
        var power = 0.0
        repeat(24000) {
            dsp.process(0.1 * sin(2.0 * PI * hz * it / 48000), 0.0, false)
            if (it >= 12000) power += dsp.left * dsp.left
        }
        return sqrt(power / 12000 * 2.0) / 0.1
    }

    @Test fun limiterPreservesStereoRatioAndReleasesAfterPeak() {
        val wide = flat.copy(width = 160)
        dsp.configure(wide, 48000)
        dsp.process(1.0, 0.0, true)
        assertEquals(1.3, dsp.left, 1e-9)
        dsp.configure(wide.copy(protect = true), 48000)
        dsp.process(1.0, 0.0, true)
        assertEquals(0.98, dsp.left, 1e-9)
        assertEquals(-0.3 / 1.3, dsp.right / dsp.left, 1e-9)
        dsp.process(0.5, 0.5, true)
        assertTrue(dsp.left < 0.4)
        repeat(48000) { dsp.process(0.5, 0.5, true) }
        assertEquals(0.5, dsp.left, 1e-4)
    }

    @Test fun overRangeInputsRemainProportionalBeforePcmConversion() {
        dsp.configure(flat.copy(protect = true), 48000)
        dsp.process(4.0, -2.0, true)
        assertEquals(0.98, dsp.left, 1e-9)
        assertEquals(-0.49, dsp.right, 1e-9)
    }

    @Test fun malformedInputDoesNotPoisonFilterHistory() {
        val bands = listOf(ProBand(120, 12, 0.3f), ProBand(20000, 12, 10f)) +
            List(3) { ProBand(20, 12, 10f) }
        dsp.configure(flat.copy(bands = bands, bass = 12, treble = 12, protect = true), 8000)
        dsp.process(Double.NaN, Double.POSITIVE_INFINITY, true)
        repeat(16000) {
            dsp.process(sin(2.0 * PI * 20 * it / 8000), 0.0, true)
            assertTrue(abs(dsp.left) <= 0.981)
            assertEquals(0.0, dsp.right, 0.0)
        }
        assertTrue(abs(dsp.left) > 0.001)
    }
}
