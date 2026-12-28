package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PlaylistIntelligenceTest {
    private val a = OnlineSong("a", "Zulu", "Aaron", durationSeconds = 90, source = AudioSource.YOUTUBE)
    private val b = a.copy(id = "b", title = "Alpha", artist = "Jazz", durationSeconds = 180)
    private val c = a.copy(id = "c", title = "Mid", artist = "Jazz", durationSeconds = 0)
    private val library = listOf("One" to "Old", "Two" to "Old", "Untouched" to "Keep")
    private fun json(vararg tracks: OnlineSong) = tracks.joinToString(",", "[", "]") {
        JSONObject(encodeLibrarySong(it)).put("custom", "kept").toString()
    }
    private fun edit(merge: Boolean = false) = playlistEdit(linkedMapOf("One" to json(a, b, a), "Two" to json(b, c)),
        merge, mapOf("a" to 2, "b" to 6), emptyMap()) { if (it.id == "c") "Unavailable" else "Online" }

    @Test fun duplicatesAreScopedToOutputAndRemovalIsOptIn() {
        val bulk = edit()
        assertEquals(listOf(2), bulk.duplicates(emptySet()).toList())
        assertEquals(listOf(2, 3), edit(true).duplicates(emptySet()).toList())
        assertEquals(3, bulk.preview(PlaylistOrder.ORIGINAL, emptySet(), "").getValue("One").size)
        assertEquals(listOf(1, 2), bulk.preview(PlaylistOrder.ORIGINAL, setOf(0), "").getValue("One").map { it.index })
    }

    @Test fun sortingIsStablePerPlaylistWithUnknownDurationLast() {
        val bulk = edit()
        fun indices(order: PlaylistOrder) = bulk.preview(order, emptySet(), "").getValue("One").map { it.index }
        assertEquals(listOf(1, 0, 2), indices(PlaylistOrder.TITLE))
        assertEquals(listOf(0, 2, 1), indices(PlaylistOrder.ARTIST))
        assertEquals(listOf(0, 2, 1), indices(PlaylistOrder.DURATION))
        assertEquals(listOf(1, 0, 2), indices(PlaylistOrder.PLAYS))
        assertEquals(4, bulk.ordered(PlaylistOrder.DURATION).last().index)
    }

    @Test fun mergingPreservesOriginalsAndRawMetadata() {
        val session = edit(true)
        val plan = buildPlaylistPreview(session, PlaylistOrder.ORIGINAL, setOf(2, 3), "  Mix  ", library)
        assertEquals(library, plan.library.drop(1))
        assertEquals(setOf("Mix"), plan.payloads.keys)
        val tracks = JSONArray(plan.payloads.getValue("Mix"))
        assertEquals(listOf("a", "b", "c"), (0 until tracks.length()).map { tracks.getJSONObject(it).getString("id") })
        assertEquals("kept", tracks.getJSONObject(1).getString("custom"))
        assertEquals("Mix", JSONArray(plan.pairs).getJSONObject(0).getString("a"))
    }

    @Test fun bulkPreviewUpdatesOnlyChosenRowsAndPreservesOtherLists() {
        val session = edit()
        val excluded = session.rows.filter { it.availability == "Unavailable" }.map { it.index }.toSet()
        val preview = buildPlaylistPreview(session, PlaylistOrder.ORIGINAL, excluded, "", library)
        assertEquals(listOf(3, 1), preview.groups.values.map { it.size })
        assertEquals(library.last(), preview.library.last())
        assertEquals(5, session.rows.size)
        assertFalse(preview.payloads.containsKey("Untouched"))
    }

    @Test fun sourcesStayDistinctUnlessKnownDownloadMatches() {
        val songs = mapOf("List" to json(a, a.copy(source = AudioSource.JIOSAAVN), b, b.copy(id = "local_4", source = AudioSource.LOCAL)))
        val session = playlistEdit(songs, false, emptyMap<String, Int>(), mapOf((AudioSource.YOUTUBE to "b") to "local_4")) { "Online" }
        assertEquals(listOf(3), session.duplicates(emptySet()).toList())
    }

    @Test fun excludingFirstCopyKeepsLastUsableCopy() {
        assertTrue(edit().duplicates(setOf(0)).isEmpty())
        assertEquals(setOf(3), edit(true).duplicates(setOf(0)))
        val session = playlistEdit(mapOf("List" to json(a, a.copy(source = AudioSource.JIOSAAVN), a.copy(id = "local_1", source = AudioSource.LOCAL))),
            false, emptyMap<String, Int>(), mapOf((AudioSource.YOUTUBE to "a") to "local_1")) { "Online" }
        assertEquals(setOf(2), session.duplicates(emptySet()))
        assertTrue(session.duplicates(setOf(0)).isEmpty())
    }

    @Test fun cleanupOrderNeverExcludesTheOnlyReadableCopy() {
        val missing = a.copy(source = AudioSource.LOCAL, streamUrl = "/missing")
        val valid = missing.copy(streamUrl = "/present")
        val edit = playlistEdit(mapOf("One" to json(missing, valid, b)), false, emptyMap<String, Int>(), emptyMap()) {
            if (it.streamUrl == "/missing") "Unavailable" else "On device"
        }
        val unavailable = setOf(0)
        val duplicatesFirst = edit.duplicates(emptySet()) + unavailable
        val unavailableFirst = unavailable + edit.duplicates(unavailable)
        assertEquals(setOf(0), duplicatesFirst)
        assertEquals(duplicatesFirst, unavailableFirst)
        assertEquals(listOf(1, 2), edit.preview(PlaylistOrder.ORIGINAL, duplicatesFirst, "").getValue("One").map { it.index })
    }

    @Test fun offlineCollectionsReserveTheirNames() {
        val names = offlinePlaylistNames(listOf(a.copy(album = "My album")), mapOf("a" to "/music/Car"))
        for (name in listOf("my album", "Car", "/music/Car", "On Repeat", "Quick Hits")) {
            assertFalse(playlistNameAllowed(name, names))
        }
    }

    @Test fun unsafeNamesAndEmptyResultsAreRejected() {
        listOf("", " ONE ", "Liked Songs", "Downloaded", "x".repeat(81)).forEach {
            assertFalse(playlistNameAllowed(it, listOf("One")))
        }
        assertTrue(playlistNameAllowed("New list", listOf("One")))
        assertThrows(IllegalArgumentException::class.java) { edit().preview(PlaylistOrder.TITLE, setOf(3, 4), "") }
        assertThrows(IllegalArgumentException::class.java) { edit(true).preview(PlaylistOrder.ORIGINAL, emptySet(), " ") }
    }

    @Test fun damagedOrPendingTracksBlockTheEntireOperation() {
        for (raw in listOf("[{}]", "[]", "not-json", json(a.copy(id = "${IMPORT_PENDING_PREFIX}9")))) {
            assertThrows(Exception::class.java) {
                playlistEdit(mapOf("Good" to json(a), "Bad" to raw), true, emptyMap<String, Int>(), emptyMap()) { "Online" }
            }
        }
    }
}
