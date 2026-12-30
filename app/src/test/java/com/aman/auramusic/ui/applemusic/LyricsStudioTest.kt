package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.SongLyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class LyricsStudioTest {
    @Test fun storyFormatAndNewPalettesRoundTrip() {
        val story = LyricCardSpec("Track", "Singer", "Line 1\nLine 2", CardPalette.EMBER, false, CardFormat.STORY, centered = true, showBrand = false)
        val moss = story.copy(palette = CardPalette.MOSS, format = CardFormat.SQUARE, showBrand = true)
        for (spec in listOf(story, moss)) {
            val bytes = ByteArrayOutputStream()
            ObjectOutputStream(bytes).use { it.writeObject(spec) }
            val restored = ObjectInputStream(bytes.toByteArray().inputStream()).use { it.readObject() }
            assertEquals(spec, restored)
        }
        assertEquals(1080, CardFormat.STORY.widthPx)
        assertEquals(1920, CardFormat.STORY.heightPx)
    }

    @Test fun pendingCardRestoresOriginalMetadataAndStyleAfterTrackChange() {
        val original = LyricCardSpec("Fixture 1", "Artist A", "A\nB", CardPalette.PAPER, true)
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(original) }
        val current = original.copy(title = "Fixture 2", quote = "C", palette = CardPalette.TIDE)
        val restored = ObjectInputStream(bytes.toByteArray().inputStream()).use { it.readObject() }
        assertEquals(original, restored)
        assertTrue(restored != current)
    }

    @Test fun syncedLinesWinAndRepeatedTextRemainsIndividuallySelectable() {
        val lyrics = SongLyrics("Test", "Fixture", isSynced = true, plainLyrics = "Fallback",
            lines = listOf(LyricsLine(" Alpha ", 10), LyricsLine("  ", 20), LyricsLine("Alpha", 30)))
        assertEquals(listOf("Alpha", "Alpha"), studioLines(lyrics))
        assertEquals(listOf(1), toggleStudioLine(listOf(0, 1), 0))
    }

    @Test fun blankTimedLinesFallBackToPlainTextWithoutEmptyRows() {
        val lyrics = SongLyrics("Test", "Fixture", lines = listOf(LyricsLine(" ", 0)), plainLyrics = " A\r\n\r\nB \n")
        assertEquals(listOf("A", "B"), studioLines(lyrics))
        assertTrue(studioLines(null).isEmpty())
        assertTrue(studioLines(lyrics.copy(plainLyrics = "  ")).isEmpty())
    }

    @Test fun selectionIsBoundedInSongOrderAndCanBeCleared() {
        val selected = listOf(8, 3, 9, 1, 5).fold(emptyList<Int>(), ::toggleStudioLine)
        assertEquals(listOf(1, 3, 8, 9), selected)
        assertEquals(listOf(1, 3, 5, 9), toggleStudioLine(toggleStudioLine(selected, 8), 5))
        assertTrue(selected.fold(selected, ::toggleStudioLine).isEmpty())
    }
}
