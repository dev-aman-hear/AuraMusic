package com.aman.auramusic.ui.applemusic

import org.junit.Assert.*
import org.junit.Test

class AppleMusicArtworkLyricsTest {
    private val cover = "https://mvod.itunes.apple.com/itunes-assets/HLSVideo211/v4/abc/default.m3u8"
    private val artist = "https://mvod.itunes.apple.com/itunes-assets/HLSMusic211/v4/xyz/default.m3u8"
    private val albumPage = """<amp-ambient-video class="editorial-video editorial-video--cover" src="$cover" playing="false">"""
    private val artistPage = """{"videoArtwork":{"dictionary":{"motionArtistSquare1x1":{"previewFrame":{"height":3840},"video":"$artist"}}}}"""

    @Test fun coverAndArtistPreviewsStaySeparate() {
        assertEquals(cover, MotionPreview.extract(albumPage, false))
        assertEquals(artist, MotionPreview.extract(artistPage, true))
        assertNull(MotionPreview.extract(albumPage, true))
        assertNull(MotionPreview.extract(artistPage, false))
    }

    @Test fun noVideoForUnrelatedOrMissingAssets() {
        assertNull(MotionPreview.extract(albumPage.replace("mvod.itunes.apple.com", "example.org"), false))
        assertNull(MotionPreview.extract(albumPage.replace("editorial-video--cover", "music-video"), false))
        assertNull(MotionPreview.extract("{}", true))
    }

    @Test fun suppliedTimestampsArePreserved() {
        val line = LyricLine(0, 4000, "One two", words = listOf(LyricWord(0, 350, "One"), LyricWord(600, 1200, "two")))
        assertSame(line, line.withPlaybackWords())
    }

    @Test fun estimatedWordsStayInTheirLine() {
        val words = LyricLine(1000, 3500, "one   two three!").withPlaybackWords().words
        assertEquals(listOf("one", "two", "three!"), words.map { it.text })
        assertEquals(1000L, words.first().startMs)
        assertEquals(3500L, words.last().endMs)
        assertTrue(words.all { it.startMs < it.endMs })
        assertTrue(words.zipWithNext().all { (a, b) -> a.endMs == b.startMs })
    }

    @Test fun noTimingForStaticTextOrInstrumentals() {
        assertTrue(LyricLine(0, 0, "Static").withPlaybackWords().words.isEmpty())
        assertTrue(LyricLine(0, 4000, "…", isInstrumental = true).withPlaybackWords().words.isEmpty())
        assertTrue(LyricLine(0, 40000, "End").withPlaybackWords().words.last().endMs < 5000L)
    }
}
