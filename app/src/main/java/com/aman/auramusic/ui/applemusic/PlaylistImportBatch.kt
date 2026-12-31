package com.aman.auramusic.ui.applemusic

import androidx.compose.runtime.toMutableStateList
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.repository.OnlineMusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal const val IMPORT_BATCH_SIZE = 3

internal fun songsForPlaylistSave(songs: List<OnlineSong>, liveImport: Boolean): List<OnlineSong> {
    val resolved = songs.asSequence().filterNot(::isImportPendingSong)
    return if (liveImport) resolved.distinctBy { it.id }.toList() else resolved.toList()
}

internal fun ImportList.pendingSongs(title: String, artwork: String) = tracks.mapIndexed { index, track ->
    OnlineSong(
        id = "$IMPORT_PENDING_PREFIX$index",
        title = track.title,
        artist = track.artist,
        album = title,
        artworkUrl = artwork,
        durationSeconds = track.seconds,
        source = AudioSource.YOUTUBE,
        extractorTier = "Matching…"
    )
}.toMutableStateList()

internal suspend fun ImportList.matchBatch(start: Int, repository: () -> OnlineMusicRepository) = coroutineScope {
    (start until minOf(start + IMPORT_BATCH_SIZE, tracks.size)).map { index ->
        async(Dispatchers.IO) {
            val track = tracks[index]
            val query = track.title + " " + track.artist.substringBefore(',').substringBefore(';')
            val match = try {
                val source = repository()
                SpotifyPlaylistSource.match(track, source.searchImportCandidates(query))
                    ?: SpotifyPlaylistSource.match(track, source.search(query, AudioSource.JIOSAAVN))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
            index to match
        }
    }.awaitAll()
}
