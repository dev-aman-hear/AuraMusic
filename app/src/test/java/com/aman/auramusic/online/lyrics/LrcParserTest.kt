package com.aman.auramusic.online.lyrics

import com.aman.auramusic.online.lyrics.parser.LrcParser
import com.aman.auramusic.online.player.LyricsOffsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun appliesPositiveOffsetAndClampsNegativeTimestampsToZero() {
        val lrc = """
            [offset:+500]
            [00:00.20]Intro line
            [00:02.00]Second line
        """.trimIndent()

        val parsed = LrcParser.parse(lrc, trackName = "T", artistName = "A", durationSeconds = 10L)

        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(0L, parsed.lines[0].startMs)
        assertEquals(1_500L, parsed.lines[0].endMs)
        assertEquals(1_500L, parsed.lines[1].startMs)
        assertEquals(10_000L, parsed.lines[1].endMs)
    }

    @Test
    fun appliesNegativeOffsetToLinesAndWords() {
        val lrc = """
            [offset:-1000]
            [00:01.50]<00:01.50>Hello <00:02.00>world<00:02.60>
        """.trimIndent()

        val parsed = LrcParser.parse(lrc, durationSeconds = 10L)

        assertTrue(parsed.isSynced)
        assertTrue(parsed.isWordSynced)
        assertEquals(1, parsed.lines.size)
        val line = parsed.lines[0]
        assertEquals(2_500L, line.startMs)
        assertEquals(2, line.words.size)
        assertEquals(2_500L, line.words[0].startMs)
        assertEquals(3_000L, line.words[0].endMs)
        assertEquals(3_000L, line.words[1].startMs)
        assertEquals(3_600L, line.words[1].endMs)
    }

    @Test
    fun ignoresInvalidOrOutOfRangeOffsetTags() {
        for (tag in listOf("[offset:60001]", "[offset:-60001]", "[offset:abc]", "[offset:999999999999999999999]")) {
            val lrc = "$tag\n[00:05.00]Line"
            val parsed = LrcParser.parse(lrc)
            assertEquals(tag, 5_000L, parsed.lines.single().startMs)
        }
    }

    @Test
    fun expandsMultiTimestampChorusLinesAndShiftsWordTimings() {
        val lrc = """
            [00:10.00][01:00.00]<00:10.20>Sing <00:10.60>along<00:11.10>
            [00:20.00]Verse
        """.trimIndent()

        val parsed = LrcParser.parse(lrc, durationSeconds = 90L)

        assertTrue(parsed.isSynced)
        assertTrue(parsed.isWordSynced)
        assertEquals(3, parsed.lines.size)

        val firstChorus = parsed.lines[0]
        val verse = parsed.lines[1]
        val secondChorus = parsed.lines[2]

        assertEquals(10_000L, firstChorus.startMs)
        assertEquals(20_000L, firstChorus.endMs)
        assertEquals(10_200L, firstChorus.words[0].startMs)
        assertEquals(10_600L, firstChorus.words[0].endMs)
        assertEquals(10_600L, firstChorus.words[1].startMs)
        assertEquals(11_100L, firstChorus.words[1].endMs)

        assertEquals(20_000L, verse.startMs)
        assertEquals(60_000L, verse.endMs)

        assertEquals(60_000L, secondChorus.startMs)
        assertEquals(90_000L, secondChorus.endMs)
        assertEquals("Sing along", secondChorus.lineText)
        assertEquals(60_200L, secondChorus.words[0].startMs)
        assertEquals(60_600L, secondChorus.words[0].endMs)
        assertEquals(60_600L, secondChorus.words[1].startMs)
        assertEquals(61_100L, secondChorus.words[1].endMs)
    }

    @Test
    fun usesTrailingClosingTimestampAndBoundsWordEnds() {
        val lrc = """
            [00:15.00]<00:15.30>word<00:15.90>
            [00:16.20]<00:16.20>short
            [00:16.50]Next
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)

        val firstWord = parsed.lines[0].words.single()
        assertEquals("word", firstWord.text)
        assertEquals(15_300L, firstWord.startMs)
        assertEquals(15_900L, firstWord.endMs)

        val secondLine = parsed.lines[1]
        val secondWord = secondLine.words.single()
        assertEquals(16_200L, secondWord.startMs)
        assertEquals(16_500L, secondWord.endMs)
        assertTrue(secondWord.endMs >= secondWord.startMs + 1L)
        assertTrue(secondWord.endMs <= secondLine.endMs)
    }

    @Test
    fun enforcesPositiveWordDurationAndClampsAgainstNextWordStart() {
        val lrc = """
            [offset:+500]
            [00:00.10]<00:00.10>Hi <00:00.20>there<00:00.60>
            [00:01.00]<00:01.00>A<00:01.80> <00:01.40>B<00:01.40>
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)

        val firstLineWords = parsed.lines[0].words
        assertEquals(0L, firstLineWords[0].startMs)
        assertEquals(1L, firstLineWords[0].endMs)
        assertEquals(0L, firstLineWords[1].startMs)
        assertEquals(100L, firstLineWords[1].endMs)

        val secondLineWords = parsed.lines[1].words
        assertEquals(500L, secondLineWords[0].startMs)
        assertEquals(900L, secondLineWords[0].endMs)
        assertEquals(900L, secondLineWords[1].startMs)
        assertEquals(901L, secondLineWords[1].endMs)
    }

    @Test
    fun preservesUntaggedLeadingWordBeforeFirstWordTimestamp() {
        val lrc = "[00:10.00]Hello <00:10.50>world<00:11.00>"
        val parsed = LrcParser.parse(lrc)

        val line = parsed.lines.single()
        assertNull(line.singerPrefix)
        assertEquals("Hello world", line.lineText)
        assertEquals(2, line.words.size)
        assertEquals("Hello", line.words[0].text)
        assertEquals(10_000L, line.words[0].startMs)
        assertEquals(10_500L, line.words[0].endMs)
        assertEquals("world", line.words[1].text)
        assertEquals(10_500L, line.words[1].startMs)
        assertEquals(11_000L, line.words[1].endMs)
    }

    @Test
    fun preservesSingerPrefixBeforeFirstWordTimestamp() {
        val lrc = "[00:10.00]v1: <00:10.10>Hello <00:10.50>there<00:10.90>"
        val parsed = LrcParser.parse(lrc)

        val line = parsed.lines.single()
        assertEquals("v1:", line.singerPrefix)
        assertEquals("Hello there", line.lineText)
        assertEquals(2, line.words.size)
    }

    @Test
    fun supportsOneTwoThreeDigitFractionsAndThreeDigitMinutes() {
        val lrc = """
            [1:02.5]One digit
            [02:03.05]Two digits
            [123:45.678]Three digit minutes
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)

        assertEquals(3, parsed.lines.size)
        assertEquals(62_500L, parsed.lines[0].startMs)
        assertEquals(123_050L, parsed.lines[1].startMs)
        assertEquals(7_425_678L, parsed.lines[2].startMs)
    }

    @Test
    fun handlesBlankAndMalformedInputsGracefully() {
        for (input in listOf("", "   \n  ", "[ti:Title]\n[ar:Artist]", "[00:75.00]Bad sec", "[00:10.00]   ", "just plain text")) {
            val parsed = LrcParser.parse(input, plainLyrics = "fallback")
            assertFalse(input, parsed.isSynced)
            assertFalse(input, parsed.isWordSynced)
            assertTrue(input, parsed.lines.isEmpty())
            assertEquals("fallback", parsed.plainLyrics)
        }
    }

    @Test
    fun stripsUtf8BomOnFirstLine() {
        val parsed = LrcParser.parse("\uFEFF[00:01.00]First")
        assertTrue(parsed.isSynced)
        assertEquals(1_000L, parsed.lines.single().startMs)
    }

    @Test
    fun lyricsOffsetsClampStepAndEffectivePosition() {
        assertEquals(LyricsOffsets.MIN_OFFSET_MS, LyricsOffsets.clamp(-25_000L))
        assertEquals(LyricsOffsets.MAX_OFFSET_MS, LyricsOffsets.clamp(25_000L))
        assertEquals(1_200L, LyricsOffsets.step(1_000L, 200L))
        assertEquals(LyricsOffsets.MAX_OFFSET_MS, LyricsOffsets.step(14_900L, 500L))
        assertEquals(LyricsOffsets.MIN_OFFSET_MS, LyricsOffsets.step(-14_900L, -500L))
        assertEquals(LyricsOffsets.MAX_OFFSET_MS, LyricsOffsets.step(100L, Long.MAX_VALUE))
        assertEquals(LyricsOffsets.MIN_OFFSET_MS, LyricsOffsets.step(100L, Long.MIN_VALUE))

        assertEquals(1_500L, LyricsOffsets.effectivePositionMs(1_000L, -500L))
        assertEquals(500L, LyricsOffsets.effectivePositionMs(1_000L, 500L))
        assertEquals(0L, LyricsOffsets.effectivePositionMs(200L, 500L))
        assertEquals(1_000L, LyricsOffsets.effectivePositionMs(1_000L, 0L))
    }

    @Test
    fun lyricsOffsetsFormattingUsesLocaleSafeLabels() {
        assertEquals("0.0s", LyricsOffsets.formatOffset(0L))
        assertEquals("0.0s", LyricsOffsets.formatOffset(-10L))
        assertEquals("-0.4s (earlier)", LyricsOffsets.formatOffset(-400L))
        assertEquals("+0.6s (later)", LyricsOffsets.formatOffset(600L))
        assertEquals("0.0s", LyricsOffsets.formatOffsetShort(0L))
        assertEquals("-0.4s", LyricsOffsets.formatOffsetShort(-400L))
        assertEquals("+0.6s", LyricsOffsets.formatOffsetShort(600L))
    }

    @Test
    fun lyricsOffsetsPruneAndPutRemovesZeroAndCapsOldest() {
        var map: Map<String, Long> = emptyMap()
        for (i in 0 until LyricsOffsets.MAX_ENTRIES + 5) {
            map = LyricsOffsets.pruneAndPut(map, "song_$i", 200L)
        }
        assertEquals(LyricsOffsets.MAX_ENTRIES, map.size)
        assertNull(map["song_0"])
        assertNull(map["song_4"])
        assertEquals(200L, map["song_5"])
        assertEquals(200L, map["song_${LyricsOffsets.MAX_ENTRIES + 4}"])

        val removed = LyricsOffsets.pruneAndPut(map, "song_5", 0L)
        assertEquals(LyricsOffsets.MAX_ENTRIES - 1, removed.size)
        assertNull(removed["song_5"])
    }

    @Test
    fun lyricsOffsetsEncodeDecodeRoundTripAndRejectMalformedJson() {
        val original = linkedMapOf(
            "track::artist::180" to -500L,
            "other::singer::200" to 1_200L,
            "zero::skip::100" to 0L
        )
        val encoded = LyricsOffsets.encode(original)
        val decoded = LyricsOffsets.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals(-500L, decoded["track::artist::180"])
        assertEquals(1_200L, decoded["other::singer::200"])

        for (bad in listOf(null, "", "   ", "[]", "{bad json")) {
            assertTrue(bad.orEmpty(), LyricsOffsets.decode(bad).isEmpty())
        }

        val mixed = """{"ok":400,"str":"nope","bool":true,"obj":{},"arr":[],"frac":12.5,"zero":0,"":300,"big":99999}"""
        val parsedMixed = LyricsOffsets.decode(mixed)
        assertEquals(2, parsedMixed.size)
        assertEquals(400L, parsedMixed["ok"])
        assertEquals(LyricsOffsets.MAX_OFFSET_MS, parsedMixed["big"])
    }
}
