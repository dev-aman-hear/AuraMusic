package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class OfflineLibraryIndexTest {
    private val a = OnlineSong("a", "Moon", "Nora & Kai", album = "First", streamUrl = "file:a", durationSeconds = 270, format = "FLAC")
    private val b = OnlineSong("b", "Two", "nora", album = "Second", streamUrl = "file:b", durationSeconds = 215)
    private val tracks = listOf(b, a)
    private val index = OfflineLibraryIndex(tracks, mapOf("b" to "Music/Workout"))

    @Test fun changingHistoryReusesGroupsAndRefreshesMixes() {
        val initial = index.project(emptyList(), emptyList()) { 0 }
        assertEquals(listOf(a, b), initial.heavyRotation)
        val reads = mutableListOf<String>()
        val next = index.project(listOf(b), listOf(a)) { reads.add(it); 3 }
        assertSame(initial.albums, next.albums)
        assertSame(initial.artists, next.artists)
        assertSame(initial.folders, next.folders)
        assertEquals(listOf("b", "a"), reads)
        assertEquals(tracks, next.heavyRotation)
        assertEquals(listOf(a), next.recentlyPlayed)
        assertEquals(listOf(b), next.liked)
        assertEquals(listOf("favorites", "repeat", "lossless", "chill", "energy", "long", "quick"), next.moodMixes.map { it.id })
        assertSame(initial.moodMixes.first(), next.moodMixes[2])
        assertEquals(listOf(b), next.moodMixes.single { it.id == "energy" }.songs)
        assertEquals("nora", next.artists.first().name)
        assertEquals(2, next.artists.first().albumCount)
        assertEquals(tracks, next.artists.first().songs)
    }

    @Test fun lookupUsesIdThenStreamThenMetadataAndDropsDuplicates() {
        val byId = b.copy(id = "a")
        val byStream = a.copy(id = "x", streamUrl = b.streamUrl)
        val metadata = a.copy(id = "y", title = " MOON ", artist = "nora & kai", streamUrl = "")
        val unknown = b.copy(id = "z", title = "Absent", streamUrl = "")
        val result = index.project(listOf(byId, byStream, a), listOf(metadata, unknown)) { 0 }
        assertEquals(listOf(a, b), result.liked)
        assertEquals(listOf(a), result.recentlyPlayed)
    }

    @Test fun queueComparisonPreservesOrderAndRepeatedIdsButIgnoresMetadata() {
        assertTrue(sameQueueOrder(listOf(a, a, b), listOf(a, a.copy(title = "Other"), b)))
        assertFalse(sameQueueOrder(listOf(a, a, b), listOf(a, b, a)))
        assertFalse(sameQueueOrder(tracks, tracks + a))
        assertTrue(sameQueueOrder(emptyList(), emptyList()))
    }

    @Test fun largeLibraryKeepsArtistsAndBoundsFallbackRotation() {
        val songs = List(5000) { a.copy(id = "$it", artist = "Band $it", title = "Track $it") }
        val data = OfflineLibraryIndex(songs, emptyMap()).project(emptyList(), emptyList()) { 0 }
        assertEquals(5000, data.artists.size)
        assertEquals(songs.sortedBy { it.title.lowercase() }.take(18), data.heavyRotation)
        assertEquals(songs, data.albums.single().songs)
    }
}
