package com.aman.auramusic.online.network.repository

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.extractor.DualTierStreamExtractor
import com.aman.auramusic.online.network.piped.PipedService
import com.aman.auramusic.online.network.saavn.JioSaavnService
import com.aman.auramusic.online.filter.TrendingFilterConfig
import com.aman.auramusic.online.filter.TrendingSongFilter
import android.util.LruCache
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Unified repository orchestrating online music search and dual-tier stream resolution.
 * - Primary Indian/Global catalog: JioSaavn 320kbps Direct CDN (DES decrypted)
 * - YouTube Music catalog: DualTierStreamExtractor (Tier 1: InnerTube Multi-Client Rotation, Tier 2: Piped Failover)
 * - Smart multi-level caching for search queries, playlists, song feeds, and stream URLs.
 */
class OnlineMusicRepository(
    private val sharedClient: OkHttpClient = defaultHttpClient,
    private val jioSaavnService: JioSaavnService = JioSaavnService(sharedClient),
    internal val pipedService: PipedService = PipedService(sharedClient),
    private val dualTierExtractor: DualTierStreamExtractor = DualTierStreamExtractor(
        client = sharedClient,
        pipedFallback = pipedService
    ),
    val trendingFilter: TrendingSongFilter = TrendingSongFilter()
) {
    val httpClient: OkHttpClient
        get() = sharedClient

    private data class ExpiringEntry<T>(
        val value: T,
        val expiresAtMs: Long
    ) {
        fun isValid(nowMs: Long): Boolean = nowMs < expiresAtMs
    }

    companion object {
        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        }
        private val searchCache = LruCache<String, ExpiringEntry<List<OnlineSong>>>(100)
        private val playlistSongsCache = LruCache<String, ExpiringEntry<List<OnlineSong>>>(50)
        private val streamCache = LruCache<String, ExpiringEntry<OnlineSong>>(100)
        private val playlistsCache = java.util.concurrent.ConcurrentHashMap<AudioSource, Pair<Long, List<com.aman.auramusic.online.model.OnlinePlaylist>>>()
        @Volatile
        private var songFeedCache: Pair<Long, List<OnlineSong>>? = null
        private const val CACHE_TTL_MS = 15 * 60 * 1000L // 15 minutes
        private const val STREAM_CACHE_DEFAULT_TTL_MS = 4 * 60 * 60 * 1000L // 4 hours
        private const val STREAM_EXPIRY_MARGIN_MS = 5 * 60 * 1000L // 5 minutes safety margin

        private fun currentYear(): Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

        private val EXPIRE_PARAM_REGEX = Regex("[?&]expire=(\\d+)")

        internal fun computeStreamExpiryMs(url: String, nowMs: Long): Long {
            val expireSec = EXPIRE_PARAM_REGEX.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (expireSec != null && expireSec > 0L) {
                val safeMs = expireSec * 1000L - STREAM_EXPIRY_MARGIN_MS
                if (safeMs > nowMs) return safeMs
            }
            return nowMs + STREAM_CACHE_DEFAULT_TTL_MS
        }
    }
    suspend fun searchImportCandidates(query: String) = pipedService.searchImportCandidates(query)

    suspend fun search(query: String, source: AudioSource): List<OnlineSong> = coroutineScope {
        val now = System.currentTimeMillis()
        val cacheKey = "${source.name}_${query.trim().lowercase()}"
        searchCache.get(cacheKey)?.takeIf { it.isValid(now) }?.let { return@coroutineScope it.value }

        val results = when (source) {
            AudioSource.JIOSAAVN -> {
                jioSaavnService.searchSongs(query)
            }
            AudioSource.YOUTUBE -> {
                pipedService.searchSongs(query)
            }
            AudioSource.SPOTIFY -> {
                jioSaavnService.searchSongs(query)
            }
            AudioSource.LOCAL -> emptyList()
            AudioSource.ALL -> {
                val jioDeferred = async { jioSaavnService.searchSongs(query) }
                val ytDeferred = async { pipedService.searchSongs(query) }

                val jioResults = jioDeferred.await()
                val ytResults = ytDeferred.await()

                val enrichedJio = enrichCrossProviderMetadata(jioResults, ytResults)
                val enrichedYt = enrichCrossProviderMetadata(ytResults, jioResults)

                // Interleave results so the user gets best of both catalogs
                val combined = mutableListOf<OnlineSong>()
                val maxLen = maxOf(enrichedJio.size, enrichedYt.size)
                for (i in 0 until maxLen) {
                    if (i < enrichedJio.size) combined.add(enrichedJio[i])
                    if (i < enrichedYt.size) combined.add(enrichedYt[i])
                }
                // Extra metadata/artwork fallback via iTunes Search API for weak/missing covers
                if (combined.isNotEmpty() && combined.first().artworkUrl.contains("hqdefault.jpg")) {
                    val itunesMeta = fetchITunesMetadataFallback(query)
                    if (itunesMeta != null) {
                        val first = combined[0]
                        combined[0] = first.copy(
                            artworkUrl = itunesMeta.artworkUrl.ifBlank { first.artworkUrl },
                            album = first.album.ifBlank { itunesMeta.album },
                            year = first.year.ifBlank { itunesMeta.year }
                        )
                    }
                }
                combined
            }
        }
        if (results.isNotEmpty()) {
            searchCache.put(cacheKey, ExpiringEntry(results, now + CACHE_TTL_MS))
        }
        results
    }

    suspend fun getTrending(source: AudioSource): List<OnlineSong> {
        val now = System.currentTimeMillis()
        val cacheKey = "trending_${source.name}"
        searchCache.get(cacheKey)?.takeIf { it.isValid(now) }?.let { return it.value }

        val rawList = mutableListOf<OnlineSong>()

        val filteredResult = when (source) {
            AudioSource.YOUTUBE -> {
                val charts = pipedService.browseMusicCharts()
                if (charts.isNotEmpty()) {
                    rawList.addAll(charts)
                }
                var filtered = trendingFilter.filterSongs(rawList)

                val year = currentYear()
                if (filtered.size < trendingFilter.config.minResultsAfterFilter) {
                    val fallbacks = listOf("Top Global Hits $year", "Trending Songs $year", "Billboard Hot 100 $year")
                    for (fallback in fallbacks) {
                        val secondary = pipedService.searchSongs(fallback)
                        rawList.addAll(secondary)
                        filtered = trendingFilter.filterSongs(rawList)
                        if (filtered.size >= trendingFilter.config.minResultsAfterFilter) break
                    }
                }
                filtered
            }

            AudioSource.JIOSAAVN -> {
                val primary = jioSaavnService.getTrendingSongs()
                rawList.addAll(primary)
                var filtered = trendingFilter.filterSongs(rawList)

                if (filtered.size < trendingFilter.config.minResultsAfterFilter) {
                    val secondary = jioSaavnService.searchSongs("Latest Bollywood Hits", limit = 25)
                    rawList.addAll(secondary)
                    filtered = trendingFilter.filterSongs(rawList)
                }
                filtered
            }

            else -> {
                val jio = getTrending(AudioSource.JIOSAAVN)
                val yt = getTrending(AudioSource.YOUTUBE)
                val combined = mutableListOf<OnlineSong>()
                val maxLen = maxOf(jio.size, yt.size)
                for (i in 0 until maxLen) {
                    if (i < jio.size) combined.add(jio[i])
                    if (i < yt.size) combined.add(yt[i])
                }
                trendingFilter.deduplicate(combined)
            }
        }

        if (filteredResult.isNotEmpty()) {
            searchCache.put(cacheKey, ExpiringEntry(filteredResult, now + CACHE_TTL_MS))
        }
        return filteredResult
    }

    suspend fun getQuickHits(source: AudioSource = AudioSource.ALL): List<OnlineSong> {
        val now = System.currentTimeMillis()
        val cacheKey = "quick_hits_${source.name}"
        searchCache.get(cacheKey)?.takeIf { it.isValid(now) }?.let { return it.value }

        val rawList = mutableListOf<OnlineSong>()

        val filteredResult = when (source) {
            AudioSource.YOUTUBE -> {
                val explore = pipedService.browseMusicExplore()
                if (explore.isNotEmpty()) {
                    rawList.addAll(explore)
                }
                var filtered = trendingFilter.filterSongs(rawList)

                val year = currentYear()
                if (filtered.size < trendingFilter.config.minResultsAfterFilter) {
                    val fallbacks = listOf("Viral Hits Radio $year", "Hot Hits Global $year", "Top Pop Hits $year")
                    for (fallback in fallbacks) {
                        val secondary = pipedService.searchSongs(fallback)
                        rawList.addAll(secondary)
                        filtered = trendingFilter.filterSongs(rawList)
                        if (filtered.size >= trendingFilter.config.minResultsAfterFilter) break
                    }
                }
                filtered
            }

            AudioSource.JIOSAAVN -> {
                val primary = jioSaavnService.searchSongs("Top New Songs ${currentYear()}", limit = 25)
                rawList.addAll(primary)
                var filtered = trendingFilter.filterSongs(rawList)
                if (filtered.size < trendingFilter.config.minResultsAfterFilter) {
                    val secondary = jioSaavnService.searchSongs("Latest Hit Songs", limit = 25)
                    rawList.addAll(secondary)
                    filtered = trendingFilter.filterSongs(rawList)
                }
                filtered
            }

            else -> {
                val jio = getQuickHits(AudioSource.JIOSAAVN)
                val yt = getQuickHits(AudioSource.YOUTUBE)
                val combined = mutableListOf<OnlineSong>()
                val maxLen = maxOf(jio.size, yt.size)
                for (i in 0 until maxLen) {
                    if (i < jio.size) combined.add(jio[i])
                    if (i < yt.size) combined.add(yt[i])
                }
                trendingFilter.deduplicate(combined)
            }
        }

        if (filteredResult.isNotEmpty()) {
            searchCache.put(cacheKey, ExpiringEntry(filteredResult, now + CACHE_TTL_MS))
        }
        return filteredResult
    }

    /**
     * Search real curated playlists through the existing JioSaavn playlist endpoint.
     * Used by Explore to load full soundtrack collections instead of grouping a handful
     * of unrelated song-search results by their album label.
     */
    suspend fun searchPlaylists(
        query: String,
        limit: Int = 15
    ): List<com.aman.auramusic.online.model.OnlinePlaylist> {
        return jioSaavnService.searchPlaylists(query, limit)
    }

    /** Search real YouTube Music album/playlist entities, not song results. */
    suspend fun searchYouTubeMusicCollections(
        query: String,
        limit: Int = 12
    ): List<com.aman.auramusic.online.model.OnlinePlaylist> =
        pipedService.searchMusicCollections(query, limit)

    /** Load tracks by the YouTube Music collection's browse ID. */
    suspend fun getYouTubeMusicCollectionSongs(
        collection: com.aman.auramusic.online.model.OnlinePlaylist
    ): List<OnlineSong> {
        val tracks = pipedService.getMusicCollectionSongs(collection)
        if (tracks.isNotEmpty()) return tracks
        // Return empty instead of polluting album tracklists with random song-search results
        return emptyList()
    }
    suspend fun getCuratedPlaylists(source: AudioSource = AudioSource.ALL): List<com.aman.auramusic.online.model.OnlinePlaylist> {
        val now = System.currentTimeMillis()
        playlistsCache[source]?.let { (timestamp, cached) ->
            if (now - timestamp < CACHE_TTL_MS && cached.isNotEmpty()) {
                return cached
            }
        }

        val jioPlaylists = jioSaavnService.getCuratedPlaylists()
        
        // Curated YouTube & Spotify entries
        val extraPlaylists = listOf(
            com.aman.auramusic.online.model.OnlinePlaylist(
                id = "yt_trending",
                title = "YouTube Music Top 50",
                subtitle = "YouTube Music • Global Trending",
                artworkUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=1080&q=85",
                songCount = 50,
                source = AudioSource.YOUTUBE
            ),
            com.aman.auramusic.online.model.OnlinePlaylist(
                id = "spotify_top_global",
                title = "Spotify: Today's Top Hits",
                subtitle = "Spotify • Chart Toppers",
                artworkUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=1080&q=85",
                songCount = 50,
                source = AudioSource.SPOTIFY
            )
        )

        val combined = when (source) {
            AudioSource.JIOSAAVN -> jioPlaylists
            AudioSource.YOUTUBE -> extraPlaylists.filter { it.source == AudioSource.YOUTUBE }
            AudioSource.SPOTIFY -> jioPlaylists.filter { it.source == AudioSource.SPOTIFY } + extraPlaylists.filter { it.source == AudioSource.SPOTIFY }
            AudioSource.ALL -> extraPlaylists + jioPlaylists
            AudioSource.LOCAL -> emptyList()
        }.distinctBy { it.title }

        if (combined.isNotEmpty()) {
            playlistsCache[source] = now to combined
        }
        return combined
    }

    suspend fun getPlaylistSongs(playlist: com.aman.auramusic.online.model.OnlinePlaylist): List<OnlineSong> {
        val now = System.currentTimeMillis()
        playlistSongsCache.get(playlist.id)?.takeIf { it.isValid(now) }?.let { return it.value }

        if (playlist.songs.isNotEmpty()) {
            playlistSongsCache.put(playlist.id, ExpiringEntry(playlist.songs, now + CACHE_TTL_MS))
            return playlist.songs
        }

        val isYouTube = playlist.source == AudioSource.YOUTUBE ||
            playlist.id.startsWith("ytmusic") ||
            playlist.id.startsWith("VL") ||
            playlist.id.startsWith("PL") ||
            playlist.id.startsWith("MPRE") ||
            playlist.id.startsWith("RDCLAK")

        var songs = if (isYouTube && !playlist.id.startsWith("yt_")) {
            pipedService.getMusicCollectionSongs(playlist)
        } else if (playlist.id.startsWith("yt_")) {
            pipedService.searchSongs(playlist.title)
        } else if (playlist.id.startsWith("spotify_")) {
            jioSaavnService.searchSongs(playlist.title.replace("Spotify:", "").trim(), limit = 25)
        } else {
            val list = jioSaavnService.getPlaylistDetails(playlist.id)
            if (list.isEmpty()) {
                val ytCandidate = pipedService.searchMusicCollections(playlist.title, limit = 3).firstOrNull()
                if (ytCandidate != null) {
                    pipedService.getMusicCollectionSongs(ytCandidate)
                } else {
                    emptyList()
                }
            } else list
        }

        if (songs.isNotEmpty()) {
            playlistSongsCache.put(playlist.id, ExpiringEntry(songs, now + CACHE_TTL_MS))
        }
        return songs
    }

    suspend fun getCuratedSongFeed(): List<OnlineSong> = coroutineScope {
        val now = System.currentTimeMillis()
        songFeedCache?.let { (timestamp, cached) ->
            if (now - timestamp < CACHE_TTL_MS && cached.isNotEmpty()) {
                return@coroutineScope cached
            }
        }

        val jioDeferred = async { jioSaavnService.getTrendingSongs() }
        val ytDeferred = async { pipedService.searchSongs("Billboard Hot 100 ${currentYear()}") }

        val rawJio = jioDeferred.await()
        val rawYt = ytDeferred.await()

        val jio = trendingFilter.filterSongs(rawJio)
        val yt = trendingFilter.filterSongs(rawYt)

        val list = mutableListOf<OnlineSong>()
        val maxLen = maxOf(jio.size, yt.size)
        for (i in 0 until maxLen) {
            if (i < jio.size) list.add(jio[i])
            if (i < yt.size) list.add(yt[i])
        }

        val cleanList = trendingFilter.deduplicate(list)
        if (cleanList.isNotEmpty()) {
            songFeedCache = now to cleanList
        }
        cleanList
    }

    suspend fun resolveStream(song: OnlineSong, targetBitrate: String = "320"): OnlineSong {
        val now = System.currentTimeMillis()
        val cacheKey = "${song.id}_$targetBitrate"
        streamCache.get(cacheKey)?.takeIf { it.isValid(now) }?.let { return it.value }

        val resolved = if (song.source == AudioSource.JIOSAAVN) {
            val res = jioSaavnService.resolveStream(song, targetBitrate)
            res.copy(
                extractorTier = "JioSaavn 320k Direct CDN",
                audioCodec = "AAC-LC ${targetBitrate}k"
            )
        } else {
            dualTierExtractor.resolveStream(song)
        }

        if (resolved.streamUrl.isNotBlank()) {
            val expiresAt = computeStreamExpiryMs(resolved.streamUrl, now)
            streamCache.put(cacheKey, ExpiringEntry(resolved, expiresAt))
        }
        return resolved
    }

    fun invalidateStreamCache(songId: String) {
        listOf("${songId}_320", "${songId}_160", "${songId}_96", songId).forEach { key ->
            streamCache.remove(key)
        }
    }
}

