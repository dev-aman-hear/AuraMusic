package com.aman.auramusic.online.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraSeedCatalogTest {

    @Test
    fun homeFeedFallbackPopulatesWhenEmpty() {
        val seeded = AuraSeedCatalog.homeFeedFallback(AuraHomeFeed())
        assertTrue(seeded.topSongsOfYear.isNotEmpty())
        assertTrue(seeded.bestNewSongs.isNotEmpty())
        assertTrue(seeded.updatedPlaylists.isNotEmpty())
        assertTrue(seeded.trendingSongs.isNotEmpty())
    }

    @Test
    fun homeFeedFallbackPreservesLiveFeed() {
        val live = AuraHomeFeed(
            trendingSongs = listOf(OnlineSong(id = "live_1", title = "Live Track", artist = "Live Artist"))
        )
        val result = AuraSeedCatalog.homeFeedFallback(live)
        assertEquals(live, result)
    }

    @Test
    fun exploreFeedFallbackPopulatesWhenEmpty() {
        val seeded = AuraSeedCatalog.exploreFeedFallback(AuraExploreFeed())
        assertTrue(seeded.newReleases.isNotEmpty())
        assertTrue(seeded.freshCurrents.isNotEmpty())
    }
}
