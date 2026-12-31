package com.aman.auramusic.spotify

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class SpotifyLibraryCache(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(snapshot: SpotifyLibrarySnapshot) {
        val root = JSONObject().apply {
            put("lastSyncedAtMs", snapshot.lastSyncedAtMs)
            snapshot.profile?.let { put("profile", serializeProfile(it)) }
            put("playlists", JSONArray().apply {
                snapshot.playlists.forEach { put(serializePlaylist(it)) }
            })
            put("likedSongs", JSONArray().apply {
                snapshot.likedSongs.forEach { put(serializeTrack(it)) }
            })
            put("followedArtists", JSONArray().apply {
                snapshot.followedArtists.forEach { put(serializeArtist(it)) }
            })
            put("recentlyPlayed", JSONArray().apply {
                snapshot.recentlyPlayed.forEach { put(serializeTrack(it)) }
            })
            put("warnings", JSONArray().apply {
                snapshot.warnings.forEach { put(it) }
            })
        }
        prefs.edit().putString(KEY_SNAPSHOT, root.toString()).apply()
    }

    fun load(): SpotifyLibrarySnapshot {
        val raw = prefs.getString(KEY_SNAPSHOT, null) ?: return SpotifyLibrarySnapshot()
        return runCatching {
            val root = JSONObject(raw)
            val profile = root.optJSONObject("profile")?.let(::deserializeProfile)
            val playlists = deserializeArray(root.optJSONArray("playlists"), ::deserializePlaylist)
            val likedSongs = deserializeArray(root.optJSONArray("likedSongs"), ::deserializeTrack)
            val followedArtists = deserializeArray(root.optJSONArray("followedArtists"), ::deserializeArtist)
            val recentlyPlayed = deserializeArray(root.optJSONArray("recentlyPlayed"), ::deserializeTrack)
            val warningsArr = root.optJSONArray("warnings") ?: JSONArray()
            val warnings = (0 until warningsArr.length()).mapNotNull { idx ->
                warningsArr.optString(idx).takeIf { it.isNotBlank() }
            }
            SpotifyLibrarySnapshot(
                profile = profile,
                playlists = playlists,
                likedSongs = likedSongs,
                followedArtists = followedArtists,
                recentlyPlayed = recentlyPlayed,
                lastSyncedAtMs = root.optLong("lastSyncedAtMs", 0L),
                warnings = warnings
            )
        }.getOrDefault(SpotifyLibrarySnapshot())
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun serializeProfile(profile: SpotifyUserProfile) = JSONObject().apply {
        put("id", profile.id)
        put("displayName", profile.displayName)
        put("imageUrl", profile.imageUrl)
        put("product", profile.product)
        put("country", profile.country)
        put("uri", profile.uri)
    }

    private fun deserializeProfile(obj: JSONObject) = SpotifyUserProfile(
        id = obj.optString("id"),
        displayName = obj.optString("displayName"),
        imageUrl = obj.optString("imageUrl"),
        product = obj.optString("product"),
        country = obj.optString("country"),
        uri = obj.optString("uri")
    )

    private fun serializeTrack(track: SpotifyTrack) = JSONObject().apply {
        put("id", track.id)
        put("uri", track.uri)
        put("name", track.name)
        put("artistNames", JSONArray(track.artistNames))
        put("albumName", track.albumName)
        put("imageUrl", track.imageUrl)
        put("durationMs", track.durationMs)
        put("isLocal", track.isLocal)
        put("isPlayable", track.isPlayable)
        put("externalUrl", track.externalUrl)
    }

    private fun deserializeTrack(obj: JSONObject): SpotifyTrack {
        val artistsArr = obj.optJSONArray("artistNames") ?: JSONArray()
        val artists = (0 until artistsArr.length()).mapNotNull { idx ->
            artistsArr.optString(idx).takeIf { it.isNotBlank() }
        }
        return SpotifyTrack(
            id = obj.optString("id"),
            uri = obj.optString("uri"),
            name = obj.optString("name"),
            artistNames = artists,
            albumName = obj.optString("albumName"),
            imageUrl = obj.optString("imageUrl"),
            durationMs = obj.optLong("durationMs", 0L),
            isLocal = obj.optBoolean("isLocal", false),
            isPlayable = obj.optBoolean("isPlayable", true),
            externalUrl = obj.optString("externalUrl")
        )
    }

    private fun serializePlaylist(playlist: SpotifyPlaylist) = JSONObject().apply {
        put("id", playlist.id)
        put("uri", playlist.uri)
        put("name", playlist.name)
        put("description", playlist.description)
        put("imageUrl", playlist.imageUrl)
        put("ownerName", playlist.ownerName)
        put("trackCount", playlist.trackCount)
        put("isPublic", playlist.isPublic)
        put("externalUrl", playlist.externalUrl)
        put("snapshotId", playlist.snapshotId)
        put("tracksLoaded", playlist.tracksLoaded)
        put("tracks", JSONArray().apply {
            playlist.tracks.forEach { put(serializeTrack(it)) }
        })
    }

    private fun deserializePlaylist(obj: JSONObject) = SpotifyPlaylist(
        id = obj.optString("id"),
        uri = obj.optString("uri"),
        name = obj.optString("name"),
        description = obj.optString("description"),
        imageUrl = obj.optString("imageUrl"),
        ownerName = obj.optString("ownerName"),
        trackCount = obj.optInt("trackCount", 0),
        isPublic = obj.optBoolean("isPublic", false),
        externalUrl = obj.optString("externalUrl"),
        snapshotId = obj.optString("snapshotId"),
        tracks = deserializeArray(obj.optJSONArray("tracks"), ::deserializeTrack),
        tracksLoaded = obj.optBoolean("tracksLoaded", false)
    )

    private fun serializeArtist(artist: SpotifyArtist) = JSONObject().apply {
        put("id", artist.id)
        put("uri", artist.uri)
        put("name", artist.name)
        put("imageUrl", artist.imageUrl)
        put("genres", JSONArray(artist.genres))
        put("followers", artist.followers)
        put("externalUrl", artist.externalUrl)
    }

    private fun deserializeArtist(obj: JSONObject): SpotifyArtist {
        val genresArr = obj.optJSONArray("genres") ?: JSONArray()
        val genres = (0 until genresArr.length()).mapNotNull { idx ->
            genresArr.optString(idx).takeIf { it.isNotBlank() }
        }
        return SpotifyArtist(
            id = obj.optString("id"),
            uri = obj.optString("uri"),
            name = obj.optString("name"),
            imageUrl = obj.optString("imageUrl"),
            genres = genres,
            followers = obj.optInt("followers", 0),
            externalUrl = obj.optString("externalUrl")
        )
    }

    private fun <T> deserializeArray(array: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (array == null || array.length() == 0) return emptyList()
        val out = mutableListOf<T>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            out.add(mapper(obj))
        }
        return out
    }

    private companion object {
        const val PREFS_NAME = "spotify_library_cache"
        const val KEY_SNAPSHOT = "snapshot_json"
    }
}
