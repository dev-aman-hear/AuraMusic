package com.aman.auramusic.ui.applemusic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.network.piped.PipedService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Composable
internal fun rememberLibraryRecommendations(enabled: Boolean, service: () -> PipedService): List<OnlinePlaylist> {
    val saved = remember { mutableStateOf<List<OnlinePlaylist>?>(null) }
    if (!enabled) return emptyList()
    val context = LocalContext.current
    val recommendations = saved.value ?: remember {
        listOf(
            OnlinePlaylist(
                id = "RDCLAK5uy_kmPRjHDECIcuVwnKsx2Ng7fyNgFKWNJFs",
                title = "Today's Biggest Hits",
                subtitle = "YouTube Music",
                source = AudioSource.YOUTUBE
            ),
            OnlinePlaylist(
                id = "RDCLAK5uy_n9Fbdw7e6ap-98_A-8JYBmPv64v-Uaq1g",
                title = "Bollywood Hitlist",
                subtitle = "YouTube Music",
                source = AudioSource.YOUTUBE
            ),
            OnlinePlaylist(
                id = "RDCLAK5uy_kset8DisdE7LSD4TNjUqsK7_8X3X5-1Q4",
                title = "Chill Vibes",
                subtitle = "YouTube Music",
                source = AudioSource.YOUTUBE
            )
        )
    }
    LaunchedEffect(Unit) {
        if (recommendations.all { it.artworkUrl.isNotBlank() }) return@LaunchedEffect
        val updatedRecs = withContext(Dispatchers.IO) {
            val recs = recommendations.map { rec ->
                ensureActive()
                val cached = ArtworkSmartCache.get("playlist:${rec.title}")
                if (!cached.isNullOrBlank()) {
                    rec.copy(artworkUrl = cached)
                } else {
                    val (pl, tracks) = runCatching { service().fetchPlaylistDetails(rec.id, null) }
                        .getOrDefault(rec to emptyList())
                    ensureActive()
                    val art = pl.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl.orEmpty() }
                    if (art.isNotBlank()) ArtworkSmartCache.put("playlist:${rec.title}", art)
                    rec.copy(artworkUrl = art)
                }
            }
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
            recs
        }
        saved.value = updatedRecs
    }
    return recommendations
}
