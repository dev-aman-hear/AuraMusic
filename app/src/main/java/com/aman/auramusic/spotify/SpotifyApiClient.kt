package com.aman.auramusic.spotify

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class SpotifyPagedResult<T>(
    val items: List<T>,
    val nextUrl: String?,
    val nextCursor: String? = null,
    val total: Int = 0
)

class SpotifyApiClient(
    private val httpClient: OkHttpClient = defaultClient()
) {
    suspend fun exchangeAuthorizationCode(
        clientId: String,
        code: String,
        codeVerifier: String,
        redirectUri: String = SpotifyConfig.REDIRECT_URI,
        nowMs: Long = System.currentTimeMillis()
    ): SpotifyAuthTokens {
        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("redirect_uri", redirectUri)
            .add("code_verifier", codeVerifier)
            .build()
        val request = Request.Builder()
            .url(SpotifyConfig.TOKEN_ENDPOINT)
            .post(form)
            .build()
        val json = executeJson(request, stage = "Authorization")
        return parseTokenResponse(json, existingRefreshToken = "", nowMs = nowMs)
    }

    suspend fun refreshAccessToken(
        clientId: String,
        refreshToken: String,
        nowMs: Long = System.currentTimeMillis()
    ): SpotifyAuthTokens {
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("client_id", clientId)
            .add("refresh_token", refreshToken)
            .build()
        val request = Request.Builder()
            .url(SpotifyConfig.TOKEN_ENDPOINT)
            .post(form)
            .build()
        val json = executeJson(request, stage = "Token refresh")
        return parseTokenResponse(json, existingRefreshToken = refreshToken, nowMs = nowMs)
    }

    suspend fun getCurrentUserProfile(accessToken: String): SpotifyUserProfile {
        val request = authorizedGet("${SpotifyConfig.API_BASE_URL}/me", accessToken)
        return parseProfile(executeJson(request, stage = "Profile"))
    }

    suspend fun getUserPlaylists(
        accessToken: String,
        maxPages: Int = SpotifyConfig.MAX_PLAYLIST_PAGES,
        onPageLoaded: (loadedCount: Int, total: Int) -> Unit = { _, _ -> }
    ): List<SpotifyPlaylist> {
        val seenIds = HashSet<String>()
        val result = mutableListOf<SpotifyPlaylist>()
        var nextUrl: String? = "${SpotifyConfig.API_BASE_URL}/me/playlists?limit=50"
        var pageCount = 0
        while (nextUrl != null && pageCount < maxPages) {
            val page = parsePlaylistsPage(executeJson(authorizedGet(nextUrl, accessToken), stage = "Playlists"))
            page.items.forEach { playlist ->
                if (seenIds.add(playlist.id)) {
                    result.add(playlist)
                }
            }
            pageCount++
            onPageLoaded(result.size, page.total)
            nextUrl = page.nextUrl?.takeIf { isValidSpotifyApiUrl(it) }
        }
        return result
    }

    suspend fun getPlaylistTracks(
        accessToken: String,
        playlistId: String,
        maxPages: Int = SpotifyConfig.MAX_TRACK_PAGES
    ): List<SpotifyTrack> {
        val primaryStart = "${SpotifyConfig.API_BASE_URL}/playlists/$playlistId/items?limit=100"
        val fallbackStart = "${SpotifyConfig.API_BASE_URL}/playlists/$playlistId/tracks?limit=100"
        return try {
            fetchPagedPlaylistTracks(accessToken, primaryStart, maxPages)
        } catch (error: SpotifyApiException) {
            if (error.httpCode == 404 || error.httpCode == 400) {
                fetchPagedPlaylistTracks(accessToken, fallbackStart, maxPages)
            } else {
                throw error
            }
        }
    }

    private suspend fun fetchPagedPlaylistTracks(
        accessToken: String,
        startUrl: String,
        maxPages: Int
    ): List<SpotifyTrack> {
        val seenKeys = HashSet<String>()
        val result = mutableListOf<SpotifyTrack>()
        var nextUrl: String? = startUrl
        var pageCount = 0
        while (nextUrl != null && pageCount < maxPages) {
            val page = parsePlaylistItemsPage(executeJson(authorizedGet(nextUrl, accessToken), stage = "Playlist tracks"))
            page.items.forEach { track ->
                if (seenKeys.add(track.dedupeKey)) {
                    result.add(track)
                }
            }
            pageCount++
            nextUrl = page.nextUrl?.takeIf { isValidSpotifyApiUrl(it) }
        }
        return result
    }

    suspend fun getLikedSongs(
        accessToken: String,
        maxPages: Int = SpotifyConfig.MAX_TRACK_PAGES,
        onPageLoaded: (loadedCount: Int, total: Int) -> Unit = { _, _ -> }
    ): List<SpotifyTrack> {
        val seenKeys = HashSet<String>()
        val result = mutableListOf<SpotifyTrack>()
        var nextUrl: String? = "${SpotifyConfig.API_BASE_URL}/me/tracks?limit=50"
        var pageCount = 0
        while (nextUrl != null && pageCount < maxPages) {
            val page = parseSavedTracksPage(executeJson(authorizedGet(nextUrl, accessToken), stage = "Liked songs"))
            page.items.forEach { track ->
                if (seenKeys.add(track.dedupeKey)) {
                    result.add(track)
                }
            }
            pageCount++
            onPageLoaded(result.size, page.total)
            nextUrl = page.nextUrl?.takeIf { isValidSpotifyApiUrl(it) }
        }
        return result
    }

    suspend fun getFollowedArtists(
        accessToken: String,
        maxPages: Int = SpotifyConfig.MAX_ARTIST_PAGES,
        onPageLoaded: (loadedCount: Int, total: Int) -> Unit = { _, _ -> }
    ): List<SpotifyArtist> {
        val seenIds = HashSet<String>()
        val result = mutableListOf<SpotifyArtist>()
        var afterCursor: String? = null
        var pageCount = 0
        do {
            val url = buildString {
                append("${SpotifyConfig.API_BASE_URL}/me/following?type=artist&limit=50")
                if (!afterCursor.isNullOrBlank()) {
                    append("&after=")
                    append(afterCursor)
                }
            }
            val page = parseFollowedArtistsPage(executeJson(authorizedGet(url, accessToken), stage = "Followed artists"))
            page.items.forEach { artist ->
                if (seenIds.add(artist.id)) {
                    result.add(artist)
                }
            }
            pageCount++
            onPageLoaded(result.size, page.total)
            afterCursor = page.nextCursor?.takeIf { it.isNotBlank() && it != afterCursor }
        } while (afterCursor != null && pageCount < maxPages)
        return result
    }

    suspend fun getRecentlyPlayed(accessToken: String): List<SpotifyTrack> {
        val url = "${SpotifyConfig.API_BASE_URL}/me/player/recently-played?limit=50"
        val json = executeJson(authorizedGet(url, accessToken), stage = "Recently played")
        return parseRecentlyPlayed(json)
    }

    private fun authorizedGet(url: String, accessToken: String): Request =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

    private suspend fun executeJson(request: Request, stage: String): JSONObject {
        var attempt = 0
        while (true) {
            val responsePair = try {
                withContext(Dispatchers.IO) {
                    httpClient.newCall(request).execute().use { response ->
                        val code = response.code
                        val retryAfter = response.header("Retry-After")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                        val bodyText = response.body?.string().orEmpty()
                        Triple(code, retryAfter, bodyText)
                    }
                }
            } catch (_: IOException) {
                throw SpotifyApiException(
                    httpCode = 0,
                    message = "$stage could not reach Spotify. Check your internet connection.",
                    isNetworkError = true
                )
            }

            val (code, retryAfter, bodyText) = responsePair
            if (code in 200..299) {
                return if (bodyText.isBlank()) JSONObject() else runCatching { JSONObject(bodyText) }.getOrElse {
                    throw SpotifyApiException(code, "$stage returned an unreadable response from Spotify.")
                }
            }
            if (code == 429 && attempt < SpotifyConfig.MAX_RATE_LIMIT_RETRIES) {
                val waitSec = retryAfter.coerceIn(1L, SpotifyConfig.MAX_RETRY_AFTER_SECONDS)
                delay(waitSec * 1000L)
                attempt++
                continue
            }
            val apiErrorMessage = extractErrorMessage(bodyText)
            val message = when (code) {
                401 -> "Your Spotify session expired. Reconnect or try syncing again."
                403 -> apiErrorMessage.ifBlank {
                    "Spotify denied $stage access (403). Check your app scopes or Spotify Developer Dashboard user access list."
                }
                429 -> "Spotify is rate limiting requests. Try again in ${retryAfter.coerceAtLeast(5L)} seconds."
                else -> apiErrorMessage.ifBlank { "$stage failed (HTTP $code). Please try again." }
            }
            throw SpotifyApiException(httpCode = code, message = message, retryAfterSeconds = retryAfter)
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        fun isValidSpotifyApiUrl(url: String): Boolean =
            url.startsWith("${SpotifyConfig.API_BASE_URL}/")

        private fun extractErrorMessage(bodyText: String): String {
            if (bodyText.isBlank()) return ""
            return runCatching {
                val json = JSONObject(bodyText)
                val nested = json.optJSONObject("error")
                when {
                    nested != null -> nested.optString("message").trim()
                    else -> json.optString("error_description").ifBlank { json.optString("error") }.trim()
                }
            }.getOrDefault("")
        }

        private fun bestImageUrl(images: JSONArray?): String {
            if (images == null || images.length() == 0) return ""
            for (i in 0 until images.length()) {
                val url = images.optJSONObject(i)?.optString("url").orEmpty().trim()
                if (url.startsWith("https://")) return url
            }
            return ""
        }

        internal fun parseTokenResponse(
            json: JSONObject,
            existingRefreshToken: String,
            nowMs: Long = System.currentTimeMillis()
        ): SpotifyAuthTokens {
            val access = json.optString("access_token").trim()
            if (access.isBlank()) {
                throw SpotifyApiException(0, "Spotify authorization was incomplete.")
            }
            val refresh = json.optString("refresh_token").trim().ifBlank { existingRefreshToken }
            if (refresh.isBlank()) {
                throw SpotifyApiException(0, "Spotify did not provide a renewable session. Sign in again.")
            }
            val expiresInSeconds = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
            val scope = json.optString("scope").trim()
            return SpotifyAuthTokens(
                accessToken = access,
                refreshToken = refresh,
                expiresAtMs = nowMs + expiresInSeconds * 1000L,
                scope = scope
            )
        }

        internal fun parseProfile(json: JSONObject): SpotifyUserProfile {
            val id = json.optString("id").trim()
            val rawDisplay = json.optString("display_name").trim()
            val displayName = if (rawDisplay.isBlank() || rawDisplay == "null") id else rawDisplay
            val product = json.optString("product").trim().takeUnless { it == "null" }.orEmpty()
            val country = json.optString("country").trim().takeUnless { it == "null" }.orEmpty()
            val uri = json.optString("uri").trim()
            return SpotifyUserProfile(
                id = id,
                displayName = displayName.ifBlank { "Spotify User" },
                imageUrl = bestImageUrl(json.optJSONArray("images")),
                product = product,
                country = country,
                uri = uri
            )
        }

        internal fun parsePlaylistsPage(json: JSONObject): SpotifyPagedResult<SpotifyPlaylist> {
            val items = json.optJSONArray("items") ?: JSONArray()
            val playlists = mutableListOf<SpotifyPlaylist>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (id.isBlank() || name.isBlank()) continue
                val owner = obj.optJSONObject("owner")?.optString("display_name").orEmpty().trim()
                    .takeUnless { it == "null" }.orEmpty()
                val tracksObj = obj.optJSONObject("tracks") ?: obj.optJSONObject("items")
                val trackCount = tracksObj?.optInt("total", 0)?.coerceAtLeast(0) ?: 0
                val externalUrl = obj.optJSONObject("external_urls")?.optString("spotify").orEmpty().trim()
                playlists.add(
                    SpotifyPlaylist(
                        id = id,
                        uri = obj.optString("uri").trim(),
                        name = name,
                        description = obj.optString("description").trim().takeUnless { it == "null" }.orEmpty(),
                        imageUrl = bestImageUrl(obj.optJSONArray("images")),
                        ownerName = owner,
                        ownerId = obj.optJSONObject("owner")?.optString("id").orEmpty(),
                        trackCount = trackCount,
                        isPublic = obj.optBoolean("public", false),
                        externalUrl = externalUrl,
                        snapshotId = obj.optString("snapshot_id").trim()
                    )
                )
            }
            val nextUrl = json.optString("next").trim().takeUnless { it.isBlank() || it == "null" }
            return SpotifyPagedResult(
                items = playlists,
                nextUrl = nextUrl,
                total = json.optInt("total", playlists.size).coerceAtLeast(0)
            )
        }

        internal fun parseTrackObject(obj: JSONObject?, isLocalHint: Boolean = false): SpotifyTrack? {
            if (obj == null) return null
            val type = obj.optString("type").lowercase()
            if (type.isNotBlank() && type != "track") return null
            val name = obj.optString("name").trim()
            if (name.isBlank()) return null
            val id = obj.optString("id").trim().takeUnless { it == "null" }.orEmpty()
            val uri = obj.optString("uri").trim()
            val artistsArr = obj.optJSONArray("artists") ?: JSONArray()
            val artists = (0 until artistsArr.length()).mapNotNull { idx ->
                artistsArr.optJSONObject(idx)?.optString("name")?.trim()?.takeIf { it.isNotBlank() }
            }
            val albumObj = obj.optJSONObject("album")
            val albumName = albumObj?.optString("name").orEmpty().trim()
            val imageUrl = bestImageUrl(albumObj?.optJSONArray("images"))
            val isLocal = isLocalHint || obj.optBoolean("is_local", false)
            val isPlayable = if (obj.has("is_playable") && !obj.isNull("is_playable")) {
                obj.optBoolean("is_playable", true)
            } else {
                !isLocal
            }
            val externalUrl = obj.optJSONObject("external_urls")?.optString("spotify").orEmpty().trim()
            return SpotifyTrack(
                id = id,
                uri = uri,
                name = name,
                artistNames = artists,
                albumName = albumName,
                imageUrl = imageUrl,
                durationMs = obj.optLong("duration_ms", 0L).coerceAtLeast(0L),
                isLocal = isLocal,
                isPlayable = isPlayable,
                externalUrl = externalUrl
            )
        }

        internal fun parsePlaylistItemsPage(json: JSONObject): SpotifyPagedResult<SpotifyTrack> {
            val items = json.optJSONArray("items") ?: JSONArray()
            val tracks = mutableListOf<SpotifyTrack>()
            for (i in 0 until items.length()) {
                val entry = items.optJSONObject(i) ?: continue
                val isLocal = entry.optBoolean("is_local", false)
                val trackObj = entry.optJSONObject("item") ?: entry.optJSONObject("track")
                val parsed = parseTrackObject(trackObj, isLocalHint = isLocal) ?: continue
                tracks.add(parsed)
            }
            val nextUrl = json.optString("next").trim().takeUnless { it.isBlank() || it == "null" }
            return SpotifyPagedResult(
                items = tracks,
                nextUrl = nextUrl,
                total = json.optInt("total", tracks.size).coerceAtLeast(0)
            )
        }

        internal fun parseSavedTracksPage(json: JSONObject): SpotifyPagedResult<SpotifyTrack> {
            val items = json.optJSONArray("items") ?: JSONArray()
            val tracks = mutableListOf<SpotifyTrack>()
            for (i in 0 until items.length()) {
                val entry = items.optJSONObject(i) ?: continue
                val parsed = parseTrackObject(entry.optJSONObject("track")) ?: continue
                tracks.add(parsed)
            }
            val nextUrl = json.optString("next").trim().takeUnless { it.isBlank() || it == "null" }
            return SpotifyPagedResult(
                items = tracks,
                nextUrl = nextUrl,
                total = json.optInt("total", tracks.size).coerceAtLeast(0)
            )
        }

        internal fun parseFollowedArtistsPage(json: JSONObject): SpotifyPagedResult<SpotifyArtist> {
            val container = json.optJSONObject("artists") ?: return SpotifyPagedResult(emptyList(), null)
            val items = container.optJSONArray("items") ?: JSONArray()
            val artists = mutableListOf<SpotifyArtist>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (id.isBlank() || name.isBlank()) continue
                val genresArr = obj.optJSONArray("genres") ?: JSONArray()
                val genres = (0 until genresArr.length()).mapNotNull { idx ->
                    genresArr.optString(idx).trim().takeIf { it.isNotBlank() }
                }
                val followers = obj.optJSONObject("followers")?.optInt("total", 0)?.coerceAtLeast(0) ?: 0
                val externalUrl = obj.optJSONObject("external_urls")?.optString("spotify").orEmpty().trim()
                artists.add(
                    SpotifyArtist(
                        id = id,
                        uri = obj.optString("uri").trim(),
                        name = name,
                        imageUrl = bestImageUrl(obj.optJSONArray("images")),
                        genres = genres,
                        followers = followers,
                        externalUrl = externalUrl
                    )
                )
            }
            val after = container.optJSONObject("cursors")?.optString("after")?.trim()
                ?.takeUnless { it.isBlank() || it == "null" }
            val nextUrl = container.optString("next").trim().takeUnless { it.isBlank() || it == "null" }
            return SpotifyPagedResult(
                items = artists,
                nextUrl = nextUrl,
                nextCursor = after,
                total = container.optInt("total", artists.size).coerceAtLeast(0)
            )
        }

        internal fun parseRecentlyPlayed(json: JSONObject): List<SpotifyTrack> {
            val items = json.optJSONArray("items") ?: JSONArray()
            val seen = HashSet<String>()
            val result = mutableListOf<SpotifyTrack>()
            for (i in 0 until items.length()) {
                val entry = items.optJSONObject(i) ?: continue
                val parsed = parseTrackObject(entry.optJSONObject("track")) ?: continue
                if (seen.add(parsed.dedupeKey)) {
                    result.add(parsed)
                }
            }
            return result
        }
    }
}
