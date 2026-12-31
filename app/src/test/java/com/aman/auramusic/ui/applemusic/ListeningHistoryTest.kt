package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class ListeningHistoryTest {
    private val song = OnlineSong("a", "Title", "Artist")
    private val tracker = ListenTracker(RecentHistory(emptyList(), emptyMap()))
    private val detail get() = tracker.history.details.getValue(song.id)

    private fun begin() {
        tracker.select(song.id, 0)
        assertTrue(tracker.playing(song, 1000, 12345))
    }

    @Test fun preparingAndUnplayedSelectionsNeverEnterHistory() {
        tracker.select(song.id, 0)
        tracker.pause(300)
        tracker.select("b", 500)
        assertFalse(tracker.playing(song, 600, 12345))
        tracker.complete(700)
        assertTrue(tracker.history.songs.isEmpty())
    }

    @Test fun elapsedTimeExcludesPausesBufferingAndDuplicateCallbacks() {
        begin()
        assertFalse(tracker.playing(song, 1200, 12346))
        tracker.pause(3000)
        tracker.pause(7000)
        assertFalse(tracker.playing(song, 9000, 99345))
        tracker.complete(10500)
        tracker.complete(11000)
        tracker.select("b", 12000)
        assertEquals(ListenDetail(3500, ListenOutcome.COMPLETED), detail)
        assertEquals(12345L, tracker.history.timestamps[song.id])
    }

    @Test fun changingTrackBeforeEndMarksSkipWithoutCountingTransitionTime() {
        begin()
        tracker.select("b", 3100)
        assertEquals(ListenDetail(2100, ListenOutcome.SKIPPED), detail)
        assertEquals(listOf(song), tracker.history.songs)
    }

    @Test fun errorsAndShutdownAreNotSkips() {
        begin()
        tracker.fail(2300)
        tracker.select("b", 7100)
        assertEquals(ListenDetail(1300, ListenOutcome.PARTIAL), detail)
        begin()
        tracker.select(null, 2600)
        assertEquals(ListenDetail(1600, ListenOutcome.PARTIAL), detail)
    }

    @Test fun sameSongRetryPreservesListenAndRepeatStartsAnother() {
        begin()
        tracker.select(song.id, 2000)
        assertFalse(tracker.playing(song, 4000, 45678))
        tracker.complete(5000)
        assertEquals(ListenDetail(2000, ListenOutcome.COMPLETED), detail)
        assertTrue(tracker.playing(song, 5000, 77777))
        assertEquals(77777L, tracker.history.timestamps[song.id])
        assertEquals(1, tracker.history.songs.size)
        assertEquals(0L, detail.elapsedMs)
    }

    @Test fun checkpointsAreBoundedAndOnlyChangeDetails() {
        begin()
        val initial = tracker.history
        tracker.checkpoint(15999)
        assertSame(initial, tracker.history)
        tracker.checkpoint(16000)
        assertSame(initial.songs, tracker.history.songs)
        assertEquals(15000L, detail.elapsedMs)
        tracker.pause(16500)
        assertEquals(15500L, detail.elapsedMs)
    }

    @Test fun clearingActiveSongSurvivesPauseAndLateProgress() {
        begin()
        tracker.remove(song.id)
        assertFalse(tracker.playing(song, 4000, 99999))
        tracker.checkpoint(50000)
        tracker.complete(60000)
        assertTrue(tracker.history.details.isEmpty())
        assertTrue(tracker.history.timestamps.isEmpty())
        assertTrue(tracker.history.songs.isEmpty())
        tracker.select("b", 70000)
        tracker.playing(song.copy(id = "b"), 71000, 111111)
        tracker.remove(null)
        assertEquals(RecentHistory(emptyList(), emptyMap()), tracker.history)
    }

    @Test fun explicitReplayAfterClearStartsFreshButLateCallbacksStaySuppressed() {
        begin()
        tracker.remove(null)
        tracker.select(song.id, 2000)
        assertFalse(tracker.playing(song, 2200, 33333))
        tracker.select(song.id, 3000, restart = true)
        assertTrue(tracker.playing(song, 3200, 44444))
        tracker.complete(5000)
        assertEquals(44444L, tracker.history.timestamps[song.id])
        assertEquals(ListenDetail(1800, ListenOutcome.COMPLETED), detail)
    }

    @Test fun retentionEvictsMetadataTogetherAndLegacyRowsStayUnknown() {
        val legacy = RecentHistory(listOf(song), mapOf("a" to 12L))
        val records = ListenTracker(legacy)
        assertTrue(records.history.details.isEmpty())
        repeat(105) { i ->
            val track = song.copy(id = i.toString())
            records.select(track.id, i * 2000L)
            records.playing(track, i * 2000L, 50000L + i)
        }
        val ids = records.history.songs.map { it.id }.toSet()
        assertEquals(100, ids.size)
        assertEquals(ids, records.history.timestamps.keys)
        assertEquals(ids, records.history.details.keys)
        assertFalse("a" in ids)
    }

    @Test fun detailsRoundTripAndIgnoreInvalidOrOrphanRows() {
        val entries = mapOf("a" to ListenDetail(2345, ListenOutcome.SKIPPED), "b" to ListenDetail(1, ListenOutcome.COMPLETED))
        assertEquals(entries, decodeListens(encodeListens(entries), entries.keys))
        assertEquals(setOf("a"), decodeListens(encodeListens(entries), setOf("a")).keys)
        assertTrue(decodeListens("bad", entries.keys).isEmpty())
        assertTrue(decodeListens("""{"a":{"ms":-1,"outcome":"SKIPPED"},"b":{"ms":10,"outcome":"OTHER"}}""", entries.keys).isEmpty())
    }
}
