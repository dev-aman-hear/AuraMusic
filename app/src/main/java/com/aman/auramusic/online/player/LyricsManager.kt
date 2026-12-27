package com.aman.auramusic.online.player

import android.content.Context
import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.online.lyrics.network.LrclibService
import com.aman.auramusic.online.model.OnlineSong
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Coordinates fetching, caching, and state synchronization for synchronized lyrics.
 */
class LyricsManager(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build(),
    private val lrclibService: LrclibService = LrclibService(httpClient),
    private val context: Context? = null
) {
    private data class CachedLyrics(
        val lyrics: SongLyrics,
        val expiresAtMs: Long
    )

    private val lyricsCache = ConcurrentHashMap<String, CachedLyrics>()

    suspend fun getOrFetchLyrics(song: OnlineSong): SongLyrics = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(song)
        val now = System.currentTimeMillis()
        lyricsCache[cacheKey]?.let { entry ->
            if (now < entry.expiresAtMs) return@withContext entry.lyrics
            lyricsCache.remove(cacheKey)
        }
        LocalLyricsLoader.loadLocalLyrics(context, song, cacheKey)?.let { local ->
            lyricsCache[cacheKey] = CachedLyrics(local, now + POSITIVE_CACHE_TTL_MS)
            return@withContext local
        }

        val primary = lrclibService.getLyrics(
            title = song.title,
            artist = song.artist,
            durationSeconds = song.durationSeconds
        )
        val fetched = if (!primary.isEmpty) {
            primary
        } else {
            fetchNetEaseFallback(song) ?: primary
        }

        val ttl = if (!fetched.isEmpty) POSITIVE_CACHE_TTL_MS else NEGATIVE_CACHE_TTL_MS
        lyricsCache[cacheKey] = CachedLyrics(fetched, now + ttl)
        if (!fetched.isEmpty) {
            LocalLyricsLoader.saveToDiskCache(context, cacheKey, fetched)
        }
        fetched
    }

    suspend fun getLocalLyrics(song: OnlineSong): SongLyrics? = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(song)
        val now = System.currentTimeMillis()
        lyricsCache[cacheKey]?.let { entry ->
            if (now < entry.expiresAtMs && !entry.lyrics.isEmpty) return@withContext entry.lyrics
        }
        val local = LocalLyricsLoader.loadLocalLyrics(context, song, cacheKey) ?: return@withContext null
        lyricsCache[cacheKey] = CachedLyrics(local, now + POSITIVE_CACHE_TTL_MS)
        local
    }

    fun getCachedLyrics(song: OnlineSong): SongLyrics? {
        val key = buildCacheKey(song)
        val entry = lyricsCache[key] ?: return null
        if (System.currentTimeMillis() >= entry.expiresAtMs) {
            lyricsCache.remove(key)
            return null
        }
        return entry.lyrics
    }

    internal fun buildCacheKey(song: OnlineSong): String {
        val durationBucket = if (song.durationSeconds > 0L) (song.durationSeconds / 2L) * 2L else 0L
        return "${song.title.trim().lowercase()}::${song.artist.trim().lowercase()}::$durationBucket"
    }

    private fun fetchNetEaseFallback(song: OnlineSong): SongLyrics? {
        return runCatching {
            val query = URLEncoder.encode("${song.title} ${song.artist}".trim(), "UTF-8")
            val searchReq = Request.Builder()
                .url("https://music.163.com/api/search/get/web?csrf_token=&type=1&limit=3&s=$query")
                .header("User-Agent", "Mozilla/5.0")
                .header("Referer", "https://music.163.com/")
                .build()
            val songId = httpClient.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                val songs = JsonParser.parseString(body).asJsonObject
                    ?.getAsJsonObject("result")
                    ?.getAsJsonArray("songs")
                    ?: return@runCatching null
                songs.firstOrNull()?.asJsonObject?.get("id")?.asLong
            } ?: return@runCatching null

            val lyricReq = Request.Builder()
                .url("https://music.163.com/api/song/lyric?id=$songId&lv=1&tv=-1")
                .header("User-Agent", "Mozilla/5.0")
                .header("Referer", "https://music.163.com/")
                .build()
            val rawLrc = httpClient.newCall(lyricReq).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                JsonParser.parseString(body).asJsonObject
                    ?.getAsJsonObject("lrc")
                    ?.get("lyric")?.asString
            }?.takeIf { it.isNotBlank() } ?: return@runCatching null

            val lines = parseLrcLines(rawLrc)
            if (lines.isEmpty()) {
                val plain = rawLrc.lines()
                    .map { it.replace(LRC_TIME_REGEX, "").trim() }
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                if (plain.isBlank()) return@runCatching null
                SongLyrics(
                    trackName = song.title,
                    artistName = song.artist,
                    durationSeconds = song.durationSeconds,
                    isSynced = false,
                    plainLyrics = plain
                )
            } else {
                SongLyrics(
                    trackName = song.title,
                    artistName = song.artist,
                    durationSeconds = song.durationSeconds,
                    lines = lines,
                    isSynced = true
                )
            }
        }.getOrNull()
    }

    private fun parseLrcLines(lrc: String): List<LyricsLine> {
        val result = mutableListOf<LyricsLine>()
        for (rawLine in lrc.lines()) {
            val match = LRC_TIME_REGEX.find(rawLine) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: continue
            val sec = match.groupValues[2].toLongOrNull() ?: continue
            val frac = match.groupValues.getOrNull(3).orEmpty()
            val ms = when (frac.length) {
                0 -> 0L
                1 -> (frac.toLongOrNull() ?: 0L) * 100L
                2 -> (frac.toLongOrNull() ?: 0L) * 10L
                else -> frac.take(3).toLongOrNull() ?: 0L
            }
            val startMs = min * 60_000L + sec * 1_000L + ms
            val text = rawLine.replace(LRC_TIME_REGEX, "").trim()
            if (text.isNotBlank()) {
                result.add(LyricsLine(lineText = text, startMs = startMs))
            }
        }
        return result.sortedBy { it.startMs }
    }

    private companion object {
        val LRC_TIME_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]")
        const val POSITIVE_CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        const val NEGATIVE_CACHE_TTL_MS = 15L * 60L * 1000L
    }
}
