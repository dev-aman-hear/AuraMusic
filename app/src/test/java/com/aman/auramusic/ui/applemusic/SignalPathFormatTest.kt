package com.aman.auramusic.ui.applemusic

import android.media.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class SignalPathFormatTest {
    @Test fun negotiatedTrackDoesNotInheritAdvertisedDepthOrRate() {
        assertEquals("Up to 192 kHz · 16-bit, 24-bit PCM", advertisedFormats(
            intArrayOf(192000, 44100), intArrayOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_PCM_24BIT_PACKED)))
        assertEquals("16-bit PCM · 44.1 kHz · 2 ch", trackDescription(44100, AudioFormat.ENCODING_PCM_16BIT, 2))
    }

    @Test fun unknownDeviceAndCompressedFormatsDoNotInventPcm() {
        assertEquals("Not reported", advertisedFormats(intArrayOf(), intArrayOf()))
        assertEquals("Not reported", advertisedFormats(intArrayOf(-1, 0), intArrayOf(AudioFormat.ENCODING_AC3)))
        assertEquals("Other encoding · Unknown rate", trackDescription(0, AudioFormat.ENCODING_AC3, -1))
    }

    @Test fun floatOutputIsNotDescribedAsIntegerPrecision() {
        assertEquals("32-bit float PCM · 48 kHz · 2 ch", trackDescription(48000, AudioFormat.ENCODING_PCM_FLOAT, 2))
        assertEquals("22.05 kHz", signalRate(22050))
    }
}
