package com.aman.auramusic.online.cache

import android.content.Context
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

object AuraFeedSnapshotCache {
    private val gson = Gson()
    private const val DIR_NAME = "feed_snapshots"
    private val FRESH_TTL_MS = TimeUnit.MINUTES.toMillis(30)
    private val MAX_STALE_MS = TimeUnit.DAYS.toMillis(7)

    const val BUCKET_HOME_TRENDING = "home_trending"
    const val BUCKET_HOME_NEW_ALBUMS = "home_new_albums"
    const val BUCKET_HOME_TOP_YEAR = "home_top_year"
    const val BUCKET_HOME_BEST_NEW = "home_best_new"
    const val BUCKET_HOME_NEW_THIS_WEEK = "home_new_this_week"
    const val BUCKET_HOME_RECENT_RELEASES = "home_recent_releases"
    const val BUCKET_HOME_EVERYONE = "home_everyone_listening"
    const val BUCKET_HOME_SHAADI = "home_shaadi_season"
    const val BUCKET_HOME_UPDATED_PLAYLISTS = "home_updated_playlists"
    const val BUCKET_NEW_FEATURED = "new_featured"
    const val BUCKET_NEW_LATEST = "new_latest"
    const val BUCKET_NEW_VIDEOS = "new_videos"
    const val BUCKET_EXPLORE_SAMPLES = "explore_samples"
    const val BUCKET_EXPLORE_PODCASTS = "explore_podcasts"
    const val BUCKET_EXPLORE_FRESH_CURRENTS = "explore_fresh_currents"

    private data class SongSnapshot(
        val savedAtMs: Long,
        val songs: List<OnlineSong>
    )

    private data class PlaylistSnapshot(
        val savedAtMs: Long,
        val playlists: List<OnlinePlaylist>
    )

    private data class ArtistSnapshotEntry(
        val name: String,
        val imageUrl: String?
    )

    private data class ArtistSnapshot(
        val savedAtMs: Long,
        val artists: List<ArtistSnapshotEntry>
    )

    private fun snapshotFile(context: Context, key: String): File {
        val safe = key.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$safe.json")
    }

    suspend fun loadSongs(context: Context, bucket: String): List<OnlineSong> = withContext(Dispatchers.IO) {
        val file = snapshotFile(context, bucket)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val type = object : TypeToken<SongSnapshot>() {}.type
            val snap: SongSnapshot = gson.fromJson(file.readText(), type) ?: return@withContext emptyList()
            val age = System.currentTimeMillis() - snap.savedAtMs
            if (age > MAX_STALE_MS) {
                file.delete()
                return@withContext emptyList()
            }
            snap.songs
        }.getOrDefault(emptyList())
    }

    suspend fun isFresh(context: Context, bucket: String): Boolean = withContext(Dispatchers.IO) {
        val file = snapshotFile(context, bucket)
        if (!file.exists()) return@withContext false
        val age = System.currentTimeMillis() - file.lastModified()
        age in 0L..FRESH_TTL_MS
    }

    suspend fun saveSongs(context: Context, bucket: String, songs: List<OnlineSong>) = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext
        runCatching {
            val file = snapshotFile(context, bucket)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            val payload = SongSnapshot(savedAtMs = System.currentTimeMillis(), songs = songs.take(60))
            tmp.writeText(gson.toJson(payload))
            if (!tmp.renameTo(file)) {
                file.writeText(gson.toJson(payload))
                tmp.delete()
            }
        }
    }

    suspend fun loadArtists(context: Context): List<Pair<String, String?>> = withContext(Dispatchers.IO) {
        val file = snapshotFile(context, "home_artists")
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val type = object : TypeToken<ArtistSnapshot>() {}.type
            val snap: ArtistSnapshot = gson.fromJson(file.readText(), type) ?: return@withContext emptyList()
            if (System.currentTimeMillis() - snap.savedAtMs > MAX_STALE_MS) {
                file.delete()
                return@withContext emptyList()
            }
            snap.artists.map { it.name to it.imageUrl }
        }.getOrDefault(emptyList())
    }

    suspend fun saveArtists(context: Context, artists: List<Pair<String, String?>>) = withContext(Dispatchers.IO) {
        if (artists.isEmpty()) return@withContext
        runCatching {
            val file = snapshotFile(context, "home_artists")
            val payload = ArtistSnapshot(
                savedAtMs = System.currentTimeMillis(),
                artists = artists.take(24).map { ArtistSnapshotEntry(it.first, it.second) }
            )
            file.writeText(gson.toJson(payload))
        }
    }

    suspend fun loadPlaylists(context: Context, bucket: String): List<OnlinePlaylist> = withContext(Dispatchers.IO) {
        val file = snapshotFile(context, bucket)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val type = object : TypeToken<PlaylistSnapshot>() {}.type
            val snap: PlaylistSnapshot = gson.fromJson(file.readText(), type) ?: return@withContext emptyList()
            if (System.currentTimeMillis() - snap.savedAtMs > MAX_STALE_MS) {
                file.delete()
                return@withContext emptyList()
            }
            snap.playlists
        }.getOrDefault(emptyList())
    }

    suspend fun savePlaylists(context: Context, bucket: String, playlists: List<OnlinePlaylist>) = withContext(Dispatchers.IO) {
        if (playlists.isEmpty()) return@withContext
        runCatching {
            val file = snapshotFile(context, bucket)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            val payload = PlaylistSnapshot(savedAtMs = System.currentTimeMillis(), playlists = playlists.take(30))
            tmp.writeText(gson.toJson(payload))
            if (!tmp.renameTo(file)) {
                file.writeText(gson.toJson(payload))
                tmp.delete()
            }
        }
    }

    suspend fun loadSearchMemo(context: Context, query: String): List<OnlineSong> {
        val normalized = query.trim().lowercase()
        if (normalized.isBlank()) return emptyList()
        return loadSongs(context, "search_${normalized.hashCode()}")
    }

    suspend fun saveSearchMemo(context: Context, query: String, songs: List<OnlineSong>) {
        val normalized = query.trim().lowercase()
        if (normalized.isBlank() || songs.isEmpty()) return
        saveSongs(context, "search_${normalized.hashCode()}", songs)
    }
}
