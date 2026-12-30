package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import com.aman.auramusic.online.model.AudioSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DeviceLibraryTest {
    private fun song(id: Long, folder: String) = Song(id, "Track $id", "A & B", "Album", 123000,
        uri = "content://media/external/audio/media/$id", filePath = "/$folder/$id.flac", artworkUri = null, mimeType = "audio/flac")

    @Test fun hiddenTracksStayIndexedButAreNeverShown() = runBlocking {
        val hidden = song(2, "private")
        val first = song(1, "visible")
        val result = projectDeviceLibrary(listOf(first, hidden), setOf("/private"))
        assertEquals(listOf(first), result.visible)
        assertEquals(listOf("/private", "/visible"), result.folders.keys.toList())
        assertTrue(hidden.uri in result.locations && hidden.filePath in result.locations)
        assertEquals(mapOf("local_1" to "/visible"), result.byTrack)
        assertEquals("FLAC", result.tracks.single().format)
        assertEquals(first.uri, result.tracks.single().streamUrl)
    }

    @Test fun restoredQueueKeepsProviderIdentityAndDropsMissingFiles() = runBlocking {
        val track = projectDeviceLibrary(listOf(song(1, "music")), emptySet()).tracks.single()
        val remote = track.copy(source = AudioSource.YOUTUBE)
        val saved = listOf(remote, track.copy(id = "missing"), track.copy(streamUrl = "/old"))
        assertEquals(listOf(remote, track), restoreVisibleQueue(saved, listOf(track)))
        assertEquals(listOf(remote), restoreVisibleQueue(saved, emptyList()))
    }

    @Test fun repeatedArtistsKeepSavedLabelsAndOrder() = runBlocking {
        val tracks = projectDeviceLibrary(List(2000) { song(it.toLong(), "music") }, emptySet()).tracks
        assertEquals(2000, tracks.size)
        assertEquals(listOf("b" to "Saved", "A" to "Library Artist"), libraryArtistRows(listOf("b" to "Saved"), tracks, tracks))
    }
}
