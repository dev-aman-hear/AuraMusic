package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryExplorerIndexTest {
    private fun song(id: Long, path: String = "/Music/$id.mp3") = Song(
        id, "Golden", "Artist", "Record", 190000, uri = "content://audio/$id", filePath = path,
        artworkUri = null, mimeType = "audio/mpeg", sizeBytes = 1234567
    )

    @Test fun foldersShowOnlyImmediateChildrenAndSearchWithinPathBoundaries() = runBlocking {
        val direct = song(1)
        val nested = song(2, "/Music/Live/2022/two.mp3")
        val sibling = song(3, "/Music2/Live/three.mp3")
        val index = LibraryExplorerIndex.build(listOf(direct, nested, sibling), ExplorerCategory.Folders)
        assertEquals(listOf(2, 1), index.page("", "").groups.map { it.count })
        val music = index.page("/Music", "")
        assertEquals(listOf(direct), music.songs)
        assertEquals("Live", music.groups.single().title)
        assertEquals("/Music/Live/2022", index.page("/Music", "2022").groups.single().key)
        assertEquals(listOf(direct, nested), index.page("/Music", "goldEN").songs)
        assertEquals("/Music", parentFolder("/Music/Live"))
    }

    @Test fun compilationUsesAlbumArtistAndNumericDiscAndTrackOrder() = runBlocking {
        val tracks = listOf(
            song(1).copy(discNumber = 2, trackNumber = 1), song(2).copy(discNumber = 1, trackNumber = 10),
            song(3).copy(discNumber = 1, trackNumber = 2, artist = "Guest"), song(4).copy(discNumber = 1)
        ).map { it.copy(albumArtist = "Various") }
        val index = LibraryExplorerIndex.build(tracks + song(5), ExplorerCategory.Albums)
        val groups = index.page("", "").groups
        assertEquals(2, groups.size)
        val compilation = groups.single { it.subtitle == "Various" }
        assertEquals(listOf(3L, 2L, 4L, 1L), index.page(compilation.key, "").songs.map { it.id })
    }

    @Test fun duplicatesNeedSeparateFilesAndReliableMatchingMetadata() = runBlocking {
        val one = song(1)
        val two = song(2).copy(title = " GOLDEN ")
        val other = listOf(song(3).copy(duration = 190001), song(4).copy(sizeBytes = 0),
            song(5).copy(filePath = one.filePath), song(6).copy(uri = one.uri),
            song(7).copy(artist = "Unknown Artist"), song(8).copy(artist = "Unknown Artist"), song(9).copy(isOnline = true))
        val index = LibraryExplorerIndex.build(listOf(one, two) + other, ExplorerCategory.Duplicates)
        assertEquals(listOf(one, two).toSet(), index.page("", "").groups.single().songs.toSet())
        assertTrue(LibraryExplorerIndex.build(listOf(one) + other, ExplorerCategory.Duplicates).page("", "").groups.isEmpty())
    }

    @Test fun tagGroupsMergeCaseAndKeepMissingMetadataBrowsable() = runBlocking {
        val songs = listOf(song(1).copy(year = 2000, genre = "Rock", composer = "Joe"),
            song(2).copy(year = 2025, genre = " rock ", composer = "JOE"), song(3))
        for (category in listOf(ExplorerCategory.Genres, ExplorerCategory.Composers)) {
            val groups = LibraryExplorerIndex.build(songs, category).page("", "").groups
            assertEquals(listOf(2, 1), groups.map { it.count })
        }
        val years = LibraryExplorerIndex.build(songs, ExplorerCategory.Years).page("", "").groups
        assertEquals(listOf("2025", "2000", "Unknown year"), years.map { it.title })
    }
}
