package com.aman.auramusic.online.network.repository

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.assertEquals
import org.junit.Test

class CrossProviderMetadataFallbackTest {

    @Test
    fun enrichCrossProviderMetadata_backfillsWeakArtworkAndMissingFieldsWithoutChangingSource() {
        val yt = OnlineSong(
            id = "yt_1",
            title = "Kesariya (Official Video)",
            artist = "Arijit Singh, Pritam",
            album = "",
            artworkUrl = "https://i.ytimg.com/vi/abc/hqdefault.jpg",
            durationSeconds = 0L,
            source = AudioSource.YOUTUBE,
            streamUrl = "https://yt.example/stream",
            year = ""
        )
        val saavn = OnlineSong(
            id = "saavn_1",
            title = "Kesariya",
            artist = "Arijit Singh",
            album = "Brahmastra",
            artworkUrl = "https://c.saavncdn.com/123/art-500x500.jpg",
            durationSeconds = 268L,
            source = AudioSource.JIOSAAVN,
            streamUrl = "https://saavn.example/stream",
            year = "2022"
        )

        val enriched = enrichCrossProviderMetadata(listOf(yt), listOf(saavn)).single()

        assertEquals("yt_1", enriched.id)
        assertEquals(AudioSource.YOUTUBE, enriched.source)
        assertEquals("https://yt.example/stream", enriched.streamUrl)
        assertEquals("https://c.saavncdn.com/123/art-500x500.jpg", enriched.artworkUrl)
        assertEquals("Brahmastra", enriched.album)
        assertEquals("2022", enriched.year)
        assertEquals(268L, enriched.durationSeconds)
    }
}
