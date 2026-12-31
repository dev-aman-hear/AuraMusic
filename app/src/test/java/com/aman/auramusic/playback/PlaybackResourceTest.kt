package com.aman.auramusic.playback

import com.aman.auramusic.online.player.PlaybackCheckpoint
import com.aman.auramusic.util.artworkSampleSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResourceTest {
    @Test fun artworkIsSampledBeforeDecoding() {
        assertEquals(1, artworkSampleSize(512, 512))
        assertEquals(2, artworkSampleSize(513, 256))
        assertEquals(4, artworkSampleSize(256, 2048))
        assertEquals(8, artworkSampleSize(3000, 3000))
        assertEquals(1, artworkSampleSize(-1, -1))
    }

    @Test fun irregularTicksSaveOncePerIntervalAndResetOnTrackChange() {
        val checkpoint = PlaybackCheckpoint()
        assertFalse(checkpoint.due("a", 10))
        assertFalse(checkpoint.due("a", 5009))
        assertTrue(checkpoint.due("a", 5555))
        assertFalse(checkpoint.due("a", 5600))
        assertFalse(checkpoint.due("b", 10600))
        assertTrue(checkpoint.due("b", 15600))
    }
}
