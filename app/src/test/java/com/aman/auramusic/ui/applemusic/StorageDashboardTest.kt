package com.aman.auramusic.ui.applemusic

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageDashboardTest {
    @Test fun emptyBreakdownHandlesZeroTotalSafely() {
        val empty = StorageBreakdown()
        assertEquals(0L, empty.totalManagedBytes)
        assertEquals(0f, empty.fractionOf(100L), 0f)
        assertEquals("0 B managed by Aura", empty.summaryLine())
    }

    @Test fun totalAndFractionsSumCorrectlyAndIgnoreNegatives() {
        val breakdown = StorageBreakdown(
            downloadsBytes = 500L,
            audioCacheBytes = 250L,
            artworkBytes = 150L,
            partialBytes = 50L,
            lyricsBytes = 25L,
            customLyricsBytes = 15L,
            tagArtworkBytes = 10L
        )
        assertEquals(1000L, breakdown.totalManagedBytes)
        assertEquals(0.5f, breakdown.fractionOf(500L), 0.001f)
        assertEquals(0.25f, breakdown.fractionOf(250L), 0.001f)
        assertEquals(0f, breakdown.fractionOf(-10L), 0f)
        assertEquals(1f, breakdown.fractionOf(2000L), 0f)
    }
}
