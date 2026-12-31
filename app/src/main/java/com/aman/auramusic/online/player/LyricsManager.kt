package com.aman.auramusic.online.player

import android.content.Context
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.online.lyrics.network.LrclibService
import com.aman.auramusic.online.lyrics.parser.LrcParser
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.util.BoundedCache
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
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
        val expiresAtMs: Long,
        val isCustom: Boolean = false
    )

    private val cacheLock = Any()
    private var lyricsCache = BoundedCache<String, CachedLyrics>(MEMORY_CACHE_CAPACITY)
    private var cacheGeneration = 0L

    suspend fun getOrFetchLyrics(song: OnlineSong): SongLyrics = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(song)
        val now = System.currentTimeMillis()
        val hasInline = hasSongInlineLyrics(song)
        val customOnDisk = !hasInline && LocalLyricsLoader.hasCustomLyrics(context, cacheKey)

        val (startGeneration, cachedEntry) = synchronized(cacheLock) {
            val entry = lyricsCache[cacheKey]
            val fresh = if (entry != null && now >= entry.expiresAtMs) {
                lyricsCache.remove(cacheKey)
                null
            } else {
                entry
            }
            cacheGeneration to fresh
        }

        if (cachedEntry != null && (cachedEntry.isCustom == customOnDisk || hasInline)) {
            return@withContext cachedEntry.lyrics
        }

        LocalLyricsLoader.loadLocalLyrics(context, song, cacheKey)?.let { local ->
            synchronized(cacheLock) {
                if (cacheGeneration == startGeneration) {
                    lyricsCache[cacheKey] = CachedLyrics(
                        lyrics = local,
                        expiresAtMs = now + POSITIVE_CACHE_TTL_MS,
                        isCustom = customOnDisk
                    )
                }
            }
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
        val stored = synchronized(cacheLock) {
            if (cacheGeneration == startGeneration) {
                lyricsCache[cacheKey] = CachedLyrics(fetched, now + ttl, isCustom = false)
                true
            } else {
                false
            }
        }
        if (stored && !fetched.isEmpty) {
            LocalLyricsLoader.saveToDiskCache(context, cacheKey, fetched)
        }
        fetched
    }

    suspend fun getLocalLyrics(song: OnlineSong): SongLyrics? = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(song)
        val now = System.currentTimeMillis()
        val hasInline = hasSongInlineLyrics(song)
        val customOnDisk = !hasInline && LocalLyricsLoader.hasCustomLyrics(context, cacheKey)

        val (startGeneration, cachedEntry) = synchronized(cacheLock) {
            val entry = lyricsCache[cacheKey]
            val fresh = if (entry != null && now >= entry.expiresAtMs) {
                lyricsCache.remove(cacheKey)
                null
            } else {
                entry
            }
            cacheGeneration to fresh
        }

        if (cachedEntry != null && !cachedEntry.lyrics.isEmpty && (cachedEntry.isCustom == customOnDisk || hasInline)) {
            return@withContext cachedEntry.lyrics
        }

        val local = LocalLyricsLoader.loadLocalLyrics(context, song, cacheKey) ?: return@withContext null
        synchronized(cacheLock) {
            if (cacheGeneration == startGeneration) {
                lyricsCache[cacheKey] = CachedLyrics(
                    lyrics = local,
                    expiresAtMs = now + POSITIVE_CACHE_TTL_MS,
                    isCustom = customOnDisk
                )
            }
        }
        local
    }

    fun getCachedLyrics(song: OnlineSong): SongLyrics? {
        val key = buildCacheKey(song)
        synchronized(cacheLock) {
            val entry = lyricsCache[key] ?: return null
            if (System.currentTimeMillis() >= entry.expiresAtMs) {
                lyricsCache.remove(key)
                return null
            }
            return entry.lyrics
        }
    }

    fun invalidateSong(song: OnlineSong) {
        val key = buildCacheKey(song)
        synchronized(cacheLock) {
            cacheGeneration++
            lyricsCache.remove(key)
        }
    }

    fun clearCache(): Long {
        synchronized(cacheLock) {
            cacheGeneration++
            lyricsCache = BoundedCache(MEMORY_CACHE_CAPACITY)
        }
        return LocalLyricsLoader.clearDiskCache(context)
    }

    fun cacheStats(): LyricsCacheStats = LocalLyricsLoader.cacheStats(context)

    fun importLocalLyrics(song: OnlineSong, rawText: String): SongLyrics? {
        val cacheKey = buildCacheKey(song)
        val imported = LocalLyricsLoader.importCustomLyrics(context, cacheKey, rawText) ?: return null
        val resolved = imported.copy(
            trackName = imported.trackName.ifBlank { song.title },
            artistName = imported.artistName.ifBlank { song.artist },
            durationSeconds = if (imported.durationSeconds > 0L) imported.durationSeconds else song.durationSeconds
        )
        synchronized(cacheLock) {
            cacheGeneration++
            lyricsCache[cacheKey] = CachedLyrics(
                lyrics = resolved,
                expiresAtMs = System.currentTimeMillis() + POSITIVE_CACHE_TTL_MS,
                isCustom = true
            )
        }
        return resolved
    }

    fun hasLocalLyrics(song: OnlineSong): Boolean =
        LocalLyricsLoader.hasCustomLyrics(context, buildCacheKey(song))

    fun removeLocalLyrics(song: OnlineSong): Boolean {
        val removed = LocalLyricsLoader.removeCustomLyrics(context, buildCacheKey(song))
        invalidateSong(song)
        return removed
    }

    fun getOffsetMs(song: OnlineSong): Long =
        LyricsSyncStore.getOffsetMs(context, buildCacheKey(song))

    fun setOffsetMs(song: OnlineSong, offsetMs: Long): Long =
        LyricsSyncStore.setOffsetMs(context, buildCacheKey(song), offsetMs)

    internal fun buildCacheKey(song: OnlineSong): String {
        val durationBucket = if (song.durationSeconds > 0L) (song.durationSeconds / 2L) * 2L else 0L
        return "${song.title.trim().lowercase()}::${song.artist.trim().lowercase()}::$durationBucket"
    }

    private fun hasSongInlineLyrics(song: OnlineSong): Boolean =
        song.syncedLyrics?.isEmpty == false || !song.lyrics.isNullOrBlank()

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

            val parsed = LrcParser.parse(
                lrcContent = rawLrc,
                trackName = song.title,
                artistName = song.artist,
                durationSeconds = song.durationSeconds
            )
            if (parsed.isSynced) {
                parsed
            } else {
                val plain = rawLrc.lines()
                    .map { it.replace(LRC_TIME_REGEX, "").trim() }
                    .filter { it.isNotBlank() && !it.matches(METADATA_TAG_REGEX) }
                    .joinToString("\n")
                if (plain.isBlank()) return@runCatching null
                SongLyrics(
                    trackName = song.title,
                    artistName = song.artist,
                    durationSeconds = song.durationSeconds,
                    isSynced = false,
                    plainLyrics = plain
                )
            }
        }.getOrNull()
    }

    private companion object {
        val LRC_TIME_REGEX = Regex("\\[(\\d{1,3}):([0-5]\\d)(?:\\.(\\d{1,3}))?]")
        val METADATA_TAG_REGEX = Regex("\\[[a-zA-Z]{2,}:.*]")
        const val MEMORY_CACHE_CAPACITY = 48
        const val POSITIVE_CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        const val NEGATIVE_CACHE_TTL_MS = 15L * 60L * 1000L
    }
}
