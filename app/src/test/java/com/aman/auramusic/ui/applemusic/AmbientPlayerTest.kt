package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.SongLyrics
import org.junit.Assert.*
import org.junit.Test

class AmbientPlayerTest {
    private val lyrics = SongLyrics("Track", "Artist", lines = listOf(
        LyricsLine(" Test A ", 1500, 2500), LyricsLine("Test B", 3000), LyricsLine("  ", 6000)
    ), isSynced = true)

    @Test fun respectsLeadInGapsAndBlankLines() {
        assertNull(ambientLyric(lyrics, 1499))
        assertEquals("Test A", ambientLyric(lyrics, 1500))
        assertNull(ambientLyric(lyrics, 2500))
        assertEquals("Test B", ambientLyric(lyrics, 3000))
        assertEquals("Test B", ambientLyric(lyrics, 5999))
        assertNull(ambientLyric(lyrics, 6000))
    }

    @Test fun ignoresMissingAndUnsyncedText() {
        assertNull(ambientLyric(null, 2000))
        assertNull(ambientLyric(lyrics.copy(isSynced = false), 2000))
        assertNull(ambientLyric(lyrics.copy(lines = emptyList()), 2000))
    }

    @Test fun oledShiftStaysWithinPaddingAndCycles() {
        val positions = (0L..7L).map(::ambientShift)
        assertEquals(8, positions.distinct().size)
        assertTrue(positions.all { (x, y) -> x in -6..6 && y in -6..6 })
        assertEquals(ambientShift(0), ambientShift(8))
        assertEquals(ambientShift(7), ambientShift(-1))
    }
}
