package com.aman.auramusic.online.player

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class SectionRepeatTest {
    private val song = OnlineSong("1", "A", "B")
    private val loop = SectionRepeat()
    private val section = LoopRange(1000, 3000)
    private fun start() = assertTrue(loop.start(song, song, 5000, section, 0))
    private fun tick(p: Long, now: Long, playing: Boolean = true) = loop.rewind(p, 5000, playing, now)

    @Test fun validatesBothBoundaries() {
        assertTrue(LoopRange(0, 2000).valid(3500))
        assertFalse(LoopRange(-1, 2000).valid(5000))
        assertFalse(LoopRange(0, 1999).valid(5000))
        assertFalse(LoopRange(0, 2001).valid(3500))
        assertFalse(section.valid(0))
        assertFalse(LoopRange(3000, 1000).valid(5000))
    }

    @Test fun rejectsStaleEditorAndMismatchedSource() {
        for (other in listOf(null, song.copy(id = "2"), song.copy(source = AudioSource.LOCAL))) {
            assertFalse(loop.start(song, other, 5000, section, 0))
        }
        assertNull(loop.range.value)
    }

    @Test fun rewindsOncePerCrossingEvenWithOldProgress() {
        start()
        assertNull(tick(3900, 20))
        assertNull(tick(1000, 80))
        assertNull(tick(2999, 2000))
        assertEquals(1000L, tick(3000, 2080))
        assertNull(tick(3190, 2200))
        assertTrue(loop.awaitingSeek)
        assertNull(tick(1100, 2300))
        assertFalse(loop.awaitingSeek)
        assertEquals(1000L, tick(3100, 4300))
    }

    @Test fun pauseAndSeekRespectLoop() {
        start()
        loop.manualSeek(2000)
        assertNull(tick(2000, 100))
        assertNull(tick(3000, 1100, false))
        assertEquals(1000L, tick(3000, 2500))
        loop.manualSeek(3000)
        assertNull(loop.range.value)
        start()
        loop.manualSeek(999)
        assertNull(loop.range.value)
    }

    @Test fun manualSeekJustBeforeEndStillRewindsOnNextSample() {
        start()
        loop.manualSeek(2999)
        assertEquals(1000L, tick(3149, 150))
        assertNull(tick(3200, 170))
    }

    @Test fun pausedSampleAcknowledgesSeekWithoutStartingPlayback() {
        start()
        assertNull(tick(1000, 200, false))
        assertNull(tick(3000, 6000, false))
        assertEquals(1000L, tick(3150, 6150))
    }

    @Test fun failedSeekAndShorterDurationFailOpen() {
        start()
        assertNull(tick(3200, 4100))
        assertNull(loop.range.value)
        start()
        assertNull(loop.rewind(1000, 4200, true, 100))
        assertNull(loop.range.value)
    }

    @Test fun clearDisarmsNextTrack() {
        start()
        loop.clear()
        assertNull(tick(1000, 40))
        assertNull(tick(3000, 2100))
    }
}
