package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class ForgottenFavoritesTest {
    private val day = 86_400_000L
    private val now = day * 20000
    private val a = OnlineSong("a", "Alpha", "Artist")
    private val b = a.copy(id = "b", title = "Beta")
    private val c = a.copy(id = "c", title = "Gamma")
    private val device = a.copy(id = "local_42", source = AudioSource.LOCAL)
    private fun library(liked: List<OnlineSong>, recent: List<OnlineSong> = emptyList(), local: Boolean = false) =
        SmartLibrary(listOf(device), listOf(b), liked, recent, emptyMap<String, Int>(), local, mapOf(a.id to device.id))

    @Test fun cutoffIsInclusiveAndOldestRecordedPlaysComeFirst() {
        val index = library(listOf(a, b, c))
        val dates = mapOf(a.id to now - 30 * day, c.id to now - 65 * day, b.id to now - 30 * day + 1)
        assertEquals(listOf(c, device), index.forgotten(dates, 30, now).songs)
        assertEquals(listOf(c, device, b), index.forgotten(dates, 7, now).songs)
        assertTrue(index.forgotten(dates, 90, now).songs.isEmpty())
    }

    @Test fun sameHistoryBecomesEligibleAsTimeAdvances() {
        val index = library(listOf(b), listOf(b))
        val dates = mapOf(b.id to now)
        for (days in listOf(7, 30, 90)) {
            val boundary = now + days * day
            assertTrue(index.forgotten(dates, days, boundary - 1).songs.isEmpty())
            assertEquals(listOf(b), index.forgotten(dates, days, boundary).songs)
        }
    }

    @Test fun noHistoryIsDistinctFromKnownOldAndUndatedRecent() {
        val result = library(listOf(a, b, c), listOf(b)).forgotten(mapOf(c.id to now - 40 * day), 30, now)
        assertEquals(listOf(c, device), result.songs)
        assertNull(result.lastPlayed[device.id])
        assertEquals(now - 40 * day, result.lastPlayed[c.id])
    }

    @Test fun newestDownloadAliasWinsInBothModes() {
        for (local in listOf(false, true)) {
            val index = library(listOf(a, device), local = local)
            assertEquals(listOf(device), index.forgotten(emptyMap(), 30, now).songs)
            val old = now - 100 * day
            assertTrue(index.forgotten(mapOf(a.id to old, device.id to now), 30, now).songs.isEmpty())
            assertTrue(index.forgotten(mapOf(device.id to old, a.id to now), 30, now).songs.isEmpty())
        }
    }

    @Test fun onlyPlayableLikesAreIncludedAndClockSkewDoesNotResurfaceSongs() {
        val pending = a.copy(id = "${IMPORT_PENDING_PREFIX}1")
        val missing = device.copy(id = "local_missing")
        assertTrue(library(listOf(pending, missing, c)).forgotten(mapOf(c.id to now + day), 7, now).songs.isEmpty())
        assertEquals(listOf(device), library(listOf(a, b), local = true).forgotten(emptyMap(), 7, now).songs)
        assertTrue(library(emptyList()).forgotten(emptyMap(), 7, now).songs.isEmpty())
    }
}
