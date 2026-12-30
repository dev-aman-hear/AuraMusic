package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import com.aman.auramusic.download.DownloadStatus
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class SmartPlaylistTest {
    private val a = OnlineSong("a", "Zebra", "The Trio", "Live", durationSeconds = 180, source = AudioSource.YOUTUBE)
    private val b = a.copy(id = "b", title = "Alpha", artist = "Solo", durationSeconds = 240)
    private val c = a.copy(id = "c", title = "Delta", durationSeconds = 0)
    private val file = a.copy(source = AudioSource.LOCAL, streamUrl = "content://test/a")
    private val rule = SmartPlaylist("Road trip")
    private fun library(local: Boolean = false, favorites: List<OnlineSong> = listOf(a, b)) =
        SmartLibrary(listOf(file), listOf(a, b, c), favorites, listOf(c, a), mapOf("a" to 3, "b" to 7), local)

    @Test fun allSelectedRulesMustMatch() {
        val filter = rule.copy(artist = "TRi", album = "liv", likedOnly = true, historyOnly = true,
            minSeconds = 180, maxSeconds = 180, minPlays = 3)
        assertEquals(listOf(file), library().matches(filter))
        assertTrue(library().matches(filter.copy(minPlays = 4)).isEmpty())
        assertTrue(library(favorites = emptyList()).matches(filter).isEmpty())
    }

    @Test fun genreMatchesPartialTagsWithoutIncludingUntaggedTracks() {
        val tagged = file.copy(genre = "Jazz Fusion")
        val index = SmartLibrary(listOf(tagged), listOf(a, b), listOf(a), emptyList(), emptyMap<String, Int>(), false)
        val filter = rule.copy(genre = "FuS")
        assertEquals(listOf(tagged), index.matches(filter))
        assertTrue(index.matches(filter.copy(artist = "Solo")).isEmpty())
        assertEquals(listOf(b, tagged), index.matches(rule))
        assertTrue(filter.describe().contains("Genre: FuS"))
    }

    @Test fun legacyRulesWithoutGenreKeepAllMatches() {
        val raw = """[{"name":"Road trip","artist":"","album":"","min":0,"max":0,"plays":0,
            "liked":false,"history":false,"offline":false,"sort":"TITLE"}]"""
        assertEquals(listOf(rule), decodeSmartPlaylists(raw))
    }

    @Test fun offlineFilesWinAndLocalOnlyNeverIncludesNetworkTracks() {
        assertEquals(listOf(b, c, file), library().matches(rule))
        assertEquals(listOf(file), library().matches(rule.copy(offlineOnly = true)))
        assertEquals(listOf(file), library(local = true).matches(rule))
    }

    @Test fun indexedDownloadsKeepOnlineLikesHistoryAndPlayCountsWithoutDuplicates() {
        val device = Song(42, a.title, a.artist, a.album, 180000L, uri = file.streamUrl, filePath = "/music/song", artworkUri = null, mimeType = "audio/mpeg")
        val scanned = file.copy(id = "local_42")
        val download = DownloadEntity(a.id, a.title, a.artist, a.album, "", "YOUTUBE", DownloadStatus.COMPLETED.name,
            localPathOrUri = device.filePath)
        val ids = indexedDownloadIds(listOf(device), listOf(download))
        assertEquals(mapOf(a.id to scanned.id), ids)
        assertEquals(ids, indexedDownloadIds(listOf(device), listOf(download.copy(localPathOrUri = device.uri))))
        assertTrue(indexedDownloadIds(emptyList(), listOf(download)).isEmpty())
        assertTrue(indexedDownloadIds(listOf(device), listOf(download.copy(status = DownloadStatus.NONE.name))).isEmpty())
        for (local in listOf(false, true)) {
            val index = SmartLibrary(listOf(scanned), listOf(a), listOf(a), listOf(a, scanned),
                mapOf(a.id to 2, scanned.id to 1), local, ids)
            assertEquals(listOf(scanned), index.matches(rule))
            assertEquals(listOf(scanned), index.matches(rule.copy(offlineOnly = true, likedOnly = true, historyOnly = true, minPlays = 3)))
        }
    }

    @Test fun maximumDurationExcludesUnknownLengthsAndIncludesBoundary() {
        assertEquals(listOf(b, file), library().matches(rule.copy(maxSeconds = 240)))
        assertEquals(listOf(file), library().matches(rule.copy(maxSeconds = 239)))
    }

    @Test fun orderingAndHistoryFollowCurrentLibrary() {
        assertEquals(listOf(c, file, b), library().matches(rule.copy(sort = SmartSort.RECENT)))
        assertEquals(listOf(b, file, c), library().matches(rule.copy(sort = SmartSort.PLAYS)))
        assertEquals(listOf(b, c, file), library().matches(rule.copy(sort = SmartSort.ARTIST)))
        assertEquals(listOf(c, file), library().matches(rule.copy(historyOnly = true)))
    }

    @Test fun missingDeviceTracksAndPendingRowsAreNotResurrected() {
        val pending = a.copy(id = "${IMPORT_PENDING_PREFIX}8")
        val oldDownload = b.copy(extractorTier = "Offline Download")
        val index = SmartLibrary(emptyList(), listOf(file, pending), listOf(oldDownload), listOf(c), emptyMap<String, Int>(), false)
        assertEquals(listOf(c), index.matches(rule))
    }

    @Test fun savesOnlyRulesAndSupportsRenames() {
        val edited = rule.copy(name = "Chill \"&\" more", artist = "One", album = "Two", genre = "R&B", minSeconds = 1,
            maxSeconds = 360, minPlays = 2, likedOnly = true, offlineOnly = true, historyOnly = true, sort = SmartSort.PLAYS)
        assertNull(edited.problem(listOf(rule), rule))
        val raw = encodeSmartPlaylists(listOf(edited, rule))
        assertEquals(listOf(edited, rule), decodeSmartPlaylists(raw))
        assertFalse(raw.contains("streamUrl"))
        assertTrue(decodeSmartPlaylists("[]").isEmpty())
    }

    @Test fun invalidRulesAndDuplicateNamesAreRejected() {
        assertNotNull(rule.copy(name = "  ").problem(emptyList(), null))
        assertNotNull(rule.copy(genre = "x".repeat(101)).problem(emptyList(), null))
        assertNotNull(rule.copy(minSeconds = 12, maxSeconds = 11).problem(emptyList(), null))
        assertNotNull(rule.copy(name = " ROAD TRIP ").problem(listOf(rule), null))
        assertNull(rule.problem(listOf(rule), rule))
        assertThrows(IllegalArgumentException::class.java) { encodeSmartPlaylists(listOf(rule, rule)) }
        assertThrows(IllegalArgumentException::class.java) { encodeSmartPlaylists(List(SMART_LIMIT + 1) { rule.copy(name = "$it") }) }
        assertThrows(Exception::class.java) { decodeSmartPlaylists("[{}]") }
    }
}
