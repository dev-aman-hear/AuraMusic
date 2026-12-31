package com.aman.auramusic.online

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.network.piped.PipedService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumMatchingTest {
    private val service = PipedService()

    private fun album(id: String, title: String, subtitle: String) = OnlinePlaylist(
        id = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = "",
        songCount = 0,
        source = AudioSource.YOUTUBE
    )

    @Test
    fun matchesDeluxeAndDiacriticsAndPrefersMpre() {
        val candidates = listOf(
            album("ytmusic:OLAK5uy_abc", "After Hours", "Album · The Weeknd · 2020"),
            album("ytmusic:MPREb_xyz", "After Hours (Deluxe)", "Album · The Weeknd · 2020"),
            album("ytmusic:MPREb_other", "Starboy", "Album · The Weeknd · 2016")
        )
        val match = service.bestAlbumMatch("After Hours", "The Weeknd", candidates)
        assertEquals("ytmusic:MPREb_xyz", match?.id)
    }

    @Test
    fun matchesExactWithNormalizedArtistAndRejectsWrongArtist() {
        val wrong = listOf(
            album("ytmusic:MPREb_1", "Midnight", "Album · Someone Else · 2022")
        )
        assertNull(service.bestAlbumMatch("Midnight", "Taylor Swift", wrong))

        val multiArtist = listOf(
            album("ytmusic:MPREb_2", "Café Noir", "Album · Artist One, Artist Two · 2024")
        )
        assertEquals(
            "ytmusic:MPREb_2",
            service.bestAlbumMatch("Cafe Noir", "Artist One & Artist Two", multiArtist)?.id
        )
    }
}
