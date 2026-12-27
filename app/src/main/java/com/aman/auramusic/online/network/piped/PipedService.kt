package com.aman.auramusic.online.network.piped

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.util.ArtworkQualityOptimizer
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Service interacting with public Piped instances to search and stream tracks from YouTube Music.
 * Features automated multi-instance failover as implemented in SimpMusic and RiMusic.
 */
class PipedService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    // Curated high-availability Piped instances with automatic failover
    private val instances = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.leptons.xyz",
        "https://pipedapi.adminforge.de",
        "https://piped-api.privacy.com.de",
        "https://api.piped.yt"
    )

    @Volatile
    private var activeInstanceIndex = 0
    private val quarantinedInstances = ConcurrentHashMap<String, Long>()

    private fun orderedInstances(nowMs: Long = System.currentTimeMillis()): List<String> {
        val rotated = instances.indices.map { offset ->
            instances[(activeInstanceIndex + offset) % instances.size]
        }
        val healthy = rotated.filter { nowMs >= (quarantinedInstances[it] ?: 0L) }
        return healthy.ifEmpty { rotated }
    }

    private fun markInstanceHealthy(baseUrl: String) {
        quarantinedInstances.remove(baseUrl)
        val idx = instances.indexOf(baseUrl)
        if (idx >= 0) activeInstanceIndex = idx
    }

    private fun markInstanceFailed(baseUrl: String, nowMs: Long = System.currentTimeMillis()) {
        quarantinedInstances[baseUrl] = nowMs + INSTANCE_COOLDOWN_MS
        activeInstanceIndex = (activeInstanceIndex + 1) % instances.size
    }

    // Bulk imports should not retry every Piped instance for each missing track.
    suspend fun searchImportCandidates(query: String): List<OnlineSong> = withContext(Dispatchers.IO) {
        executeInnertubeSearch(query, "EgWKAQIIAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D", 5)
    }

    suspend fun searchSongs(query: String): List<OnlineSong> = withContext(Dispatchers.IO) {
        val innertubeResults = searchInnertube(query)
        if (innertubeResults.isNotEmpty()) {
            return@withContext innertubeResults
        }

        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        for (baseUrl in orderedInstances()) {
            val url = "$baseUrl/search?q=$encoded&filter=music_songs"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: return@use
                        val parsed = parsePipedSearchResults(body)
                        if (parsed.isNotEmpty()) {
                            markInstanceHealthy(baseUrl)
                            return@withContext parsed
                        }
                    } else {
                        markInstanceFailed(baseUrl)
                    }
                }
            } catch (e: Exception) {
                markInstanceFailed(baseUrl)
            }
        }
        emptyList()
    }

    suspend fun browseMusicCharts(limit: Int = 25): List<OnlineSong> =
        browseMusicFeed(browseId = "FEmusic_charts", limit = limit)

    suspend fun browseMusicExplore(limit: Int = 25): List<OnlineSong> =
        browseMusicFeed(browseId = "FEmusic_explore", limit = limit)

    private suspend fun browseMusicFeed(browseId: String, limit: Int): List<OnlineSong> = withContext(Dispatchers.IO) {
        return@withContext try {
            val payload = """
                {
                    "context": {
                        "client": {
                            "clientName": "WEB_REMIX",
                            "clientVersion": "1.20250601.01.00",
                            "hl": "en",
                            "gl": "US"
                        }
                    },
                    "browseId": "$browseId"
                }
            """.trimIndent()
            val request = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .header("Content-Type", "application/json")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val json = resp.body?.string() ?: return@withContext emptyList()
                parseInnertubeSearch(json).distinctBy { it.id }.take(limit)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Search actual YouTube Music album/playlist cards via InnerTube.
     * Unlike song search, this preserves the provider's collection ID so we can
     * browse the collection and load its real track list.
     */
    private val moodCategoryCache = mutableListOf<MoodGenreCategory>()
    private val categoryArtCache = ConcurrentHashMap<String, String>()
    private val categoryArtMisses = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val categoryBrowseCache = ConcurrentHashMap<String, CategoryBrowsePage>()
    private val collectionTrackCountCache = ConcurrentHashMap<String, Int>()
    private val categoryArtSemaphore = Semaphore(4)
    private val albumCountSemaphore = Semaphore(4)

    fun cachedCollectionTrackCount(collectionId: String): Int? =
        collectionTrackCountCache[collectionId]

    suspend fun getCollectionTrackCount(collection: OnlinePlaylist): Int? {
        collectionTrackCountCache[collection.id]?.let { return it }
        return albumCountSemaphore.withPermit {
            collectionTrackCountCache[collection.id]?.let { return@withPermit it }
            val tracks = getMusicCollectionSongs(collection)
            if (tracks.isNotEmpty()) {
                collectionTrackCountCache[collection.id] = tracks.size
                tracks.size
            } else {
                null
            }
        }
    }

    suspend fun newReleases(): List<OnlinePlaylist> =
        collections("", 32, browseId = "FEmusic_new_releases_albums")
            .filter { it.id.startsWith("ytmusic:MPRE") || it.id.contains("OLAK") }

    suspend fun communityPlaylists(query: String): List<OnlinePlaylist> =
        collections(query, 20, params = "EgeKAQQoAEABagoQAxAEEAoQCRAF")
            .filter { it.id.startsWith("ytmusic:VLPL") || it.id.startsWith("ytmusic:PL") }

    suspend fun searchAlbums(query: String): List<OnlinePlaylist> =
        collections(query, 20, params = "EgWKAQIYAWoKEAkQChAFEAMQBA==")
            .filter { it.id.startsWith("ytmusic:MPRE") || it.id.contains("OLAK") }

    suspend fun findBestAlbum(albumTitle: String, artist: String): OnlinePlaylist? {
        val cleanTitle = albumTitle.trim()
        if (cleanTitle.isBlank()) return null
        val primaryArtist = artist.substringBefore(",").substringBefore("feat.").substringBefore("ft.").trim()
        val firstPass = if (primaryArtist.isNotBlank()) {
            searchAlbums("$cleanTitle $primaryArtist")
        } else {
            searchAlbums(cleanTitle)
        }
        bestAlbumMatch(cleanTitle, artist, firstPass)?.let { return it }
        if (primaryArtist.isNotBlank()) {
            val secondPass = searchAlbums(cleanTitle)
            return bestAlbumMatch(cleanTitle, artist, secondPass)
        }
        return null
    }

    suspend fun searchMusicCollections(query: String, limit: Int = 12): List<OnlinePlaylist> =
        collections(query, limit)

    private suspend fun collections(query: String, limit: Int, browseId: String? = null, params: String? = null): List<OnlinePlaylist> =
        withContext(Dispatchers.IO) {
            try {
                val body = com.google.gson.JsonObject().apply {
                    add("context", JsonParser.parseString("""{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250601.01.00","hl":"en","gl":"IN"}}"""))
                    if (browseId != null) addProperty("browseId", browseId) else addProperty("query", query)
                    if (params != null) addProperty("params", params)
                }
                val action = if (browseId == null) "search" else "browse"
                val request = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/$action?prettyPrint=false")
                    .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val root = JsonParser.parseString(response.body?.string() ?: return@withContext emptyList())
                    val found = linkedMapOf<String, OnlinePlaylist>()
                    fun textOf(element: com.google.gson.JsonElement?): String {
                        if (element == null || !element.isJsonObject) return ""
                        val obj = element.asJsonObject
                        obj.get("simpleText")?.let { return it.asString.replace('\u00A0', ' ').trim() }
                        val runs = obj.getAsJsonArray("runs") ?: return ""
                        return runs.mapNotNull { it.asJsonObject.get("text")?.asString }
                            .joinToString("")
                            .replace('\u00A0', ' ')
                            .trim()
                    }
                    fun thumbUrlOf(node: com.google.gson.JsonObject?): String {
                        if (node == null) return ""
                        val arr = node.getAsJsonObject("musicThumbnailRenderer")
                            ?.getAsJsonObject("thumbnail")?.getAsJsonArray("thumbnails")
                            ?: node.getAsJsonObject("croppedSquareThumbnailRenderer")
                                ?.getAsJsonObject("thumbnail")?.getAsJsonArray("thumbnails")
                            ?: node.getAsJsonObject("thumbnail")?.getAsJsonArray("thumbnails")
                            ?: node.getAsJsonArray("thumbnails")
                        val raw = runCatching {
                            arr?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
                        }.getOrDefault("")
                        val normalized = when {
                            raw.startsWith("//") -> "https:$raw"
                            raw.startsWith("http://") -> raw.replaceFirst("http://", "https://")
                            else -> raw
                        }
                        if (normalized.isBlank()) return ""
                        return ArtworkQualityOptimizer.optimizeUrl(normalized).ifBlank { normalized }
                    }
                    fun walk(element: com.google.gson.JsonElement) {
                        if (found.size >= limit * 3) return
                        if (element.isJsonObject) {
                            val obj = element.asJsonObject

                            // 1. musicTwoRowItemRenderer (standard album/playlist grid cards)
                            val renderer = obj.getAsJsonObject("musicTwoRowItemRenderer")
                            if (renderer != null) {
                                val title = textOf(renderer.getAsJsonObject("title"))
                                val subtitle = textOf(renderer.getAsJsonObject("subtitle"))
                                val navigation = renderer.getAsJsonObject("navigationEndpoint")
                                    ?.getAsJsonObject("browseEndpoint")
                                    ?: renderer.getAsJsonObject("title")?.getAsJsonArray("runs")?.firstOrNull()?.asJsonObject
                                        ?.getAsJsonObject("navigationEndpoint")?.getAsJsonObject("browseEndpoint")
                                val browseId = navigation?.get("browseId")?.asString.orEmpty()
                                val pageType = navigation?.getAsJsonObject("browseEndpointContextSupportedConfigs")
                                    ?.getAsJsonObject("browseEndpointContextMusicConfig")
                                    ?.get("pageType")?.asString.orEmpty()
                                val artwork = thumbUrlOf(renderer.getAsJsonObject("thumbnailRenderer"))
                                val looksLikeCollection = browseId.isNotBlank() &&
                                    (pageType.contains("ALBUM", true) || pageType.contains("PLAYLIST", true) ||
                                     browseId.startsWith("MPRE") || browseId.startsWith("VL") ||
                                     browseId.startsWith("OLAK"))
                                if (looksLikeCollection && title.isNotBlank()) {
                                    found.putIfAbsent(browseId, OnlinePlaylist(
                                        id = "ytmusic:$browseId",
                                        title = title,
                                        subtitle = subtitle,
                                        artworkUrl = artwork,
                                        songCount = 0,
                                        source = AudioSource.YOUTUBE
                                    ))
                                }
                            }

                            // 2. musicCardShelfRenderer (Top result album spotlight card)
                            val cardRenderer = obj.getAsJsonObject("musicCardShelfRenderer")
                            if (cardRenderer != null) {
                                val nav = cardRenderer.getAsJsonObject("title")
                                    ?.getAsJsonArray("runs")?.firstOrNull()?.asJsonObject
                                    ?.getAsJsonObject("navigationEndpoint")?.getAsJsonObject("browseEndpoint")
                                    ?: cardRenderer.getAsJsonObject("navigationEndpoint")?.getAsJsonObject("browseEndpoint")
                                val bId = nav?.get("browseId")?.asString.orEmpty()
                                val pType = nav?.getAsJsonObject("browseEndpointContextSupportedConfigs")
                                    ?.getAsJsonObject("browseEndpointContextMusicConfig")
                                    ?.get("pageType")?.asString.orEmpty()
                                val isCollection = bId.isNotBlank() && (
                                    pType.contains("ALBUM", true) || pType.contains("PLAYLIST", true) ||
                                    bId.startsWith("MPRE") || bId.startsWith("VL") || bId.startsWith("OLAK")
                                )
                                if (isCollection) {
                                    val title = textOf(cardRenderer.getAsJsonObject("title"))
                                    val subtitle = textOf(cardRenderer.getAsJsonObject("subtitle"))
                                    val artwork = thumbUrlOf(cardRenderer.getAsJsonObject("thumbnail"))
                                    if (title.isNotBlank()) {
                                        found.putIfAbsent(bId, OnlinePlaylist(
                                            id = "ytmusic:$bId",
                                            title = title,
                                            subtitle = subtitle,
                                            artworkUrl = artwork,
                                            songCount = 0,
                                            source = AudioSource.YOUTUBE
                                        ))
                                    }
                                }
                            }

                            // 3. musicResponsiveListItemRenderer (list item collections)
                            val responsiveRenderer = obj.getAsJsonObject("musicResponsiveListItemRenderer")
                            if (responsiveRenderer != null) {
                                val nav = responsiveRenderer.getAsJsonObject("navigationEndpoint")
                                    ?.getAsJsonObject("browseEndpoint")
                                    ?: responsiveRenderer.getAsJsonArray("flexColumns")?.firstOrNull()?.asJsonObject
                                        ?.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                                        ?.getAsJsonObject("text")
                                        ?.getAsJsonArray("runs")?.firstOrNull()?.asJsonObject
                                        ?.getAsJsonObject("navigationEndpoint")
                                        ?.getAsJsonObject("browseEndpoint")
                                val bId = nav?.get("browseId")?.asString.orEmpty()
                                val pType = nav?.getAsJsonObject("browseEndpointContextSupportedConfigs")
                                    ?.getAsJsonObject("browseEndpointContextMusicConfig")
                                    ?.get("pageType")?.asString.orEmpty()
                                val isCollection = bId.isNotBlank() && (
                                    pType.contains("ALBUM", true) || pType.contains("PLAYLIST", true) ||
                                    bId.startsWith("MPRE") || bId.startsWith("VL") || bId.startsWith("OLAK")
                                )
                                if (isCollection) {
                                    val flex = responsiveRenderer.getAsJsonArray("flexColumns")
                                    val title = if (flex != null && flex.size() > 0) {
                                        textOf(flex[0].asJsonObject.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")?.getAsJsonObject("text"))
                                    } else ""
                                    val subtitle = if (flex != null && flex.size() > 1) {
                                        textOf(flex[1].asJsonObject.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")?.getAsJsonObject("text"))
                                    } else ""
                                    val artwork = thumbUrlOf(responsiveRenderer.getAsJsonObject("thumbnail"))
                                    if (title.isNotBlank()) {
                                        found.putIfAbsent(bId, OnlinePlaylist(
                                            id = "ytmusic:$bId",
                                            title = title,
                                            subtitle = subtitle,
                                            artworkUrl = artwork,
                                            songCount = 0,
                                            source = AudioSource.YOUTUBE
                                        ))
                                    }
                                }
                            }
                            for ((_, child) in obj.entrySet()) walk(child)
                        } else if (element.isJsonArray) {
                            element.asJsonArray.forEach(::walk)
                        }
                    }
                    walk(root)
                    found.values.take(limit)
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    private fun applyYouTubeAuthHeaders(builder: Request.Builder, cookie: String?) {
        if (cookie.isNullOrBlank()) return
        builder.header("Cookie", cookie)
        val sapisid = cookie.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("SAPISID=") || it.startsWith("__Secure-3PAPISID=") }
            ?.substringAfter("=")
            ?.trim()
        if (!sapisid.isNullOrBlank()) {
            val ts = System.currentTimeMillis() / 1000L
            val raw = "$ts $sapisid https://music.youtube.com"
            val hash = MessageDigest.getInstance("SHA-1")
                .digest(raw.toByteArray())
                .joinToString("") { "%02x".format(it) }
            builder.header("Authorization", "SAPISIDHASH ${ts}_$hash")
            builder.header("X-Origin", "https://music.youtube.com")
        }
    }

    sealed interface SmartYtmLink {
        data class Song(val videoId: String) : SmartYtmLink
        data class Album(val browseId: String) : SmartYtmLink
        data class Playlist(val browseId: String) : SmartYtmLink
        data class Artist(val idOrHandle: String) : SmartYtmLink
    }

    fun parseSmartYtmLink(url: String): SmartYtmLink? {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return null

        val listId = Regex("[?&]list=([^&#]+)").find(trimmed)?.groupValues?.getOrNull(1)
        val browseId = Regex("/browse/([^/?&#]+)").find(trimmed)?.groupValues?.getOrNull(1)
        val videoId = Regex("[?&]v=([a-zA-Z0-9_-]{6,})").find(trimmed)?.groupValues?.getOrNull(1)
            ?: Regex("youtu\\.be/([a-zA-Z0-9_-]{6,})").find(trimmed)?.groupValues?.getOrNull(1)
        val channelId = Regex("/channel/([^/?&#]+)").find(trimmed)?.groupValues?.getOrNull(1)
        val handle = Regex("/(@[^/?&#]+)").find(trimmed)?.groupValues?.getOrNull(1)

        if (browseId != null) {
            return when {
                browseId.startsWith("MPREb_") || browseId.startsWith("OLAK") -> SmartYtmLink.Album(browseId)
                browseId.startsWith("UC") -> SmartYtmLink.Artist(browseId)
                else -> SmartYtmLink.Playlist(browseId)
            }
        }
        if (listId != null && !listId.startsWith("RDAMVM")) {
            return if (listId.startsWith("OLAK")) {
                SmartYtmLink.Album(listId)
            } else {
                SmartYtmLink.Playlist(listId)
            }
        }
        if (videoId != null) return SmartYtmLink.Song(videoId)
        if (channelId != null) return SmartYtmLink.Artist(channelId)
        if (handle != null) return SmartYtmLink.Artist(handle)

        return when {
            trimmed.startsWith("MPREb_") || trimmed.startsWith("OLAK") -> SmartYtmLink.Album(trimmed)
            trimmed.startsWith("PL") || trimmed.startsWith("RDCLAK") || trimmed.startsWith("VL") -> SmartYtmLink.Playlist(trimmed)
            trimmed.startsWith("UC") || trimmed.startsWith("@") -> SmartYtmLink.Artist(trimmed)
            else -> null
        }
    }

    fun extractBrowseIdFromUrl(url: String): String? {
        val trimmed = url.trim()
        Regex("[?&]list=([^&#]+)").find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        Regex("/browse/([^/?&#]+)").find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        return if (trimmed.startsWith("PL") || trimmed.startsWith("OLAK") ||
            trimmed.startsWith("RDCLAK") || trimmed.startsWith("MPREb_") ||
            trimmed.startsWith("VL")
        ) trimmed else null
    }

    suspend fun fetchPlaylistDetails(
        browseOrListId: String,
        cookie: String? = null
    ): Pair<OnlinePlaylist, List<OnlineSong>> = withContext(Dispatchers.IO) {
        var browseId = browseOrListId.trim()
        if (browseId.startsWith("PL") || browseId.startsWith("RDCLAK") || browseId.startsWith("OLAK")) {
            browseId = "VL$browseId"
        }
        val payload = """
            {
              "context": {"client": {"clientName":"WEB_REMIX","clientVersion":"1.20250601.01.00","hl":"en","gl":"IN"}},
              "browseId": "${browseId.replace("\\", "\\\\").replace("\"", "\\\"")}"
            }
        """.trimIndent()
        val reqBuilder = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
            .header("Content-Type", "application/json")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
        applyYouTubeAuthHeaders(reqBuilder, cookie)

        var headerTitle = ""
        var headerArt = ""
        val tracks = mutableListOf<OnlineSong>()
        runCatching {
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use
                val json = response.body?.string() ?: return@use
                val rootObj = JsonParser.parseString(json).asJsonObject
                fun findHeader(el: com.google.gson.JsonElement) {
                    if (headerTitle.isNotBlank() && headerArt.isNotBlank()) return
                    if (el.isJsonObject) {
                        val o = el.asJsonObject
                        val hdr = o.getAsJsonObject("musicDetailHeaderRenderer")
                            ?: o.getAsJsonObject("musicResponsiveHeaderRenderer")
                            ?: o.getAsJsonObject("musicVisualHeaderRenderer")
                        if (hdr != null) {
                            if (headerTitle.isBlank()) {
                                headerTitle = hdr.getAsJsonObject("title")
                                    ?.getAsJsonArray("runs")
                                    ?.firstOrNull()?.asJsonObject?.get("text")?.asString.orEmpty()
                            }
                            if (headerArt.isBlank()) {
                                val thumbs = hdr.getAsJsonObject("thumbnail")
                                    ?.getAsJsonObject("musicThumbnailRenderer")
                                    ?.getAsJsonObject("thumbnail")
                                    ?.getAsJsonArray("thumbnails")
                                    ?: hdr.getAsJsonObject("thumbnail")
                                        ?.getAsJsonObject("croppedSquareThumbnailRenderer")
                                        ?.getAsJsonObject("thumbnail")
                                        ?.getAsJsonArray("thumbnails")
                                headerArt = ArtworkQualityOptimizer.optimizeUrl(
                                    thumbs?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
                                )
                            }
                        }
                        for ((_, child) in o.entrySet()) findHeader(child)
                    } else if (el.isJsonArray) {
                        for (child in el.asJsonArray) findHeader(child)
                    }
                }
                findHeader(rootObj)
                tracks.addAll(parseMusicCollectionTracks(json).distinctBy { it.id }.map {
                    if (it.artworkUrl.isBlank() && headerArt.isNotBlank()) it.copy(artworkUrl = headerArt) else it
                })
            }
        }
        val playlist = OnlinePlaylist(
            id = browseId,
            title = headerTitle.ifBlank { "Imported Playlist" },
            subtitle = "YouTube Music",
            artworkUrl = headerArt.ifBlank { tracks.firstOrNull()?.artworkUrl.orEmpty() },
            source = AudioSource.YOUTUBE
        )
        playlist to tracks
    }

    suspend fun fetchYouTubeDataApiPlaylists(accessToken: String): List<OnlinePlaylist> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) return@withContext emptyList()
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/playlists?part=snippet,contentDetails&mine=true&maxResults=50")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val out = mutableListOf<OnlinePlaylist>()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val items = JsonParser.parseString(body).asJsonObject.getAsJsonArray("items") ?: return@use
                    for (el in items) {
                        val o = el.asJsonObject
                        val id = o.get("id")?.asString.orEmpty()
                        val snippet = o.getAsJsonObject("snippet") ?: continue
                        val title = snippet.get("title")?.asString.orEmpty()
                        val thumbs = snippet.getAsJsonObject("thumbnails")
                        val art = (thumbs?.getAsJsonObject("maxres")
                            ?: thumbs?.getAsJsonObject("high")
                            ?: thumbs?.getAsJsonObject("medium")
                            ?: thumbs?.getAsJsonObject("default"))
                            ?.get("url")?.asString.orEmpty()
                        if (id.isNotBlank() && title.isNotBlank()) {
                            out.add(
                                OnlinePlaylist(
                                    id = id,
                                    title = title,
                                    subtitle = "Google Account",
                                    artworkUrl = ArtworkQualityOptimizer.optimizeUrl(art),
                                    source = AudioSource.YOUTUBE
                                )
                            )
                        }
                    }
                }
            }
            out
        }

    suspend fun fetchYouTubeDataApiPlaylistItems(
        playlistId: String,
        accessToken: String
    ): List<OnlineSong> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || playlistId.isBlank()) return@withContext emptyList()
        val cleanId = playlistId.removePrefix("VL")
        val req = Request.Builder()
            .url("https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&playlistId=$cleanId&maxResults=50")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val songs = mutableListOf<OnlineSong>()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val body = resp.body?.string() ?: return@use
                val items = JsonParser.parseString(body).asJsonObject.getAsJsonArray("items") ?: return@use
                for (el in items) {
                    val snippet = el.asJsonObject.getAsJsonObject("snippet") ?: continue
                    val videoId = snippet.getAsJsonObject("resourceId")?.get("videoId")?.asString.orEmpty()
                    val title = snippet.get("title")?.asString.orEmpty()
                    val channel = snippet.get("videoOwnerChannelTitle")?.asString
                        ?: snippet.get("channelTitle")?.asString.orEmpty()
                    val thumbs = snippet.getAsJsonObject("thumbnails")
                    val art = (thumbs?.getAsJsonObject("maxres")
                        ?: thumbs?.getAsJsonObject("high")
                        ?: thumbs?.getAsJsonObject("medium")
                        ?: thumbs?.getAsJsonObject("default"))
                        ?.get("url")?.asString.orEmpty()
                    if (videoId.isNotBlank() && title.isNotBlank() && title != "Deleted video" && title != "Private video") {
                        songs.add(
                            OnlineSong(
                                id = videoId,
                                title = title,
                                artist = channel.removeSuffix(" - Topic").ifBlank { "YouTube Music" },
                                artworkUrl = ArtworkQualityOptimizer.optimizeUrl(art),
                                source = AudioSource.YOUTUBE
                            )
                        )
                    }
                }
            }
        }
        songs
    }

    suspend fun fetchYouTubeDataApiLikedMusic(accessToken: String): List<OnlineSong> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) return@withContext emptyList()
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=snippet,contentDetails&myRating=like&maxResults=50")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val songs = mutableListOf<OnlineSong>()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val items = JsonParser.parseString(body).asJsonObject.getAsJsonArray("items") ?: return@use
                    for (el in items) {
                        val o = el.asJsonObject
                        val id = o.get("id")?.asString.orEmpty()
                        val snippet = o.getAsJsonObject("snippet") ?: continue
                        val categoryId = snippet.get("categoryId")?.asString.orEmpty()
                        if (categoryId != "10") continue

                        val title = snippet.get("title")?.asString.orEmpty()
                        if (title.contains("#shorts", ignoreCase = true) ||
                            title.contains("#short", ignoreCase = true)
                        ) continue

                        val isoDuration = o.getAsJsonObject("contentDetails")?.get("duration")?.asString.orEmpty()
                        val durationSec = parseIso8601DurationSeconds(isoDuration)
                        if (durationSec in 1..60) continue

                        val channel = snippet.get("channelTitle")?.asString.orEmpty()
                        val thumbs = snippet.getAsJsonObject("thumbnails")
                        val art = (thumbs?.getAsJsonObject("maxres")
                            ?: thumbs?.getAsJsonObject("high")
                            ?: thumbs?.getAsJsonObject("medium")
                            ?: thumbs?.getAsJsonObject("default"))
                            ?.get("url")?.asString.orEmpty()
                        if (id.isNotBlank() && title.isNotBlank()) {
                            songs.add(
                                OnlineSong(
                                    id = id,
                                    title = title,
                                    artist = channel.removeSuffix(" - Topic").ifBlank { "YouTube Music" },
                                    artworkUrl = ArtworkQualityOptimizer.optimizeUrl(art),
                                    source = AudioSource.YOUTUBE
                                )
                            )
                        }
                    }
                }
            }
            songs
        }

    private fun parseIso8601DurationSeconds(iso: String): Long {
        if (iso.isBlank()) return 0L
        val match = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$").matchEntire(iso) ?: return 0L
        val h = match.groupValues[1].toLongOrNull() ?: 0L
        val m = match.groupValues[2].toLongOrNull() ?: 0L
        val s = match.groupValues[3].toLongOrNull() ?: 0L
        return h * 3600L + m * 60L + s
    }

    suspend fun fetchUserPlaylists(cookie: String): List<OnlinePlaylist> = withContext(Dispatchers.IO) {
        if (cookie.isBlank()) return@withContext emptyList()
        val payload = """
            {
              "context": {"client": {"clientName":"WEB_REMIX","clientVersion":"1.20250601.01.00","hl":"en","gl":"IN"}},
              "browseId": "FEmusic_liked_playlists"
            }
        """.trimIndent()
        val reqBuilder = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
            .header("Content-Type", "application/json")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
        applyYouTubeAuthHeaders(reqBuilder, cookie)

        val playlists = mutableListOf<OnlinePlaylist>()
        runCatching {
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use
                val json = response.body?.string() ?: return@use
                val rootObj = JsonParser.parseString(json).asJsonObject
                fun scan(el: com.google.gson.JsonElement) {
                    if (el.isJsonObject) {
                        val o = el.asJsonObject
                        val twoRow = o.getAsJsonObject("musicTwoRowItemRenderer")
                        if (twoRow != null) {
                            val browseId = twoRow.getAsJsonObject("navigationEndpoint")
                                ?.getAsJsonObject("browseEndpoint")
                                ?.get("browseId")?.asString.orEmpty()
                            val title = twoRow.getAsJsonObject("title")
                                ?.getAsJsonArray("runs")
                                ?.firstOrNull()?.asJsonObject?.get("text")?.asString.orEmpty()
                            val art = twoRow.getAsJsonObject("thumbnailRenderer")
                                ?.getAsJsonObject("musicThumbnailRenderer")
                                ?.getAsJsonObject("thumbnail")
                                ?.getAsJsonArray("thumbnails")
                                ?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
                            if (browseId.isNotBlank() && title.isNotBlank() && browseId != "FEmusic_liked_playlists") {
                                playlists.add(
                                    OnlinePlaylist(
                                        id = browseId,
                                        title = title,
                                        subtitle = "YouTube Music Account",
                                        artworkUrl = ArtworkQualityOptimizer.optimizeUrl(art),
                                        source = AudioSource.YOUTUBE
                                    )
                                )
                            }
                        }
                        for ((_, child) in o.entrySet()) scan(child)
                    } else if (el.isJsonArray) {
                        for (child in el.asJsonArray) scan(child)
                    }
                }
                scan(rootObj)
            }
        }
        playlists.distinctBy { it.id }
    }

    /**
     * AuraMusic-style normalized album matcher: strips edition noise, punctuation, and diacritics,
     * scores title and artist overlap, and prefers official YouTube Music `MPRE` album IDs.
     */
    internal fun bestAlbumMatch(
        albumTitle: String,
        artist: String,
        candidates: List<OnlinePlaylist>
    ): OnlinePlaylist? {
        if (candidates.isEmpty() || albumTitle.isBlank()) return null
        val targetRaw = normalizeAlbumToken(albumTitle)
        val targetCore = stripAlbumEdition(albumTitle)
        val targetArtists = artistTokens(artist)
        var best: OnlinePlaylist? = null
        var bestScore = 0
        for (candidate in candidates) {
            val candRaw = normalizeAlbumToken(candidate.title)
            val candCore = stripAlbumEdition(candidate.title)
            val titleScore = when {
                targetRaw.isNotBlank() && candRaw == targetRaw -> 60
                targetCore.isNotBlank() && candCore == targetCore -> 48
                targetCore.length >= 4 && (candCore.contains(targetCore) || targetCore.contains(candCore)) -> 26
                else -> 0
            }
            if (titleScore == 0) continue
            val candSub = normalizeAlbumToken(candidate.subtitle)
            val artistScore = when {
                targetArtists.isEmpty() -> 15
                targetArtists.all { it in candSub } -> 35
                targetArtists.any { it in candSub } -> 22
                else -> -45
            }
            if (artistScore < 0) continue
            val officialBonus = if (candidate.id.contains("MPRE")) 15 else 0
            val score = titleScore + artistScore + officialBonus
            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return if (bestScore >= 50) best else null
    }

    private fun normalizeAlbumToken(value: String): String {
        val decomposed = java.text.Normalizer.normalize(value.lowercase(), java.text.Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }

    private fun stripAlbumEdition(value: String): String {
        val stripped = value
            .replace(Regex("\\((?:deluxe|expanded|special|collector|bonus|anniversary|remaster(?:ed)?|explicit|clean|edition|version)[^)]*\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[(?:deluxe|expanded|special|bonus|remaster(?:ed)?|explicit|clean|edition|version)[^]]*]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+-\\s+(?:single|ep|deluxe|remaster(?:ed)?)$", RegexOption.IGNORE_CASE), "")
        return normalizeAlbumToken(stripped)
    }

    private fun artistTokens(value: String): List<String> =
        value.split(",", "&", "feat.", "Feat.", "ft.", "Ft.", " x ", " X ")
            .map { normalizeAlbumToken(it) }
            .filter { it.length >= 2 }
            .distinct()

    /** Browse a YouTube Music album/playlist and return the tracks actually in it. */
    suspend fun getMusicCollectionSongs(
        collection: OnlinePlaylist,
        cookie: String? = null,
        oauthAccessToken: String? = null
    ): List<OnlineSong> =
        withContext(Dispatchers.IO) {
            var browseId = collection.id.trim()
            for (prefix in listOf("ytmusic:", "ytmusic_album_", "ytmusic_", "album_")) {
                if (browseId.startsWith(prefix, ignoreCase = true)) {
                    browseId = browseId.substring(prefix.length).trim()
                }
            }
            if (browseId.isBlank()) return@withContext emptyList()

            // If it's a playlist or release collection starting with PL, RDCLAK, or OLAK, InnerTube requires VL prefix
            if (browseId.startsWith("PL") || browseId.startsWith("RDCLAK") || browseId.startsWith("OLAK")) {
                browseId = "VL$browseId"
            }

            try {
                val payload = """
                    {
                      "context": {"client": {"clientName":"WEB_REMIX","clientVersion":"1.20250601.01.00","hl":"en","gl":"IN"}},
                      "browseId": "${browseId.replace("\\", "\\\\").replace("\"", "\\\"")}"
                    }
                """.trimIndent()
                val requestBuilder = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                    .header("Content-Type", "application/json")
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                applyYouTubeAuthHeaders(requestBuilder, cookie)
                val request = requestBuilder.build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val json = response.body?.string() ?: return@withContext emptyList()

                    val headerArtwork = try {
                        val rootObj = JsonParser.parseString(json).asJsonObject
                        var art = ""
                        fun findHeaderArt(el: com.google.gson.JsonElement) {
                            if (art.isNotBlank()) return
                            if (el.isJsonObject) {
                                val o = el.asJsonObject
                                if (o.has("musicDetailHeaderRenderer") || o.has("musicResponsiveHeaderRenderer") || o.has("musicVisualHeaderRenderer")) {
                                    val header = o.getAsJsonObject("musicDetailHeaderRenderer")
                                        ?: o.getAsJsonObject("musicResponsiveHeaderRenderer")
                                        ?: o.getAsJsonObject("musicVisualHeaderRenderer")
                                    val thumbs = header?.getAsJsonObject("thumbnail")
                                        ?.getAsJsonObject("musicThumbnailRenderer")
                                        ?.getAsJsonObject("thumbnail")
                                        ?.getAsJsonArray("thumbnails")
                                        ?: header?.getAsJsonObject("thumbnail")
                                            ?.getAsJsonObject("croppedSquareThumbnailRenderer")
                                            ?.getAsJsonObject("thumbnail")
                                            ?.getAsJsonArray("thumbnails")
                                    art = thumbs?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
                                }
                                if (art.isBlank()) {
                                    for ((_, child) in o.entrySet()) findHeaderArt(child)
                                }
                            }
                        }
                        findHeaderArt(rootObj)
                        ArtworkQualityOptimizer.optimizeUrl(art)
                    } catch (_: Exception) { "" }

                    val fallbackArt = collection.artworkUrl.ifBlank { headerArtwork }

                    val parsed = parseMusicCollectionTracks(json).distinctBy { it.id }.map {
                        val trackArt = it.artworkUrl.ifBlank { fallbackArt }
                            .ifBlank { "https://i.ytimg.com/vi/${it.id}/hqdefault.jpg" }
                        it.copy(
                            album = collection.title,
                            artworkUrl = trackArt,
                            source = AudioSource.YOUTUBE
                        )
                    }
                    if (parsed.isNotEmpty()) {
                        collectionTrackCountCache[collection.id] = parsed.size
                        parsed
                    } else if (!oauthAccessToken.isNullOrBlank()) {
                        fetchYouTubeDataApiPlaylistItems(collection.id, oauthAccessToken).also {
                            if (it.isNotEmpty()) collectionTrackCountCache[collection.id] = it.size
                        }
                    } else emptyList()
                }
            } catch (_: Exception) {
                if (!oauthAccessToken.isNullOrBlank()) fetchYouTubeDataApiPlaylistItems(collection.id, oauthAccessToken)
                else emptyList()
            }
        }

    /**
     * Playlist browse responses can contain standard playlistVideoRenderer rows,
     * while search responses usually contain musicResponsiveListItemRenderer rows.
     * Try the existing music parser first, then parse standard playlist rows so a
     * valid collection is not shown as empty just because YouTube changed its renderer.
     */
    private fun parseMusicCollectionTracks(jsonString: String): List<OnlineSong> {
        // Album pages also contain videos and recommendations outside the track shelf.
        fun shelf(node: com.google.gson.JsonElement): com.google.gson.JsonElement? {
            if (node.isJsonArray) return node.asJsonArray.firstNotNullOfOrNull(::shelf)
            if (!node.isJsonObject) return null
            val obj = node.asJsonObject
            return obj.get("musicPlaylistShelfRenderer") ?: obj.get("musicShelfRenderer")
                ?: obj.entrySet().firstNotNullOfOrNull { shelf(it.value) }
        }
        val musicTracks = parseInnertubeSearch(shelf(JsonParser.parseString(jsonString))?.toString() ?: jsonString)
        if (musicTracks.isNotEmpty()) return musicTracks

        val tracks = linkedMapOf<String, OnlineSong>()
        try {
            val root = JsonParser.parseString(jsonString)

            fun textOf(element: com.google.gson.JsonElement?): String {
                if (element == null || !element.isJsonObject) return ""
                val obj = element.asJsonObject
                val simple = obj.get("simpleText")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                if (simple.isNotBlank()) return simple.replace('\u00A0', ' ').trim()
                val runs = obj.getAsJsonArray("runs") ?: return ""
                return runs.mapNotNull { run ->
                    run.takeIf { it.isJsonObject }?.asJsonObject
                        ?.get("text")?.takeIf { !it.isJsonNull }?.asString
                }.joinToString("").replace('\u00A0', ' ').trim()
            }

            fun walk(element: com.google.gson.JsonElement) {
                if (element.isJsonObject) {
                    val obj = element.asJsonObject
                    val renderer = obj.getAsJsonObject("playlistVideoRenderer")
                    if (renderer != null) {
                        val videoId = renderer.get("videoId")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                            .ifBlank {
                                renderer.getAsJsonObject("navigationEndpoint")
                                    ?.getAsJsonObject("watchEndpoint")
                                    ?.get("videoId")?.asString.orEmpty()
                            }
                        if (videoId.isNotBlank()) {
                            val title = textOf(renderer.getAsJsonObject("title")).ifBlank { "Unknown Title" }
                            val artist = textOf(renderer.getAsJsonObject("shortBylineText"))
                                .ifBlank { textOf(renderer.getAsJsonObject("longBylineText")) }
                                .ifBlank { "YouTube Artist" }
                            val thumbnails = renderer.getAsJsonObject("thumbnail")?.getAsJsonArray("thumbnails")
                            val artwork = try {
                                thumbnails?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
                            } catch (_: Exception) { "" }
                            val duration = com.aman.auramusic.online.filter.TrendingSongFilter
                                .parseDurationToSeconds(textOf(renderer.getAsJsonObject("lengthText")))
                            tracks.putIfAbsent(videoId, OnlineSong(
                                id = videoId,
                                title = title,
                                artist = artist,
                                album = "YouTube Music",
                                artworkUrl = ArtworkQualityOptimizer.optimizeUrl(artwork)
                                    .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                                durationSeconds = duration,
                                source = AudioSource.YOUTUBE,
                                bitrate = "Adaptive",
                                format = "M4A/Opus"
                            ))
                        }
                    }
                    for ((_, child) in obj.entrySet()) walk(child)
                } else if (element.isJsonArray) {
                    for (child in element.asJsonArray) walk(child)
                }
            }

            walk(root)
        } catch (e: Exception) {
            android.util.Log.w("PipedService", "Unable to parse YouTube Music playlist browse response", e)
        }
        return tracks.values.toList()
    }

    private fun searchInnertube(query: String): List<OnlineSong> {
        val withParams = executeInnertubeSearch(
            query = query,
            params = "EgWKAQIIAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D"
        )
        if (withParams.isNotEmpty()) return withParams
        return executeInnertubeSearch(query = query, params = null)
    }

    private fun executeInnertubeSearch(query: String, params: String?, timeoutSeconds: Long? = null): List<OnlineSong> {
        return try {
            val paramsField = if (params != null) ""","params": "$params"""" else ""
            val payload = """
                {
                    "context": {
                        "client": {
                            "clientName": "WEB_REMIX",
                            "clientVersion": "1.20250601.01.00",
                            "hl": "en",
                            "gl": "US"
                        }
                    },
                    "query": "${query.replace("\\", "\\\\").replace("\"", "\\\"")}"$paramsField
                }
            """.trimIndent()

            val body = payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())

            val request = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(body)
                .header("Content-Type", "application/json")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .build()

            client.newCall(request).apply {
                timeoutSeconds?.let { timeout().timeout(it, TimeUnit.SECONDS) }
            }.execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val json = resp.body?.string() ?: return emptyList()
                parseInnertubeSearch(json)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun parseInnertubeSearch(jsonString: String): List<OnlineSong> {
        val songs = mutableListOf<OnlineSong>()
        try {
            val root = JsonParser.parseString(jsonString).asJsonObject
            fun searchElements(elem: com.google.gson.JsonElement) {
                if (elem.isJsonObject) {
                    val obj = elem.asJsonObject
                    if (obj.has("musicResponsiveListItemRenderer")) {
                        val renderer = obj.getAsJsonObject("musicResponsiveListItemRenderer")
                        var videoId = renderer.getAsJsonObject("playlistItemData")?.get("videoId")?.asString.orEmpty()
                        if (videoId.isBlank()) {
                            videoId = renderer.getAsJsonObject("navigationEndpoint")
                                ?.getAsJsonObject("watchEndpoint")
                                ?.get("videoId")?.asString.orEmpty()
                        }
                        if (videoId.isBlank()) {
                            videoId = renderer.getAsJsonObject("overlay")
                                ?.getAsJsonObject("musicItemThumbnailOverlayRenderer")
                                ?.getAsJsonObject("content")
                                ?.getAsJsonObject("musicPlayButtonRenderer")
                                ?.getAsJsonObject("playNavigationEndpoint")
                                ?.getAsJsonObject("watchEndpoint")
                                ?.get("videoId")?.asString.orEmpty()
                        }
                        if (videoId.isBlank()) {
                            val flex = renderer.getAsJsonArray("flexColumns")
                            if (flex != null) {
                                for (f in flex) {
                                    val runs = f.asJsonObject
                                        .getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                                        ?.getAsJsonObject("text")
                                        ?.getAsJsonArray("runs")
                                    if (runs != null) {
                                        for (r in runs) {
                                            val v = r.asJsonObject.getAsJsonObject("navigationEndpoint")
                                                ?.getAsJsonObject("watchEndpoint")
                                                ?.get("videoId")?.asString.orEmpty()
                                            if (v.isNotBlank()) {
                                                videoId = v
                                                break
                                            }
                                        }
                                    }
                                    if (videoId.isNotBlank()) break
                                }
                            }
                        }

                        if (videoId.isNotBlank()) {
                            val flex = renderer.getAsJsonArray("flexColumns")
                            var title = "Unknown Title"
                            var artist = "YouTube Artist"
                            if (flex != null && flex.size() > 0) {
                                try {
                                    val textObj = flex[0].asJsonObject
                                        .getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                                        ?.getAsJsonObject("text")
                                    val simple = textObj?.get("simpleText")?.asString
                                    if (!simple.isNullOrBlank()) {
                                        title = simple.replace('\u00A0', ' ').trim()
                                    } else {
                                        val runs = textObj?.getAsJsonArray("runs")
                                        if (runs != null && runs.size() > 0) {
                                            title = runs.mapNotNull { it.asJsonObject.get("text")?.asString }
                                                .joinToString("")
                                                .replace('\u00A0', ' ')
                                                .trim()
                                        }
                                    }
                                } catch (t: Throwable) {}
                            }
                            if (flex != null && flex.size() > 1) {
                                try {
                                    val runs = flex[1].asJsonObject
                                        .getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                                        ?.getAsJsonObject("text")
                                        ?.getAsJsonArray("runs")
                                    if (runs != null && runs.size() > 0) {
                                        val artistSb = StringBuilder()
                                        for (r in runs) {
                                            val t = r.asJsonObject.get("text")?.asString.orEmpty()
                                            val trimmed = t.trim()
                                            if (trimmed == "•" || trimmed == "·" || trimmed == "|") break
                                            artistSb.append(t)
                                        }
                                        val parsedArtist = artistSb.toString()
                                            .replace('\u00A0', ' ')
                                            .trim()
                                            .trimEnd(',', '&', ' ')
                                        if (parsedArtist.isNotBlank()) {
                                            artist = parsedArtist
                                        }
                                    }
                                } catch (t: Throwable) {}
                            }

                            val thumb = try {
                                renderer.getAsJsonObject("thumbnail")
                                    ?.getAsJsonObject("musicThumbnailRenderer")
                                    ?.getAsJsonObject("thumbnail")
                                    ?.getAsJsonArray("thumbnails")
                                    ?.last()?.asJsonObject?.get("url")?.asString ?: ""
                            } catch (t: Throwable) { "" }

                            // Extract duration from fixedColumns or flexColumns
                            var durationSeconds = 0L
                            val fixed = renderer.getAsJsonArray("fixedColumns")
                            if (fixed != null) {
                                for (f in fixed) {
                                    val textObj = f.asJsonObject
                                        .getAsJsonObject("musicResponsiveListItemFixedColumnRenderer")
                                        ?.getAsJsonObject("text")
                                    val simple = textObj?.get("simpleText")?.asString
                                    if (!simple.isNullOrBlank()) {
                                        val sec = com.aman.auramusic.online.filter.TrendingSongFilter.parseDurationToSeconds(simple)
                                        if (sec > 0L) {
                                            durationSeconds = sec
                                            break
                                        }
                                    }
                                    val runs = textObj?.getAsJsonArray("runs")
                                    if (runs != null) {
                                        for (r in runs) {
                                            val t = r.asJsonObject.get("text")?.asString ?: ""
                                            val sec = com.aman.auramusic.online.filter.TrendingSongFilter.parseDurationToSeconds(t)
                                            if (sec > 0L) {
                                                durationSeconds = sec
                                                break
                                            }
                                        }
                                    }
                                    if (durationSeconds > 0L) break
                                }
                            }

                            if (durationSeconds == 0L && flex != null) {
                                for (f in flex) {
                                    val textObj = f.asJsonObject
                                        .getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                                        ?.getAsJsonObject("text")
                                    val simple = textObj?.get("simpleText")?.asString
                                    if (!simple.isNullOrBlank()) {
                                        val sec = com.aman.auramusic.online.filter.TrendingSongFilter.parseDurationToSeconds(simple)
                                        if (sec > 0L) {
                                            durationSeconds = sec
                                            break
                                        }
                                    }
                                    val runs = textObj?.getAsJsonArray("runs")
                                    if (runs != null) {
                                        for (r in runs) {
                                            val t = r.asJsonObject.get("text")?.asString ?: ""
                                            val sec = com.aman.auramusic.online.filter.TrendingSongFilter.parseDurationToSeconds(t)
                                            if (sec > 0L) {
                                                durationSeconds = sec
                                                break
                                            }
                                        }
                                    }
                                    if (durationSeconds > 0L) break
                                }
                            }

                            songs.add(
                                OnlineSong(
                                    id = videoId,
                                    title = title,
                                    artist = artist,
                                    album = "YouTube Music",
                                    artworkUrl = ArtworkQualityOptimizer.optimizeUrl(thumb)
                                        .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                                    durationSeconds = durationSeconds,
                                    source = AudioSource.YOUTUBE,
                                    bitrate = "Adaptive",
                                    format = "M4A/Opus"
                                )
                            )
                        }
                    } else {
                        for (entry in obj.entrySet()) {
                            searchElements(entry.value)
                        }
                    }
                } else if (elem.isJsonArray) {
                    for (child in elem.asJsonArray) {
                        searchElements(child)
                    }
                }
            }
            searchElements(root)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return songs
    }

    suspend fun resolveAudioStream(song: OnlineSong): OnlineSong = withContext(Dispatchers.IO) {
        if (song.streamUrl.isNotBlank()) return@withContext song

        for (baseUrl in orderedInstances()) {
            val url = "$baseUrl/streams/${song.id}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: return@use
                        val resolvedSong = parsePipedStream(body, song)
                        if (resolvedSong.streamUrl.isNotBlank()) {
                            markInstanceHealthy(baseUrl)
                            return@withContext resolvedSong
                        }
                    } else {
                        markInstanceFailed(baseUrl)
                    }
                }
            } catch (e: Exception) {
                markInstanceFailed(baseUrl)
            }
        }
        song
    }

    private fun parsePipedSearchResults(jsonString: String): List<OnlineSong> {
        val songs = mutableListOf<OnlineSong>()
        try {
            val root = JsonParser.parseString(jsonString).asJsonObject
            val items = root.getAsJsonArray("items") ?: return emptyList()

            for (elem in items) {
                val obj = elem.asJsonObject
                val urlPath = obj.get("url")?.asString ?: continue
                val videoId = urlPath.substringAfter("v=").substringBefore("&")
                if (videoId.isBlank()) continue

                val title = obj.get("title")?.asString ?: "Unknown Title"
                val uploader = obj.get("uploaderName")?.asString ?: "Unknown Artist"
                val thumbnail = obj.get("thumbnail")?.asString ?: ""
                val duration = obj.get("duration")?.asLong ?: 0L

                songs.add(
                    OnlineSong(
                        id = videoId,
                        title = title,
                        artist = uploader,
                        album = "YouTube Music",
                        artworkUrl = ArtworkQualityOptimizer.optimizeUrl(thumbnail),
                        durationSeconds = duration,
                        source = AudioSource.YOUTUBE,
                        bitrate = "Adaptive",
                        format = "M4A/Opus"
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return songs
    }

    private fun parsePipedStream(jsonString: String, baseSong: OnlineSong): OnlineSong {
        try {
            val root = JsonParser.parseString(jsonString).asJsonObject
            val audioStreams = root.getAsJsonArray("audioStreams") ?: return baseSong

            var bestUrl = ""
            var bestBitrate = 0
            var bestQuality = "160 kbps"
            var bestFormat = "M4A"

            for (elem in audioStreams) {
                val stream = elem.asJsonObject
                val url = stream.get("url")?.asString ?: continue
                val bitrate = stream.get("bitrate")?.asInt ?: 0
                val quality = stream.get("quality")?.asString ?: "128 kbps"
                val format = stream.get("format")?.asString ?: "M4A"

                if (bitrate > bestBitrate) {
                    bestBitrate = bitrate
                    bestUrl = url
                    bestQuality = quality
                    bestFormat = format
                }
            }

            if (bestUrl.isNotBlank()) {
                return baseSong.copy(
                    streamUrl = bestUrl,
                    bitrate = bestQuality,
                    format = bestFormat
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return baseSong
    }

    suspend fun fetchMoodAndGenres(): List<MoodGenreCategory> = withContext(Dispatchers.IO) {
        synchronized(moodCategoryCache) {
            if (moodCategoryCache.isNotEmpty()) return@withContext moodCategoryCache.toList()
        }
        try {
            val body = com.google.gson.JsonObject().apply {
                add("context", JsonParser.parseString("""{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250601.01.00","hl":"en","gl":"IN"}}"""))
                addProperty("browseId", "FEmusic_moods_and_genres")
            }
            val request = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val raw = response.body?.string() ?: return@withContext emptyList()
                val parsed = parseMoodAndGenres(raw)
                if (parsed.isNotEmpty()) {
                    synchronized(moodCategoryCache) {
                        moodCategoryCache.clear()
                        moodCategoryCache.addAll(parsed)
                    }
                }
                parsed
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchCategoryBrowsePage(browseId: String, params: String? = null): CategoryBrowsePage =
        withContext(Dispatchers.IO) {
            val key = "$browseId|${params.orEmpty()}"
            categoryBrowseCache[key]?.let { return@withContext it }
            try {
                val body = com.google.gson.JsonObject().apply {
                    add("context", JsonParser.parseString("""{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250601.01.00","hl":"en","gl":"IN"}}"""))
                    addProperty("browseId", browseId)
                    if (!params.isNullOrBlank()) addProperty("params", params)
                }
                val request = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                    .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext CategoryBrowsePage("", emptyList())
                    val raw = response.body?.string() ?: return@withContext CategoryBrowsePage("", emptyList())
                    val page = parseCategoryBrowsePage(raw)
                    if (page.shelves.isNotEmpty()) {
                        categoryBrowseCache[key] = page
                    }
                    page
                }
            } catch (_: Exception) {
                CategoryBrowsePage("", emptyList())
            }
        }

    suspend fun fetchCategoryPreviewArtwork(browseId: String, params: String? = null): String? {
        val key = "$browseId|${params.orEmpty()}"
        categoryArtCache[key]?.let { return it }
        if (categoryArtMisses.contains(key)) return null
        return categoryArtSemaphore.withPermit {
            categoryArtCache[key]?.let { return@withPermit it }
            val page = fetchCategoryBrowsePage(browseId, params)
            val allItems = page.shelves.asSequence().flatMap { it.items.asSequence() }
            val bestUrl = allItems
                .filter { it.artworkUrl.isNotBlank() }
                .sortedBy {
                    when (it.kind) {
                        BrowseItemKind.ARTIST -> 0
                        BrowseItemKind.PLAYLIST, BrowseItemKind.ALBUM -> 1
                        BrowseItemKind.SONG -> 2
                    }
                }
                .firstOrNull()
                ?.artworkUrl
            if (!bestUrl.isNullOrBlank()) {
                categoryArtCache[key] = bestUrl
            } else if (page.shelves.isNotEmpty()) {
                categoryArtMisses.add(key)
            }
            bestUrl
        }
    }

    internal fun parseMoodAndGenres(jsonString: String): List<MoodGenreCategory> {
        return try {
            val root = JsonParser.parseString(jsonString).asJsonObject
            val sections = root.getAsJsonObject("contents")
                ?.getAsJsonObject("singleColumnBrowseResultsRenderer")
                ?.getAsJsonArray("tabs")
                ?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("tabRenderer")
                ?.getAsJsonObject("content")
                ?.getAsJsonObject("sectionListRenderer")
                ?.getAsJsonArray("contents")
                ?: return emptyList()
            val results = linkedMapOf<String, MoodGenreCategory>()
            fun textOf(obj: com.google.gson.JsonObject?): String {
                val runs = obj?.getAsJsonArray("runs") ?: return obj?.get("simpleText")?.asString.orEmpty()
                return runs.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject?.get("text")?.asString }
                    .joinToString("").replace('\u00A0', ' ').trim()
            }
            for (sectionEl in sections) {
                val gridItems = sectionEl.takeIf { it.isJsonObject }?.asJsonObject
                    ?.getAsJsonObject("gridRenderer")
                    ?.getAsJsonArray("items") ?: continue
                for (itemEl in gridItems) {
                    val btn = itemEl.takeIf { it.isJsonObject }?.asJsonObject
                        ?.getAsJsonObject("musicNavigationButtonRenderer") ?: continue
                    val title = textOf(btn.getAsJsonObject("buttonText"))
                    val endpoint = btn.getAsJsonObject("clickCommand")
                        ?.getAsJsonObject("browseEndpoint") ?: continue
                    val browseId = endpoint.get("browseId")?.asString.orEmpty()
                    val params = endpoint.get("params")?.asString
                    if (title.isBlank() || browseId.isBlank()) continue
                    val rawColor = btn.getAsJsonObject("solid")?.get("leftStripeColor")?.asLong ?: 0xFF315470L
                    val opaqueColor = rawColor or 0xFF000000L
                    val key = "$browseId|${params.orEmpty()}"
                    results.putIfAbsent(key, MoodGenreCategory(title, opaqueColor, browseId, params))
                }
            }
            results.values.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseCategoryBrowsePage(jsonString: String): CategoryBrowsePage {
        return try {
            val root = JsonParser.parseString(jsonString).asJsonObject
            fun textOf(element: com.google.gson.JsonElement?): String {
                if (element == null || !element.isJsonObject) return ""
                val obj = element.asJsonObject
                obj.get("simpleText")?.takeIf { !it.isJsonNull }?.asString?.let {
                    return it.replace('\u00A0', ' ').trim()
                }
                val runs = obj.getAsJsonArray("runs") ?: return ""
                return runs.mapNotNull { run ->
                    run.takeIf { it.isJsonObject }?.asJsonObject
                        ?.get("text")?.takeIf { !it.isJsonNull }?.asString
                }.joinToString("").replace('\u00A0', ' ').trim()
            }
            fun largestThumb(thumbs: com.google.gson.JsonArray?): String {
                val url = runCatching {
                    thumbs?.lastOrNull()?.asJsonObject?.get("url")?.asString.orEmpty()
                }.getOrDefault("")
                return ArtworkQualityOptimizer.optimizeUrl(url)
            }
            fun parseTwoRow(renderer: com.google.gson.JsonObject): BrowseSectionItem? {
                val title = textOf(renderer.get("title"))
                if (title.isBlank()) return null
                val subtitle = textOf(renderer.get("subtitle"))
                val thumb = largestThumb(
                    renderer.getAsJsonObject("thumbnailRenderer")
                        ?.getAsJsonObject("musicThumbnailRenderer")
                        ?.getAsJsonObject("thumbnail")
                        ?.getAsJsonArray("thumbnails")
                )
                val nav = renderer.getAsJsonObject("navigationEndpoint")
                    ?: renderer.getAsJsonObject("title")?.getAsJsonArray("runs")?.firstOrNull()
                        ?.takeIf { it.isJsonObject }?.asJsonObject?.getAsJsonObject("navigationEndpoint")
                val watch = nav?.getAsJsonObject("watchEndpoint")
                val videoId = watch?.get("videoId")?.asString.orEmpty()
                if (videoId.isNotBlank()) {
                    val artist = subtitle.substringBefore(" • ").ifBlank { "YouTube Artist" }
                    val song = OnlineSong(
                        id = videoId,
                        title = title,
                        artist = artist,
                        artworkUrl = thumb,
                        source = AudioSource.YOUTUBE
                    )
                    return BrowseSectionItem(BrowseItemKind.SONG, videoId, title, subtitle, thumb, song = song)
                }
                val browse = nav?.getAsJsonObject("browseEndpoint") ?: return null
                val browseId = browse.get("browseId")?.asString.orEmpty()
                if (browseId.isBlank()) return null
                val pageType = browse.getAsJsonObject("browseEndpointContextSupportedConfigs")
                    ?.getAsJsonObject("browseEndpointContextMusicConfig")
                    ?.get("pageType")?.asString.orEmpty()
                return when {
                    pageType.contains("ARTIST", true) || browseId.startsWith("UC") ->
                        BrowseSectionItem(BrowseItemKind.ARTIST, browseId, title, subtitle, thumb)
                    pageType.contains("ALBUM", true) || browseId.startsWith("MPRE") || browseId.startsWith("OLAK") -> {
                        val pl = OnlinePlaylist("ytmusic:$browseId", title, subtitle, thumb, 0, AudioSource.YOUTUBE)
                        BrowseSectionItem(BrowseItemKind.ALBUM, browseId, title, subtitle, thumb, playlist = pl)
                    }
                    pageType.contains("PLAYLIST", true) || browseId.startsWith("VL") || browseId.startsWith("PL") || browseId.startsWith("RDCLAK") -> {
                        val pl = OnlinePlaylist("ytmusic:$browseId", title, subtitle, thumb, 0, AudioSource.YOUTUBE)
                        BrowseSectionItem(BrowseItemKind.PLAYLIST, browseId, title, subtitle, thumb, playlist = pl)
                    }
                    else -> null
                }
            }
            fun parseResponsive(renderer: com.google.gson.JsonObject): BrowseSectionItem? {
                val flexCols = renderer.getAsJsonArray("flexColumns") ?: return null
                fun colText(index: Int): String = flexCols.get(index)?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.getAsJsonObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.let { textOf(it.get("text")) }.orEmpty()
                val title = if (flexCols.size() > 0) colText(0) else ""
                if (title.isBlank()) return null
                val meta = if (flexCols.size() > 1) colText(1) else ""
                val thumb = largestThumb(
                    renderer.getAsJsonObject("thumbnail")
                        ?.getAsJsonObject("musicThumbnailRenderer")
                        ?.getAsJsonObject("thumbnail")
                        ?.getAsJsonArray("thumbnails")
                )
                val videoId = renderer.getAsJsonObject("playlistItemData")?.get("videoId")?.asString.orEmpty()
                    .ifBlank {
                        renderer.getAsJsonObject("overlay")
                            ?.getAsJsonObject("musicItemThumbnailOverlayRenderer")
                            ?.getAsJsonObject("content")
                            ?.getAsJsonObject("musicPlayButtonRenderer")
                            ?.getAsJsonObject("playNavigationEndpoint")
                            ?.getAsJsonObject("watchEndpoint")
                            ?.get("videoId")?.asString.orEmpty()
                    }
                if (videoId.isNotBlank()) {
                    val parts = meta.split(" • ").map { it.trim() }.filter { it.isNotBlank() }
                    val artist = parts.firstOrNull {
                        !it.equals("Song", true) && !it.equals("Video", true) && !it.contains("views", true)
                    }.orEmpty().ifBlank { "YouTube Artist" }
                    val duration = parts.lastOrNull()?.let {
                        com.aman.auramusic.online.filter.TrendingSongFilter.parseDurationToSeconds(it)
                    } ?: 0L
                    val song = OnlineSong(
                        id = videoId,
                        title = title,
                        artist = artist,
                        artworkUrl = thumb,
                        durationSeconds = duration,
                        source = AudioSource.YOUTUBE
                    )
                    return BrowseSectionItem(BrowseItemKind.SONG, videoId, title, artist, thumb, song = song)
                }
                val browse = renderer.getAsJsonObject("navigationEndpoint")?.getAsJsonObject("browseEndpoint") ?: return null
                val browseId = browse.get("browseId")?.asString.orEmpty()
                if (browseId.isBlank()) return null
                val pageType = browse.getAsJsonObject("browseEndpointContextSupportedConfigs")
                    ?.getAsJsonObject("browseEndpointContextMusicConfig")
                    ?.get("pageType")?.asString.orEmpty()
                return when {
                    pageType.contains("ARTIST", true) || browseId.startsWith("UC") ->
                        BrowseSectionItem(BrowseItemKind.ARTIST, browseId, title, meta, thumb)
                    pageType.contains("ALBUM", true) || browseId.startsWith("MPRE") || browseId.startsWith("OLAK") -> {
                        val pl = OnlinePlaylist("ytmusic:$browseId", title, meta, thumb, 0, AudioSource.YOUTUBE)
                        BrowseSectionItem(BrowseItemKind.ALBUM, browseId, title, meta, thumb, playlist = pl)
                    }
                    pageType.contains("PLAYLIST", true) || browseId.startsWith("VL") || browseId.startsWith("PL") -> {
                        val pl = OnlinePlaylist("ytmusic:$browseId", title, meta, thumb, 0, AudioSource.YOUTUBE)
                        BrowseSectionItem(BrowseItemKind.PLAYLIST, browseId, title, meta, thumb, playlist = pl)
                    }
                    else -> null
                }
            }

            val header = root.getAsJsonObject("header")
            val pageTitle = textOf(header?.getAsJsonObject("musicHeaderRenderer")?.get("title"))
                .ifBlank { textOf(header?.getAsJsonObject("musicVisualHeaderRenderer")?.get("title")) }
                .ifBlank { textOf(header?.getAsJsonObject("musicImmersiveHeaderRenderer")?.get("title")) }

            val sections = root.getAsJsonObject("contents")
                ?.getAsJsonObject("singleColumnBrowseResultsRenderer")
                ?.getAsJsonArray("tabs")
                ?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("tabRenderer")
                ?.getAsJsonObject("content")
                ?.getAsJsonObject("sectionListRenderer")
                ?.getAsJsonArray("contents")
                ?: return CategoryBrowsePage(pageTitle, emptyList())

            val shelves = mutableListOf<BrowseShelf>()
            for (contentEl in sections) {
                if (!contentEl.isJsonObject) continue
                val content = contentEl.asJsonObject
                val grid = content.getAsJsonObject("gridRenderer")
                if (grid != null) {
                    val shelfTitle = textOf(grid.getAsJsonObject("header")?.getAsJsonObject("gridHeaderRenderer")?.get("title"))
                    val items = grid.getAsJsonArray("items")?.mapNotNull { el ->
                        el.takeIf { it.isJsonObject }?.asJsonObject
                            ?.getAsJsonObject("musicTwoRowItemRenderer")?.let(::parseTwoRow)
                    }.orEmpty().distinctBy { it.kind to it.id }
                    if (items.isNotEmpty()) shelves.add(BrowseShelf(shelfTitle, items))
                    continue
                }
                val carousel = content.getAsJsonObject("musicCarouselShelfRenderer")
                if (carousel != null) {
                    val shelfTitle = textOf(carousel.getAsJsonObject("header")?.getAsJsonObject("musicCarouselShelfBasicHeaderRenderer")?.get("title"))
                    val items = carousel.getAsJsonArray("contents")?.mapNotNull { el ->
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                        obj.getAsJsonObject("musicTwoRowItemRenderer")?.let(::parseTwoRow)
                            ?: obj.getAsJsonObject("musicResponsiveListItemRenderer")?.let(::parseResponsive)
                    }.orEmpty().distinctBy { it.kind to it.id }
                    if (items.isNotEmpty()) shelves.add(BrowseShelf(shelfTitle, items))
                    continue
                }
                val listShelf = content.getAsJsonObject("musicShelfRenderer")
                    ?: content.getAsJsonObject("itemSectionRenderer")?.getAsJsonArray("contents")
                        ?.firstOrNull { it.isJsonObject && it.asJsonObject.has("musicShelfRenderer") }
                        ?.asJsonObject?.getAsJsonObject("musicShelfRenderer")
                if (listShelf != null) {
                    val shelfTitle = textOf(listShelf.get("title"))
                    val items = listShelf.getAsJsonArray("contents")?.mapNotNull { el ->
                        el.takeIf { it.isJsonObject }?.asJsonObject
                            ?.getAsJsonObject("musicResponsiveListItemRenderer")?.let(::parseResponsive)
                    }.orEmpty().distinctBy { it.kind to it.id }
                    if (items.isNotEmpty()) shelves.add(BrowseShelf(shelfTitle, items))
                }
            }
            CategoryBrowsePage(pageTitle, shelves)
        } catch (_: Exception) {
            CategoryBrowsePage("", emptyList())
        }
    }

    private companion object {
        const val INSTANCE_COOLDOWN_MS = 5L * 60L * 1000L
    }
}

enum class BrowseItemKind { SONG, ALBUM, PLAYLIST, ARTIST }

data class MoodGenreCategory(
    val title: String,
    val colorArgb: Long,
    val browseId: String,
    val params: String? = null
) {
    val cacheKey: String get() = "$browseId|${params.orEmpty()}"
}

data class BrowseSectionItem(
    val kind: BrowseItemKind,
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String,
    val song: OnlineSong? = null,
    val playlist: OnlinePlaylist? = null
)

data class BrowseShelf(
    val title: String,
    val items: List<BrowseSectionItem>
)

data class CategoryBrowsePage(
    val title: String,
    val shelves: List<BrowseShelf>
)
