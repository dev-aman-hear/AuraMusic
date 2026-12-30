package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import com.aman.auramusic.online.model.AudioSource
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LibraryRecoveryTest {
    private fun file(id: Long, folder: String = "Music") = Song(
        id, "First", "Band", "Album", 123456, uri = "content://media/external/audio/media/$id",
        filePath = "/$folder/$id.flac", artworkUri = null, mimeType = "audio/flac", genre = "Folk",
        year = 2010, albumArtist = "Band", discNumber = 1, trackNumber = 2, sizeBytes = 789123
    )

    @Test fun movedTrackFollowsOriginalTagsWithoutChangingSavedEntry() = runBlocking {
        val saved = projectDeviceLibrary(listOf(file(1)), emptySet()) { songs ->
            songs.map { it.copy(title = "Custom title", artist = "", genre = "Rock") }
        }.tracks.single()
        assertEquals("Rock", saved.genre)
        assertEquals("2010", saved.year)
        val json = JSONObject(encodeLibrarySong(saved))
        assertEquals(saved.originalLocalTags, json.getString("originalLocalTags"))
        assertEquals(789123L, json.getLong("localSizeBytes"))
        assertEquals(123456L, json.getLong("localDurationMs"))
        val library = projectDeviceLibrary(listOf(file(2)), emptySet())
        val moved = library.tracks.single()
        assertEquals(moved, library.references.resolve(saved))
        assertEquals(0, library.references.indexOf(listOf(saved), moved))
        assertEquals("local_1", saved.id)
        assertNull(library.references.resolve(saved.copy(localSizeBytes = 0)))
        assertNull(library.references.resolve(saved.copy(localDurationMs = 123457)))
        val online = saved.copy(source = AudioSource.YOUTUBE)
        assertSame(online, library.references.resolve(online))
    }

    @Test fun hiddenAndAmbiguousFilesAreNotSubstituted() = runBlocking {
        val saved = projectDeviceLibrary(listOf(file(1)), emptySet()).tracks.single()
        for (files in listOf(listOf(file(2), file(3)), listOf(file(2), file(1, "Hidden")),
            listOf(file(2), file(3, "Hidden")), listOf(file(1).copy(sizeBytes = 33)),
            listOf(file(2).copy(artist = "Another band")))) {
            val library = projectDeviceLibrary(files, setOf("/Hidden"))
            assertTrue(library.references.display(listOf(saved)).isEmpty())
        }
    }

    @Test fun editedUnknownOriginalNeverBecomesAnAutomaticMatch() = runBlocking {
        val unknown = file(1).copy(artist = "Unknown Artist")
        val saved = projectDeviceLibrary(listOf(unknown), emptySet()) { rows -> rows.map { it.copy(artist = "Band") } }.tracks.single()
        val moved = projectDeviceLibrary(listOf(unknown.copy(id = 2)), emptySet())
        assertNull(moved.references.resolve(saved))
    }

    @Test fun sameNameReleasesKeepTheirOwnDiscOrder() = runBlocking {
        val songs = listOf(file(1).copy(discNumber = 2, trackNumber = 1), file(2),
            file(3).copy(trackNumber = 1), file(4).copy(albumArtist = "Guest"))
        val albums = groupOfflineAlbums(projectDeviceLibrary(songs, emptySet()).tracks)
        assertEquals(2, albums.size)
        assertNotEquals(albums.first().title, albums.last().title)
        assertEquals(listOf("local_3", "local_2", "local_1"), albums.first().songs.map { it.id })
    }
}
