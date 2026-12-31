package com.aman.auramusic.ui.applemusic
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class LibraryPhaseFourTest {
    val first = OnlineSong("1","Zulu","Singer",durationSeconds=220)
    val second = OnlineSong("2","alpha","Band",durationSeconds=120)
    val songs = listOf(first,second)
    @Test fun sortDoesNotChangeQueue() {
        assertEquals(second,sortLibrarySongs(songs,1,false).first())
        assertEquals(first,sortLibrarySongs(songs,2,true).first())
        assertEquals(first,sortLibrarySongs(songs,4,false).first())
        assertEquals(first,songs.first())
    }
    @Test fun textSortPreservesUnicodeKeysAndReversesTiesWithTheQueue() {
        val input = listOf("İ", "i", "É", "é", "Z", "z", "").mapIndexed { index, name ->
            first.copy(id = index.toString(), title = name, artist = name, album = name)
        }
        val expected = input.sortedBy { it.title.lowercase() }
        for (order in 1..3) {
            assertEquals(expected, sortLibrarySongs(input, order, false))
            assertEquals(expected.reversed(), sortLibrarySongs(input, order, true))
        }
    }
    @Test fun rankingsReadOncePerIdAndKeepStableTiesAndArtistFallbacks() {
        val unplayed = first.copy(id = "3", artist = "Other")
        val sameArtist = first.copy(id = "4", artist = " SINGER ")
        val input = listOf(first, second, first.copy(title = "Duplicate"), unplayed, sameArtist)
        val counts = mapOf("1" to 5, "2" to 5, "4" to 7)
        val reads = mutableListOf<String>()
        val played = rankLibraryTracks(input, false) { reads.add(it); counts[it] ?: 0 }
        assertEquals(listOf("1", "2", "3", "4"), reads)
        assertEquals(listOf(sameArtist, first, second), played)
        assertEquals(listOf(sameArtist, second, unplayed), rankLibraryTracks(input, true) { counts[it] ?: 0 })
    }
    private fun entity(song:OnlineSong, time:Long) =
        DownloadEntity(song.id,song.title,song.artist,"Collection","","LOCAL",completedAtMs=time,durationMs=song.durationSeconds*1000)
    @Test fun searchMatchesMetadataAndPreservesIds() {
        val all = listOf(entity(first,2),entity(second,5))
        assertEquals("2", sortedDownloads(all,"  bAnD ",0).single().songId)
        assertEquals(2,sortedDownloads(all,"collection",0).size)
        assertEquals("2",sortedDownloads(all,"",0).first().songId)
        assertEquals("1",sortedDownloads(all,"",4).first().songId)
        assertTrue(sortedDownloads(all,"missing",0).isEmpty())
    }
}
