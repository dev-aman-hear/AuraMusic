// Adapted from Levyra DeepSound, skins/apple-music-style (GPL-3.0).
package com.aman.auramusic.ui.applemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.LyricsWord
import com.aman.auramusic.online.lyrics.model.SongLyrics

class AppleLyricsModelTest {
    private fun line(start: Long, end: Long, text: String = "line $start", role: LyricVocalRole = LyricVocalRole.MAIN) =
        LyricLine(startMs = start, endMs = end, text = text, role = role)

    @Test
    fun backgroundVocalsAttachToTheirMainLine() {
        val rows = appleLyricsRows(
            listOf(line(1_000, 3_000), line(2_000, 3_500, role = LyricVocalRole.BACKGROUND), line(4_000, 6_000)),
            synced = true, showSecondaryVoices = true
        )
        val first = rows[0] as AppleLyricsRow.Vocal
        assertEquals(2, rows.size)
        assertEquals(1, first.background.size)
        assertEquals(3_500L, first.endMs)
    }

    @Test
    fun hidingSecondaryVoicesDropsBackgroundOnly() {
        val rows = appleLyricsRows(
            listOf(line(1_000, 3_000), line(2_000, 3_500, role = LyricVocalRole.BACKGROUND), line(4_000, 6_000, role = LyricVocalRole.DUET_RIGHT)),
            synced = true, showSecondaryVoices = false
        )
        assertEquals(2, rows.size)
        assertTrue((rows[0] as AppleLyricsRow.Vocal).background.isEmpty())
        assertEquals(AppleLyricsSide.END, (rows[1] as AppleLyricsRow.Vocal).side)
        assertTrue((rows[1] as AppleLyricsRow.Vocal).duet)
    }

    @Test
    fun longGapsAndIntroBecomeInstrumentalRows() {
        val rows = appleLyricsRows(listOf(line(8_000, 10_000), line(18_000, 20_000), line(21_000, 22_000)), synced = true, showSecondaryVoices = true)
        assertTrue(rows[0] is AppleLyricsRow.Instrumental)
        assertTrue(rows[2] is AppleLyricsRow.Instrumental)
        assertEquals(5, rows.size)
        assertEquals(10_000L, rows[2].startMs)
        assertEquals(18_000L, rows[2].endMs)
    }

    @Test
    fun shortGapsStayVocal() {
        val rows = appleLyricsRows(listOf(line(1_000, 2_000), line(8_500, 9_000)), synced = true, showSecondaryVoices = true)
        assertTrue(rows.none { it is AppleLyricsRow.Instrumental })
    }

    @Test
    fun moveDurationFollowsTheAppleGapCurve() {
        assertEquals(480L, appleLyricsMoveDurationMs(0))
        assertEquals(480L, appleLyricsMoveDurationMs(200))
        assertEquals(750L, appleLyricsMoveDurationMs(750))
        assertEquals(750L, appleLyricsMoveDurationMs(5_000))
        assertEquals(615L, appleLyricsMoveDurationMs(475))
    }

    @Test
    fun focusAnticipatesTheNextLineByItsMoveDuration() {
        val rows = appleLyricsRows(listOf(line(1_000, 3_000), line(3_000, 5_000)), synced = true, showSecondaryVoices = true)
        val leads = appleLyricsLeads(rows)
        assertEquals(480L, leads[1])
        assertEquals(-1, appleLyricsFocusIndex(rows, leads, 500))
        assertEquals(0, appleLyricsFocusIndex(rows, leads, 2_400))
        assertEquals(1, appleLyricsFocusIndex(rows, leads, 2_600))
        assertEquals(1, appleLyricsFocusIndex(rows, leads, 60_000))
    }

    @Test
    fun seekBackwardsReturnsToEarlierFocus() {
        val rows = appleLyricsRows((0 until 200).map { line(it * 2_000L + 1_000, it * 2_000L + 2_800) }, synced = true, showSecondaryVoices = true)
        val leads = appleLyricsLeads(rows)
        assertEquals(150, appleLyricsFocusIndex(rows, leads, 301_500))
        assertEquals(10, appleLyricsFocusIndex(rows, leads, 21_500))
    }

    @Test
    fun staggerMatchesItemAnimatorDelays() {
        assertEquals(0L, appleLyricsStaggerDelayMs(4, 4))
        assertEquals(0L, appleLyricsStaggerDelayMs(2, 4))
        assertEquals(25L, appleLyricsStaggerDelayMs(5, 4))
        assertEquals(44L, appleLyricsStaggerDelayMs(6, 4))
        assertEquals(56L, appleLyricsStaggerDelayMs(7, 4))
        assertEquals(63L, appleLyricsStaggerDelayMs(8, 4))
        assertEquals(63L, appleLyricsStaggerDelayMs(30, 4))
    }

    @Test
    fun emphasisAppliesOnlyToLongWords() {
        assertTrue(appleLyricsEmphasized(LyricWord(0, 1_400, "love")))
        assertFalse(appleLyricsEmphasized(LyricWord(0, 600, "love")))
        assertFalse(appleLyricsEmphasized(LyricWord(0, 1_400, "a")))
        assertEquals(1f, appleLyricsEmphasisScale(1_000), 0.0001f)
        assertEquals(1.14f, appleLyricsEmphasisScale(5_000), 0.0001f)
        assertEquals(0f, appleLyricsEmphasisEnvelope(0, 0, 1_400, 0, 4), 0.0001f)
        assertTrue(appleLyricsEmphasisEnvelope(500, 0, 1_400, 0, 4) > 0f)
    }

    @Test
    fun liftSpringSettlesAtTarget() {
        assertEquals(0f, appleLyricsLiftFraction(0), 0.0001f)
        assertEquals(1f, appleLyricsLiftFraction(3_000), 0.02f)
    }

    @Test
    fun auraPreservesEnhancedLrcTimingAndInfersMissingLineEnds() {
        val lyrics = SongLyrics("Track", "Artist", lines = listOf(
            LyricsLine("One two", 1000, words = listOf(
                LyricsWord("One", 1000, 1400), LyricsWord("two", 1400, 1800)
            )),
            LyricsLine("Three", 2000)
        ), isSynced = true, isWordSynced = true)
        val lines = lyrics.appleLines(3000)
        assertEquals(2000L, lines.first().endMs)
        assertEquals(3000L, lines.last().endMs)
        val timed = buildTimedLyricText(lines[0].text, lines[0].words)
        assertEquals(4, timed.words.last().startIndex)
        assertEquals(1400L, timed.words.last().startMs)
        assertEquals(1800L, timed.words.last().endMs)
    }

    @Test
    fun staticLyricsPreserveStanzasAndEmptyTracksDoNotCreateRows() {
        val lyrics = SongLyrics("Song", "Artist", plainLyrics = "First\n\nSecond")
        assertEquals(listOf("First", "", "Second"), lyrics.appleLines(0).map { it.text })
        val blank = lyrics.copy(plainLyrics = null)
        assertTrue(appleLyricsRows(blank.appleLines(0), false, false).isEmpty())
    }
}
