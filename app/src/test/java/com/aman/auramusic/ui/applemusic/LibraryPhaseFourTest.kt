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
