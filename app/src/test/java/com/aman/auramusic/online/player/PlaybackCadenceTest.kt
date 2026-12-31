package com.aman.auramusic.online.player

import com.aman.auramusic.util.artworkSampleSize
import org.junit.Assert.*
import org.junit.Test

class PlaybackCadenceTest {
    @Test fun backgroundUpdatesSlowOnlyOutsideTimingCriticalWindows() {
        assertEquals(750L, progressDelayMs(false, false, false, 60000, 2000))
        assertEquals(150L, progressDelayMs(true, false, false, 60000, 0))
        assertEquals(150L, progressDelayMs(false, true, false, 60000, 0))
        assertEquals(150L, progressDelayMs(false, false, true, 60000, 0))
        assertEquals(150L, progressDelayMs(false, false, false, 3000, 2000))
        assertEquals(150L, progressDelayMs(false, false, false, 900, 0))
    }

    @Test fun fadeIsBoundedAndRecoversAfterSeek() {
        assertEquals(1f, fadeGain(8000, 10000, 2000), 0f)
        assertEquals(0.7071f, fadeGain(9000, 10000, 2000), .001f)
        assertEquals(.08f, fadeGain(11000, 10000, 2000), 0f)
        assertEquals(1f, fadeGain(200, 900, 2000), 0f)
        assertEquals(1f, fadeGain(900, 900, 0), 0f)
    }

    @Test fun panoramicPaletteInputsAreBoundedOnLongestAxis() {
        assertEquals(32, artworkSampleSize(8192, 120, 320))
        assertEquals(32, artworkSampleSize(120, 8192, 320))
        assertEquals(1, artworkSampleSize(320, 320, 320))
    }
}
