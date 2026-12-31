package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.activeLyricIndex
import com.aman.auramusic.online.model.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PlaybackProjectionTest {
    @Test fun playheadChangesDoNotChangeTheShellButPlayerEventsDo() {
        val initial = PlaybackState(isPlaying = true, durationMs = 60000L)
        val next = initial.copy(currentPositionMs = 4200, bufferedPositionMs = 28000, activeLyricsLineIndex = 2)
        assertEquals(initial.shellState(), next.shellState())
        assertNotEquals(next.shellState(), next.copy(isPlaying = false).shellState())
        assertNotEquals(next.shellState(), next.copy(isBuffering = true).shellState())
        assertNotEquals(next.shellState(), next.copy(durationMs = 63000).shellState())
        assertEquals(4200L, next.currentPositionMs)
    }

    @Test fun lyricsMatchLastStartedLineAcrossSeeksAndEqualTimestamps() {
        val lines = List(1000) { LyricsLine(it.toString(), (it / 2 + 1) * 500L) }
        assertEquals(-1, emptyList<LyricsLine>().activeLyricIndex(0))
        assertEquals(-1, lines.activeLyricIndex(0, beforeFirst = -1))
        for (position in listOf(0L, 500L, 501L, 8100L, Long.MAX_VALUE, 1000L, 499L)) {
            assertEquals(lines.indexOfLast { it.startMs <= position }.coerceAtLeast(0), lines.activeLyricIndex(position))
        }
    }
}
