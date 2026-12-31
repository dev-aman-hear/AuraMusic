package com.aman.auramusic.ui.themes.applemusic

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.assertEquals
import org.junit.Test

class AppleFeedPlanHomeAlbumFilterTest {

    private fun album(
        id: String,
        title: String,
        subtitle: String = "Album • Artist",
        songCount: Int = 0,
        songs: List<OnlineSong> = emptyList()
    ) = OnlinePlaylist(
        id = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = "",
        songCount = songCount,
        source = AudioSource.YOUTUBE,
        songs = songs
    )

    private fun song(id: String) = OnlineSong(
        id = id,
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        durationSeconds = 180L,
        artworkUrl = "",
        streamUrl = "",
        source = AudioSource.YOUTUBE
    )

    @Test
    fun filterHomeAlbums_hidesSinglesAndOneOrTwoTrackAlbums() {
        val candidates = listOf(
            album("single_tag", "Single Track", subtitle = "Single • Artist"),
            album("single_year", "Year Single", subtitle = "2026 • Single • Artist"),
            album("count_1", "One Song", songCount = 1),
            album("count_2", "Two Songs", songCount = 2),
            album("songs_2", "Two Loaded", songs = listOf(song("1"), song("2"))),
            album("verified_1", "Verified One", subtitle = "EP • Artist"),
            album("verified_2", "Verified Two", subtitle = "Album • Artist"),
            album("verified_3", "Verified Three", subtitle = "EP • Artist"),
            album("unknown_album", "Full Album", subtitle = "Album • Artist"),
            album("count_10", "Ten Songs", songCount = 10)
        )

        val result = filterHomeAlbums(
            albums = candidates,
            trackCounts = mapOf(
                "verified_1" to 1,
                "verified_2" to 2,
                "verified_3" to 3
            )
        )

        assertEquals(
            listOf("verified_3", "unknown_album", "count_10"),
            result.map { it.id }
        )
    }
}
