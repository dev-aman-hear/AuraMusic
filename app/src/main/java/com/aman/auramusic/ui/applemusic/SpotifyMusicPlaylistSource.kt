package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlin.math.abs

internal data class ImportTrack(val title: String, val artist: String, val seconds: Long = 0)
internal data class ImportList(val title: String, val tracks: List<ImportTrack>, val skipped: Int, val preview: Boolean, val artwork: String = "")

internal object SpotifyPlaylistSource {
    // Only offer an explicit update for an unambiguous Spotify import.
    fun previousImport(title: String, playlists: List<Pair<String, String>>): String? {
        val requested = title.trim()
        if (requested.isBlank()) return null
        val target = when (requested.lowercase()) {
            "songs", "downloaded", "liked songs" -> requested + " (2)"
            else -> requested
        }
        return playlists.singleOrNull { it.first.equals(target, ignoreCase = true) }
            ?.takeIf { it.second.startsWith("Spotify · ") }?.first
    }

    private val link = Regex("""(?:spotify:playlist:|https://open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(?:embed/)?playlist/)([a-zA-Z0-9]{22})/?(?:[?#].*)?""")
    fun id(input: String) = link.matchEntire(input.trim())?.groupValues?.get(1)
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).callTimeout(18, TimeUnit.SECONDS).build()
    }

    fun preview(input: String): ImportList {
        val key = requireNotNull(id(input))
        val request = Request.Builder().url("https://open.spotify.com/embed/playlist/$key").build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val body = checkNotNull(response.body)
            check(!body.source().request(5_000_001))
            parseEmbed(body.string())
        }
    }

    // Only use the track rows in the public preview. Never supply browser credentials.
    fun parseEmbed(html: String): ImportList {
        val start = html.indexOf("id=\"__NEXT_DATA__\"")
        require(start >= 0)
        val from = html.indexOf('>', start) + 1
        val end = html.indexOf("</script>", from)
        require(from > 0 && end > from)
        val entity = JSONObject(html.substring(from, end)).getJSONObject("props")
            .getJSONObject("pageProps").getJSONObject("state").getJSONObject("data").getJSONObject("entity")
        val rows = entity.getJSONArray("trackList")
        val tracks = (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            val title = row.optString("title").trim()
            val artist = row.optString("subtitle").trim()
            if (title.isBlank() || artist.isBlank() || row.optString("uri").startsWith("spotify:episode:")) null
            else ImportTrack(title, artist, row.optLong("duration") / 1000)
        }
        require(tracks.isNotEmpty())
        return ImportList(entity.optString("title").ifBlank { entity.optString("name", "Spotify playlist") },
            tracks, rows.length() - tracks.size, true,
            entity.optJSONObject("coverArt")?.optJSONArray("sources")?.optJSONObject(0)?.optString("url").orEmpty())
    }

    fun exported(json: String): List<ImportList> {
        val root = JSONObject(json.removePrefix("\uFEFF"))
        root.optJSONArray("tracks")?.let { rows ->
            val tracks = (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val title = row.optString("track").trim()
                val artist = row.optString("artist").trim()
                if (title.isBlank() || artist.isBlank()) null else ImportTrack(title, artist)
            }
            require(tracks.isNotEmpty())
            return listOf(ImportList("Liked Songs", tracks, rows.length() - tracks.size, false))
        }
        val lists = root.getJSONArray("playlists")
        return (0 until lists.length()).mapNotNull { index ->
            val item = lists.optJSONObject(index) ?: return@mapNotNull null
            val rows = item.optJSONArray("items") ?: return@mapNotNull null
            val tracks = (0 until rows.length()).mapNotNull track@{ i ->
                val row = rows.optJSONObject(i)?.optJSONObject("track") ?: return@track null
                val title = row.optString("trackName").trim()
                val artist = row.optString("artistName").trim()
                if (title.isBlank() || artist.isBlank()) null else ImportTrack(title, artist)
            }
            if (tracks.isEmpty()) null else ImportList(item.optString("name", "Spotify playlist"), tracks, rows.length() - tracks.size, false)
        }.also { require(it.isNotEmpty()) }
    }

    private fun words(raw: String) = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "").split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotBlank() }.toSet()

    fun match(track: ImportTrack, candidates: List<OnlineSong>): OnlineSong? {
        val noise = setOf("remaster", "remastered", "deluxe", "expanded", "edition", "version", "mono", "stereo", "bonus", "radio", "explicit", "clean")
        fun core(input: String) = words(input).filterNot { it in noise || it.matches(Regex("\\d{4}")) }.toSet().ifEmpty { words(input) }
        val title = core(track.title)
        val rawArtist = track.artist.substringBefore(',').substringBefore(';').substringBefore(" feat.").substringBefore(" ft.").substringBefore(" & ")
        val artist = words(rawArtist)
        if (title.isEmpty() || artist.isEmpty()) return null
        val variants = setOf("cover", "karaoke", "live", "remix", "instrumental", "slowed", "sped", "nightcore")
        val rawTitleWords = words(track.title)
        return candidates.mapNotNull { song ->
            val actualRaw = words(song.title)
            val actual = core(song.title)
            val by = words(song.artist.removeSuffix(" - Topic").removeSuffix("VEVO"))
            if (song.id.isBlank() || (actualRaw.intersect(variants) != rawTitleWords.intersect(variants))) return@mapNotNull null
            if (actual.intersect(title).size.toDouble() / title.size < .8) return@mapNotNull null
            if (!(actual + by).containsAll(artist)) return@mapNotNull null
            val diff = if (track.seconds > 0 && song.durationSeconds > 0) abs(track.seconds - song.durationSeconds) else 0L
            if (diff > 30) return@mapNotNull null
            val exactBonus = if (actual == title) 20 else 0
            song to ((if (by.containsAll(artist)) 50 else 0) + exactBonus - (actual - title).size * 3 - diff)
        }.maxByOrNull { it.second }?.first
    }
}