private val metadataNoiseRegex = Regex("""(?i)\s*[\[(](?:official |full )?(?:music video|video|audio|lyric video|lyrics|visualizer|hd|4k)[\])]""")
private val metadataPunctRegex = Regex("""[^\p{L}\p{N}]+""")

private fun metadataKey(title: String, artist: String): String {
    val cleanTitle = title.replace(metadataNoiseRegex, "").lowercase().replace(metadataPunctRegex, "")
    val primaryArtist = artist.substringBefore(",").substringBefore("feat.").substringBefore("ft.").lowercase().replace(metadataPunctRegex, "")
    return "$cleanTitle|$primaryArtist"
}

private fun String.isWeakArtwork(): Boolean =
    isBlank() || contains("hqdefault.jpg") || contains("mqdefault.jpg") || contains("default.jpg")

internal fun enrichCrossProviderMetadata(
    primary: List<OnlineSong>,
    fallback: List<OnlineSong>
): List<OnlineSong> {
    if (primary.isEmpty() || fallback.isEmpty()) return primary
    val index = HashMap<String, OnlineSong>(fallback.size)
    for (candidate in fallback) {
        val key = metadataKey(candidate.title, candidate.artist)
        if (key != "|") index.putIfAbsent(key, candidate)
    }
    return primary.map { song ->
        val match = index[metadataKey(song.title, song.artist)] ?: return@map song
        val betterArtwork = if (song.artworkUrl.isWeakArtwork() && !match.artworkUrl.isWeakArtwork()) {
            match.artworkUrl
        } else {
            song.artworkUrl
        }
        val betterAlbum = if (song.album.isBlank() && match.album.isNotBlank()) match.album else song.album
        val betterYear = if (song.year.isBlank() && match.year.isNotBlank()) match.year else song.year
        val betterDuration = if (song.durationSeconds <= 0L && match.durationSeconds > 0L) match.durationSeconds else song.durationSeconds
        if (betterArtwork == song.artworkUrl && betterAlbum == song.album && betterYear == song.year && betterDuration == song.durationSeconds) {
            song
        } else {
            song.copy(
                artworkUrl = betterArtwork,
                album = betterAlbum,
                year = betterYear,
                durationSeconds = betterDuration
            )
        }
    }
}

private data class ITunesMetadataFallback(
    val artworkUrl: String,
    val album: String,
    val year: String
)

private val itunesHttpClient by lazy {
    okhttp3.OkHttpClient.Builder()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

private suspend fun fetchITunesMetadataFallback(query: String): ITunesMetadataFallback? =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext null
        runCatching {
            val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
            val req = okhttp3.Request.Builder()
                .url("https://itunes.apple.com/search?term=$encoded&entity=song&limit=1")
                .header("User-Agent", "AuraMusic/1.0")
                .build()
            itunesHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val results = org.json.JSONObject(body).optJSONArray("results") ?: return@withContext null
                if (results.length() == 0) return@withContext null
                val item = results.getJSONObject(0)
                val art100 = item.optString("artworkUrl100", "")
                val art600 = if (art100.isNotBlank()) art100.replace("100x100bb", "600x600bb") else ""
                val album = item.optString("collectionName", "")
                val releaseDate = item.optString("releaseDate", "").take(4)
                if (art600.isBlank() && album.isBlank()) null
                else ITunesMetadataFallback(artworkUrl = art600, album = album, year = releaseDate)
            }
        }.getOrNull()
    }
