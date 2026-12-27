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
    @Test fun providerChangesSidesOnlyWhenTheSingerChanges() {
        val json = """{"metadata":{"title":"Example","artist":"A, B","totalDuration":"3:48.621"},
            "lyrics":[{"time":9270,"element":{"singer":"lead"}},
            {"time":17430,"element":{"singer":"lead"}},
            {"time":75920,"element":{"singer":"guest"}},
            {"time":100000,"element":{"singer":"v1000"}},
            {"time":166439,"element":{"singer":"lead"}}]}"""
        val timings = VocalTiming.parse(json, "Example", "A & B", 229)
        val match = VocalTiming.match(listOf(9270,17430,75920,100000,166440), timings)
        assertEquals(listOf(LyricVocalRole.DUET_LEFT, LyricVocalRole.DUET_LEFT,
            LyricVocalRole.DUET_RIGHT, LyricVocalRole.SHARED, LyricVocalRole.DUET_LEFT), match.values.toList())
        assertTrue(VocalTiming.parse(json, "Example", "A", 270).isEmpty())
        assertTrue(VocalTiming.parse(json, "Example", "Another", 229).isEmpty())
        assertTrue(VocalTiming.match(listOf(0L,1000L), timings).isEmpty())
    }
    @Test fun ttmlAgentsKeepWordTimingAndSharedLines() {
        val xml = """<tt xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body><div>
            <p ttm:agent="v3" begin="00:00:01.100" end="2s"><span begin="1.2s" end="1.8s">First</span></p>
            <p ttm:agent="v4" begin="2s">Second</p>
            <p ttm:agent="v3+v4" begin="3s">Together</p>
            <p ttm:agent="v1000" begin="4s">Group</p>
        </div></body></tt>"""
        val song = com.aman.auramusic.online.player.LocalLyricsLoader.parseLyricsText(xml,"","",5)!!
        val lines = song.appleLines(5000)
        assertEquals(listOf(LyricVocalRole.DUET_LEFT, LyricVocalRole.DUET_RIGHT,
            LyricVocalRole.SHARED, LyricVocalRole.SHARED), lines.map { it.role })
        assertEquals(1200L, lines.first().words.single().startMs)
        assertEquals("Second", lines[1].text)
    }

    @Test fun namedSectionsAndInlineGroupKeepTheLead() {
        val lines = listOf("[Verse 1: Ari]", "First", "Sam: Second", "[Both] Together", "Again")
            .map { LyricLine(0, 100, it) }.withVocalLanes("Ari & Sam")
        assertEquals(listOf(LyricVocalRole.DUET_LEFT, LyricVocalRole.DUET_RIGHT,
            LyricVocalRole.SHARED, LyricVocalRole.DUET_RIGHT), lines.map { it.role })
    }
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
