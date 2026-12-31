package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.download.formatDownloadBytes

internal data class StorageBreakdown(
    val downloadsBytes: Long = 0L,
    val downloadsCount: Int = 0,
    val audioCacheBytes: Long = 0L,
    val audioCacheCount: Int = 0,
    val audioCacheLimitBytes: Long = 0L,
    val artworkBytes: Long = 0L,
    val partialBytes: Long = 0L,
    val partialCount: Int = 0,
    val lyricsBytes: Long = 0L,
    val lyricsCount: Int = 0,
    val customLyricsBytes: Long = 0L,
    val customLyricsCount: Int = 0,
    val tagArtworkBytes: Long = 0L,
    val tagArtworkCount: Int = 0
) {
    val totalManagedBytes: Long
        get() = (downloadsBytes.coerceAtLeast(0L) +
            audioCacheBytes.coerceAtLeast(0L) +
            artworkBytes.coerceAtLeast(0L) +
            partialBytes.coerceAtLeast(0L) +
            lyricsBytes.coerceAtLeast(0L) +
            customLyricsBytes.coerceAtLeast(0L) +
            tagArtworkBytes.coerceAtLeast(0L))

    fun fractionOf(partBytes: Long): Float {
        val total = totalManagedBytes
        if (total <= 0L || partBytes <= 0L) return 0f
        return (partBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun summaryLine(): String = "${formatDownloadBytes(totalManagedBytes)} managed by Aura"
}
