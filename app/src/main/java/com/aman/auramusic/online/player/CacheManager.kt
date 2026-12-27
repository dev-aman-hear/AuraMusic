package com.aman.auramusic.online.player

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Media cache manager implementing chunk-based stream caching using ExoPlayer's SimpleCache.
 * Follows patterns from InnerTune and ViMusic to cache songs automatically during playback.
 * Provides cache statistics, cache clearing, and preloading of upcoming tracks.
 */
@OptIn(UnstableApi::class)
object CacheManager {
    private const val MIN_CACHE_SIZE_BYTES = 64L * 1024L * 1024L
    private const val MAX_CACHE_SIZE_BYTES = 384L * 1024L * 1024L
    private const val LOW_RAM_CAP_BYTES = 160L * 1024L * 1024L
    private const val DEFAULT_PRELOAD_USER_AGENT = "AuraMusic/1.1 (Android)"
    private var simpleCache: SimpleCache? = null
    private val fallbackPreloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun computeAdaptiveMaxCacheBytes(context: Context, cacheDir: File): Long {
        val usableBytes = runCatching {
            val target = if (cacheDir.exists()) cacheDir else context.cacheDir
            StatFs(target.absolutePath).availableBytes
        }.getOrDefault(MAX_CACHE_SIZE_BYTES * 8L)
        val rawCap = (usableBytes / 8L).coerceIn(MIN_CACHE_SIZE_BYTES, MAX_CACHE_SIZE_BYTES)
        val isLowRam = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true
        }.getOrDefault(false)
        val limit = context.getSharedPreferences("aura_download_storage",Context.MODE_PRIVATE).getInt("cacheMb",0)
        val cap = if (limit in listOf(64,128,256,384)) minOf(rawCap,limit * 1024L * 1024L) else rawCap
        return if (isLowRam) cap.coerceAtMost(LOW_RAM_CAP_BYTES) else cap
    }

    @Synchronized
    fun getCache(context: Context): SimpleCache {
        if (simpleCache == null) {
            val cacheDir = File(context.cacheDir, "online_audio_cache")
            val maxBytes = computeAdaptiveMaxCacheBytes(context, cacheDir)
            val evictor = LeastRecentlyUsedCacheEvictor(maxBytes)
            val databaseProvider = StandaloneDatabaseProvider(context)
            simpleCache = try {
                SimpleCache(cacheDir, evictor, databaseProvider)
            } catch (e: Exception) {
                Log.w("CacheManager", "Recovering corrupted audio cache", e)
                runCatching { cacheDir.deleteRecursively() }
                cacheDir.mkdirs()
                SimpleCache(cacheDir, evictor, databaseProvider)
            }
        }
        return simpleCache!!
    }

    fun buildCacheDataSourceFactory(
        context: Context,
        httpDataSourceFactory: DataSource.Factory
    ): DataSource.Factory {
        return try {
            val cache = getCache(context)
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(httpDataSourceFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } catch (e: Exception) {
            httpDataSourceFactory
        }
    }

    fun getCacheUsageBytes(context: Context): Long {
        return try {
            val cache = getCache(context)
            cache.cacheSpace
        } catch (_: Exception) {
            val cacheDir = File(context.cacheDir, "online_audio_cache")
            if (cacheDir.exists()) {
                cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            } else 0L
        }
    }

    fun getFormattedCacheUsage(context: Context): String {
        val bytes = getCacheUsageBytes(context)
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb < 1.0) {
            "%.1f KB".format(bytes / 1024.0)
        } else if (mb < 1024.0) {
            "%.1f MB".format(mb)
        } else {
            "%.2f GB".format(mb / 1024.0)
        }
    }

    data class CachedAudioEntry(
        val key: String,
        val sizeBytes: Long,
        val lastModifiedMs: Long
    )

    fun getCachedEntries(context: Context): List<CachedAudioEntry> = try {
        val cache = getCache(context)
        cache.keys.map { key ->
            val spans = runCatching { cache.getCachedSpans(key) }.getOrDefault(emptySet())
            val size = spans.sumOf { it.length.coerceAtLeast(0L) }
            val updated = spans.maxOfOrNull { it.lastTouchTimestamp } ?: 0L
            CachedAudioEntry(key = key, sizeBytes = size, lastModifiedMs = updated)
        }.sortedByDescending { it.lastModifiedMs }
    } catch (_: Exception) {
        emptyList()
    }

    @Synchronized
    fun removeCacheKey(context: Context, key: String) {
        runCatching { getCache(context).removeResource(key) }
    }

    @Synchronized
    fun clearCache(context: Context) {
        try {
            val cache = getCache(context)
            val keys = cache.keys.toList()
            for (key in keys) {
                runCatching { cache.removeResource(key) }
            }
        } catch (e: Exception) {
            Log.e("CacheManager", "Error clearing cache keys", e)
            val cacheDir = File(context.cacheDir, "online_audio_cache")
            if (cacheDir.exists()) {
                runCatching { cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
            }
        }
    }

    /**
     * Safely preloads the introductory chunk (~1MB) of the upcoming online track
     * so sequential track advancement starts with zero buffering latency.
     * Returns the active Coroutine Job for lifecycle cancellation when queue shifts.
     */
    fun preloadUpcomingTrack(
        context: Context,
        song: OnlineSong,
        scope: CoroutineScope = fallbackPreloadScope,
        userAgent: String = DEFAULT_PRELOAD_USER_AGENT
    ): kotlinx.coroutines.Job? {
        val streamUrl = song.streamUrl
        if (streamUrl.isBlank() || !streamUrl.startsWith("http")) return null

        return scope.launch(Dispatchers.IO) {
            var cacheDataSource: CacheDataSource? = null
            try {
                val cache = getCache(context)
                val uri = android.net.Uri.parse(streamUrl)
                val dataSpec = DataSpec.Builder()
                    .setUri(uri)
                    .setLength(1024L * 1024L) // 1MB initial pre-buffer
                    .build()
                val upstream = DefaultHttpDataSource.Factory()
                    .setUserAgent(userAgent)
                    .setAllowCrossProtocolRedirects(true)
                    .createDataSource()
                cacheDataSource = CacheDataSource(cache, upstream)
                val buffer = ByteArray(32 * 1024)
                cacheDataSource.open(dataSpec)
                var totalRead = 0
                while (isActive && totalRead < 1024 * 1024) {
                    val read = cacheDataSource.read(buffer, 0, buffer.size)
                    if (read <= 0) break
                    totalRead += read
                }
                Log.d("CacheManager", "Successfully preloaded $totalRead bytes for upcoming track: ${song.title}")
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    Log.w("CacheManager", "Safe preload skipped/failed for ${song.title}: ${e.message}")
                }
            } finally {
                runCatching { cacheDataSource?.close() }
            }
        }
    }
}
