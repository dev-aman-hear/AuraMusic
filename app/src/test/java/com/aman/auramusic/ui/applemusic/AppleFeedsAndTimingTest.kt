package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.AuraExploreFeed
import com.aman.auramusic.online.model.AuraHomeFeed
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.themes.applemusic.SongSelection
import com.aman.auramusic.ui.themes.applemusic.explorePlan
import com.aman.auramusic.ui.themes.applemusic.homePlan
import org.junit.Assert.*
import org.junit.Test

class AppleFeedsAndTimingTest {
    @Test fun enhancedLyricsKeepSingerBeforeFirstWordTimestamp() {
        val song = com.aman.auramusic.online.lyrics.parser.LrcParser.parse(
            "[00:01.00]v1: <00:01.10>Hello\n[00:03.00][v2] <00:03.20>Reply")
        val lines = song.appleLines(6000)
        assertEquals(listOf(LyricVocalRole.DUET_LEFT, LyricVocalRole.DUET_RIGHT), lines.map { it.role })
        assertEquals("Reply", lines.last().text)
        assertEquals(3200L, lines.last().words.single().startMs)
    }
    @Test fun vocalLanesPreserveTimingAndFollowSingerChanges() {
        val lines = listOf(LyricLine(0, 10, "v1: Start"), LyricLine(10, 20, "[v2]"),
            LyricLine(20, 30, "Reply"), LyricLine(30, 40, "v1: Return")).withVocalLanes()
        assertEquals(listOf("Start", "Reply", "Return"), lines.map { it.text })
        assertEquals(LyricVocalRole.DUET_RIGHT, lines[1].role)
        assertEquals(20L, lines[1].startMs)
        assertEquals(LyricVocalRole.DUET_LEFT, lines.last().role)
    }

    @Test fun unmarkedLyricsRemainOnTheOriginalSide() {
        val lines = listOf(LyricLine(0, 100, "First"), LyricLine(100, 200, "Second"))
        assertEquals(lines, lines.withVocalLanes())
    }

    @Test fun lyricsAdvanceBetweenSamplesAndStopWhenPlaybackStalls() {
        val clock = LyricFrameClock(1000.0)
        assertEquals(1016L, clock.frame(16.0))
        assertEquals(1150L, clock.frame(134.0))
        clock.sample(1150)
        assertEquals(1166L, clock.frame(16.0))
        assertEquals(1510L, clock.frame(1000.0))
        assertEquals(1510L, clock.frame(30.0))
    }

    @Test fun jitterNeverRewindsButSeekingDoes() {
        val clock = LyricFrameClock(1200.0)
        clock.sample(1160)
        assertTrue(clock.frame(16.0) > 1200L)
        clock.sample(28000)
        assertEquals(28000L, clock.frame(0.0))
        clock.sample(500)
        assertEquals(500L, clock.frame(0.0))
    }

    @Test fun matchingTimestampsFocusTheFirstVoice() {
        val lines = listOf(LyricLine(50, 300, "A"), LyricLine(50, 300, "B"), LyricLine(300, 500, "C"))
        assertEquals(-1, lyricFocus(lines, 49))
        assertEquals(0, lyricFocus(lines, 50))
        assertEquals(0, lyricFocus(lines, 299))
        assertEquals(2, lyricFocus(lines, 300))
    }

    @Test fun duplicateUploadsDoNotHideAnotherArtistsVersion() {
        val song = OnlineSong("1", "One", "Artist")
        val cover = song.copy(id = "3", artist = "Another artist")
        val items = listOf(song, song.copy(title = "Other"), song.copy(id = "2", title = "ONE (Official Video)"), cover)
        assertEquals(listOf(song, cover), SongSelection().take(items, 8))
    }

    @Test fun explorePrefersFreshItemsAndDoesNotRepeatItsOwnSongs() {
        val songs = (1..45).map { OnlineSong(it.toString(), "Track $it", "Artist") }
        val home = homePlan(AuraHomeFeed(bestNewSongs = songs.take(5)), songs.take(10), songs.takeLast(3))
        val explore = explorePlan(AuraExploreFeed(newReleases = songs, freshCurrents = songs, samples = songs),
            songs, songs, songs, songs, home)
        val shown = explore.heroes + explore.newSongs + explore.currents + explore.samples + explore.videos
        assertTrue(shown.isNotEmpty())
        assertEquals(shown.distinct(), shown)
        assertTrue(shown.intersect((home.picks + home.recent + home.trending).toSet()).isEmpty())
    }
}
