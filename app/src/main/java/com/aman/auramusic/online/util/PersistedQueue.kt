package com.aman.auramusic.online.util

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong

internal object PersistedQueue {
    private const val LIMIT = 100

    fun needsLibrary(queue: List<OnlineSong>): Boolean = queue.any { it.source == AudioSource.LOCAL }

    fun window(queue: List<OnlineSong>, current: OnlineSong): List<OnlineSong> {
        val index = queue.indexOfFirst { it.id == current.id && it.source == current.source }
        if (index < 0) return listOf(current)
        val start = (index - LIMIT / 2).coerceIn(0, (queue.size - LIMIT).coerceAtLeast(0))
        return queue.subList(start, minOf(queue.size, start + LIMIT))
    }

    fun validated(song: OnlineSong?): OnlineSong? {
        if (song == null || song.id.isNullOrBlank()) return null
        val source: AudioSource? = song.source
        return song.copy(
            source = source ?: return null,
            title = song.title.orEmpty(), artist = song.artist.orEmpty(), album = song.album.orEmpty(),
            artworkUrl = song.artworkUrl.orEmpty(), streamUrl = song.streamUrl.orEmpty(),
            encryptedMediaUrl = song.encryptedMediaUrl.orEmpty(), mediaPreviewUrl = song.mediaPreviewUrl.orEmpty(),
            bitrate = song.bitrate.orEmpty(), format = song.format.orEmpty(), extractorTier = song.extractorTier.orEmpty(),
            audioCodec = song.audioCodec.orEmpty(), year = song.year.orEmpty(), lyrics = null, syncedLyrics = null
        )
    }

    fun restore(queue: List<OnlineSong?>, localOnly: Boolean): List<OnlineSong> = queue.asSequence()
        .mapNotNull(::validated)
        .filter { !localOnly || it.source == AudioSource.LOCAL || (it.extractorTier == "Offline Download" && it.streamUrl.isNotBlank()) }
        .distinctBy { it.source to it.id }
        .take(LIMIT)
        .toList()
}
