package com.aman.auramusic.ui.applemusic

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

// Only public, silent editorial previews. Never choose a music video or an unrelated release.
internal object MotionPreview {
    private val client by lazy {
        OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
    }
    private data class Entry(val url: String?, val time: Long)
    private val cache by lazy { LruCache<String, Entry>(80) }
    private val artistClip = Regex(""""motionArtist(?:Square1x1|Fullscreen16x9)"[^}]{0,4096}\}.{0,200}?"video":"(https://mvod\.itunes\.apple\.com/[^"]+\.m3u8)"""")
    private val coverClip = Regex("""<amp-ambient-video\b[^>]*?\bsrc="(https://mvod\.itunes\.apple\.com/itunes-assets/HLSVideo[^"]+\.m3u8)"[^>]*>""")
    private val albumClip = Regex(""""motion(?:Square1x1|DetailTall|DetailSquare|CoverArt)[^"]*"[^}]{0,4096}\}.{0,200}?"video":"(https://mvod\.itunes\.apple\.com/itunes-assets/HLSVideo[^"]+\.m3u8)"""")
    internal fun extract(html: String, artistPage: Boolean): String? =
        if (artistPage) artistClip.find(html)?.groupValues?.get(1)
        else (coverClip.findAll(html).firstOrNull { "editorial-video--cover" in it.value }
            ?: albumClip.find(html))?.groupValues?.get(1)

    private fun get(url: String): String {
        val req = Request.Builder().url(url).build()
        return client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Preview unavailable")
            response.body?.string().orEmpty()
        }
    }

    private fun normalize(value: String) = value.lowercase().replace(Regex("""[^\p{L}\p{N}]+"""), "")
    private fun matches(a: String, b: String): Boolean {
        val first = normalize(a)
        val other = normalize(b)
        return first.isNotEmpty() && (first == other || (minOf(first.length, other.length) >= 4 &&
            (first.startsWith(other) || other.startsWith(first))))
    }

    suspend fun resolve(artist: String, title: String? = null, album: String = ""): String? = withContext(Dispatchers.IO) {
        val name = if (title == null) artist.trim() else artist.split(", ", " & ", " feat. ", " ft. ").first().trim()
        if (name.isBlank()) return@withContext null
        val entity = when {
            title == null -> "musicArtist"
            album.isNotBlank() && !album.equals("Unknown Album", true) && !matches(title, album) -> "album"
            else -> "song"
        }
        val target = when (entity) {
            "musicArtist" -> name
            "album" -> album
            else -> title.orEmpty().substringBefore(" (").substringBefore(" [")
        }
        val key = "$entity|$name|$target"
        val now = System.currentTimeMillis()
        cache.get(key)?.let { if (now - it.time < if (it.url == null) 900000L else 3600000L) return@withContext it.url }
        try {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", if (title == null) name else "$name $target")
                .addQueryParameter("entity", entity).addQueryParameter("limit", "10").build()
            val results = JSONObject(get(url.toString())).getJSONArray("results")
            ensureActive()
            val paths = (0 until results.length()).asSequence().map { results.getJSONObject(it) }
                .filter { row ->
                    val candidate = row.optString("artistName")
                    if (title == null) normalize(candidate) == normalize(name)
                    else matches(name, candidate) && matches(target, row.optString(if (entity == "song") "trackName" else "collectionName"))
                }.mapNotNull { row ->
                    row.optString(if (title == null) "artistLinkUrl" else "collectionViewUrl").toHttpUrlOrNull()
                }.filter { it.isHttps && it.host == "music.apple.com" }
                .map { it.newBuilder().query(null).build().toString() }
                .distinct().take(if (entity == "song") 2 else 1)
            var clip: String? = null
            for (path in paths) {
                ensureActive()
                clip = extract(get(path), title == null)
                if (clip != null) break
            }
            ensureActive()
            if (clip == null) android.util.Log.d("AuraArtwork", "No $entity preview")
            cache.put(key, Entry(clip, now))
            clip
        } catch (failure: IOException) {
            android.util.Log.d("AuraArtwork", "Preview unavailable: " + failure.javaClass.simpleName)
            null
        } catch (_: org.json.JSONException) {
            null
        }
    }
}
