package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryPersistenceTest {
    private val song = OnlineSong(
        id = "a", title = "Song \"A\"\n[1], \\ \u266b", artist = "Two & Three", album = "Album",
        artworkUrl = "", durationSeconds = 5000000000L, source = AudioSource.LOCAL,
        streamUrl = "content://media/1", bitrate = "Lossless", format = "FLAC",
        extractorTier = "Device Storage", audioCodec = "FLAC", lyrics = "not persisted"
    )

    @Test fun songRowsKeepExactlyTheExistingFieldsAndEscapeMetadata() {
        val json = JSONObject(encodeLibrarySong(song))
        val fields = mapOf(
            "id" to song.id, "title" to song.title, "artist" to song.artist, "album" to song.album,
            "artworkUrl" to song.artworkUrl, "streamUrl" to song.streamUrl, "source" to "LOCAL",
            "format" to song.format, "bitrate" to song.bitrate, "audioCodec" to song.audioCodec,
            "extractorTier" to song.extractorTier
        )
        assertEquals(fields.size + 1, json.length())
        fields.forEach { (key, value) -> assertEquals(value, json.getString(key)) }
        assertEquals(song.durationSeconds, json.getLong("durationSeconds"))
    }

    @Test fun rotatingFullHistoryEncodesOneNewRowAndDropsOldRows() {
        var encodes = 0
        val cache = HistoryRows { encodes++; encodeLibrarySong(it) }
        val history = List(100) { song.copy(id = it.toString()) }
        cache.encode(history)
        val next = listOf(song) + history.take(99)
        val rows = JSONArray(cache.encode(next))
        assertEquals(101, encodes)
        assertEquals(100, rows.length())
        next.forEachIndexed { i, track -> assertEquals(track.id, rows.getJSONObject(i).getString("id")) }
        cache.encode(next.reversed())
        assertEquals(101, encodes)
        assertEquals("[]", cache.encode(emptyList()))
        cache.encode(listOf(song))
        assertEquals(102, encodes)
    }

    @Test fun sameIdReplacementAndTimestampOnlyChangesArePreserved() {
        val rows = HistoryRows()
        rows.encode(listOf(song))
        val replacement = song.copy(title = "Different")
        val result = JSONArray(rows.encode(listOf(replacement, song)))
        assertEquals("Different", result.getJSONObject(0).getString("title"))
        assertEquals(song.title, result.getJSONObject(1).getString("title"))
        val state = RecentHistory(listOf(song), mapOf("a" to 5L, "zero" to 0L, "negative" to -1L))
        val stamps = JSONObject(state.encodeTimestamps())
        assertEquals(1, stamps.length())
        assertEquals(5L, stamps.getLong("a"))
        assertEquals(6L, JSONObject(state.copy(timestamps = mapOf("a" to 6L)).encodeTimestamps()).getLong("a"))
    }

    @Test fun incrementalImportKeepsFirstMatchAndCoverAcrossBatches() {
        val matches = ImportMatches()
        assertEquals("[]", matches.encode())
        matches.add(song)
        matches.add(song.copy(id = "b"))
        val first = matches.encode()
        matches.add(song.copy(title = "Later match", artworkUrl = "cover"))
        assertEquals(first, matches.encode())
        matches.add(song.copy(id = "c", artworkUrl = "other"))
        val final = JSONArray(matches.encode())
        assertEquals(3, matches.size)
        assertEquals(3, final.length())
        assertEquals(listOf("a", "b", "c"), (0..2).map { final.getJSONObject(it).getString("id") })
        assertEquals(song.title, final.getJSONObject(0).getString("title"))
        assertEquals("cover", matches.firstArtwork)
    }

    @Test fun checkpointsCopyOnlyNewRowsAndCompactWithoutLosingOrder() {
        val matches = ImportMatches()
        val key = "custom_playlist_2_My \"Mix\""
        val data = mutableMapOf<String, String>()
        var count = 0
        fun apply(change: ImportCheckpoint) {
            change.writeTo(key, count) { name, value ->
                if (value == null) data.remove(name) else data[name] = value
            }
            count = change.parts
        }
        fun read() = readPlaylistParts(data.getValue(key), count) { data[playlistPartKey(key, it)] }
        repeat(100) { batch ->
            repeat(3) { offset -> matches.add(song.copy(id = (batch * 3 + offset).toString())) }
            val change = checkNotNull(matches.checkpoint(count, false))
            assertEquals(3, JSONArray(change.json).length())
            apply(change)
            if (batch == 40) assertEquals(123, JSONArray(read()).length())
        }
        matches.add(song.copy(id = "0"))
        assertEquals(null, matches.checkpoint(count, false))
        val partial = read()
        apply(checkNotNull(matches.checkpoint(count, true)))
        assertEquals(partial, read())
        assertEquals(setOf(key), data.keys)
        val saved = JSONArray(read())
        assertEquals(300, saved.length())
        repeat(300) { assertEquals(it.toString(), saved.getJSONObject(it).getString("id")) }
    }

    @Test fun replacementRemovesOldPartsAndResavingRestartsWithAllMatches() {
        val matches = ImportMatches()
        matches.add(song)
        matches.checkpoint(0, false)
        matches.add(song.copy(id = "b"))
        matches.checkpoint(1, false)
        val changes = mutableMapOf<String, String?>()
        ImportCheckpoint(0, "[]").writeTo("list", 2) { key, value -> changes[key] = value }
        assertEquals(mapOf("list" to "[]", playlistPartKey("list", 2) to null), changes)
        matches.add(song.copy(id = "c"))
        val resumed = checkNotNull(matches.checkpoint(0, false))
        assertEquals(1, resumed.parts)
        assertEquals(3, JSONArray(resumed.json).length())
    }

    @Test fun manualEditsWinBeforeFirstSaveBetweenBatchesAndBeforeCompletion() {
        val matches = ImportMatches("old")
        matches.add(song)
        val manual = song.copy(id = "manual")
        assertEquals(true, matches.reconcile("edit", 0) { listOf(manual) })
        val first = checkNotNull(matches.checkpoint(0, false))
        assertEquals(true, matches.reconcile(first.json, 1) { error("Unchanged data should not be parsed") })
        matches.add(song.copy(id = "b"))
        val another = song.copy(id = "first")
        assertEquals(true, matches.reconcile("second edit", 0) { listOf(another, manual, song) })
        matches.checkpoint(0, false)
        val revised = song.copy(title = "Edited title")
        assertEquals(true, matches.reconcile("last edit", 0) { listOf(revised, another, manual) })
        val rows = JSONArray(checkNotNull(matches.checkpoint(0, true)).json)
        assertEquals(listOf("a", "first", "manual", "b"), (0 until rows.length()).map { rows.getJSONObject(it).getString("id") })
        assertEquals("Edited title", rows.getJSONObject(0).getString("title"))
        assertEquals(false, matches.reconcile("unreadable", 0) { null })
    }

    @Test fun restartedImportReplacesOldPartsBeforeAppendingAgain() {
        val matches = ImportMatches("head")
        val preview = listOf(song, song)
        assertEquals(preview, matches.previewSongs(preview))
        assertEquals(true, matches.reconcile("head", 3) { listOf(song, song.copy(id = "b")) })
        matches.add(song.copy(id = "c"))
        val pending = song.copy(id = "${IMPORT_PENDING_PREFIX}1")
        val live = matches.previewSongs(listOf(song.copy(id = "c"), pending))
        assertEquals(listOf("a", "b", "c"), songsForPlaylistSave(live, true).map { it.id })
        assertEquals(pending, live.last())
        val first = checkNotNull(matches.checkpoint(3, false))
        assertEquals(1, first.parts)
        assertEquals(3, JSONArray(first.json).length())
        val changes = mutableMapOf<String, String?>()
        first.writeTo("list", 3) { key, value -> changes[key] = value }
        assertEquals(mapOf("list" to first.json, playlistPartKey("list", 2) to null, playlistPartKey("list", 3) to null), changes)
        assertEquals(true, matches.reconcile(first.json, 1) { error("Already reconciled") })
        matches.add(song.copy(id = "d"))
        val next = checkNotNull(matches.checkpoint(1, false))
        assertEquals(2, next.parts)
        assertEquals("d", JSONArray(next.json).getJSONObject(0).getString("id"))
    }

    @Test fun restartedImportChecksAllBatchesAndRetainsPreviousMatches() {
        val previous = song.copy(id = "saved")
        val head = "[${encodeLibrarySong(previous)}]"
        val matches = ImportMatches(head)
        assertEquals(false, matches.reconcile(head, 3) { null })
        assertEquals(true, matches.reconcile(head, 3) { listOf(previous, song) })
        val added = song.copy(id = "added")
        val pending = song.copy(id = "${IMPORT_PENDING_PREFIX}2")
        matches.add(added)
        matches.add(song)
        val checkpoint = checkNotNull(matches.checkpoint(3, true))
        val array = JSONArray(checkpoint.json)
        assertEquals(listOf("saved", "a", "added"), (0 until array.length()).map { array.getJSONObject(it).getString("id") })
        assertEquals(listOf(previous, song, added, pending), matches.previewSongs(listOf(added, song, pending)))
    }

    @Test(expected = IllegalStateException::class)
    fun missingMiddleBatchDoesNotReturnATruncatedPlaylist() {
        readPlaylistParts("[{}]", 3) { if (it == 3) "[{}]" else null }
    }

    @Test fun onlyMatchedImportsDeduplicateAndPendingSongsNeverPersist() {
        val pending = song.copy(id = "${IMPORT_PENDING_PREFIX}0")
        val duplicate = song.copy(title = "Different")
        val tracks = listOf(pending, song, duplicate)
        assertEquals(listOf(song), songsForPlaylistSave(tracks, true))
        assertEquals(listOf(song, duplicate), songsForPlaylistSave(tracks, false))
        assertEquals(emptyList<OnlineSong>(), songsForPlaylistSave(listOf(pending), true))
    }

    @Test fun publishedImportSnapshotsDoNotChangeWithLaterMatches() {
        val working = ImportList("Test", listOf(ImportTrack("One", "Artist")), 0, false).pendingSongs("Test", "cover")
        val old = working.toList()
        working[0] = song
        assertEquals(true, isImportPendingSong(old.single()))
        assertEquals(listOf(song), working.toList())
    }
}
