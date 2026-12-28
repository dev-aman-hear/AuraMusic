package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.download.DownloadStatus
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackAvailabilityTest {
    private val song = OnlineSong("id", "Title", "Artist")
    private val download = DownloadEntity(song.id, song.title, song.artist, "", "", song.source.name,
        status = DownloadStatus.COMPLETED.name, localPathOrUri = "/music/song.mp3")

    @Test fun requiresExactIdCompletedStatusAndReadableFile() {
        assertEquals("Downloaded", trackAvailability(song, download) { it == download.localPathOrUri })
        assertEquals("Online", trackAvailability(song, download.copy(songId = "other")) { error("wrong track") })
        assertEquals("Online", trackAvailability(song, download.copy(status = "QUEUED")) { error("unfinished") })
        assertEquals("Online", trackAvailability(song, download) { false })
    }

    @Test fun deviceFilesDoNotInheritDownloads() {
        val local = song.copy(source = AudioSource.LOCAL, streamUrl = "content://media/audio/3")
        assertEquals("On device", trackAvailability(local, download) { it == local.streamUrl })
        assertEquals("Unavailable", trackAvailability(local, download) { it == download.localPathOrUri })
    }

    @Test fun offlinePlaybackUriRequiresReadableMediaEvenInLocalOnlyMode() {
        val offline = song.copy(extractorTier = "Offline Download", streamUrl = "file:///music/song.mp3")
        val localOnly = offline.copy(source = AudioSource.LOCAL)
        assertEquals("Downloaded", trackAvailability(localOnly, null) { it == offline.streamUrl })
        assertEquals("Unavailable", trackAvailability(localOnly, null) { false })
        assertEquals("Online", trackAvailability(offline, null) { false })
    }
}
