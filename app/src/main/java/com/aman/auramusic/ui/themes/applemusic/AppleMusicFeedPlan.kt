package com.aman.auramusic.ui.themes.applemusic

import com.aman.auramusic.online.model.*

private val edition = Regex("""(?i)\s*[\[(](?:official |full )?(?:music video|video|audio|lyric video|lyrics|visualizer|hd|4k)[\])]""")
private val punctuation = Regex("""[^\p{L}\p{N}]+""")
private fun String.key() = replace(edition, "").lowercase().replace(punctuation, "")

private val providerLabels = setOf("youtubemusic", "youtube", "unknownalbum", "unknown", "jiosaavn", "spotify", "local")
internal fun OnlineSong.releaseName(): String =
    album.trim().takeUnless { it.key() in providerLabels || it.key() == title.key() }.orEmpty()

internal class SongSelection {
    private val ids = hashSetOf<String>()
    private val tracks = hashSetOf<String>()

    fun take(songs: List<OnlineSong>, limit: Int): List<OnlineSong> = songs.asSequence().filter {
        val title = it.title.key()
        val key = title + "|" + it.artist.key()
        if (title.isEmpty() || (it.id.isNotBlank() && it.id in ids) || key in tracks) false
        else {
            ids.add(it.id)
            tracks.add(key)
            true
        }
    }.take(limit).toList()
}

internal data class AppleHomePlan(
    val picks: List<OnlineSong>, val recent: List<OnlineSong>,
    val albums: List<OnlineSong>, val trending: List<OnlineSong>,
    val popular: List<OnlineSong>, val playlists: List<OnlinePlaylist>
)

internal fun homePlan(feed: AuraHomeFeed, live: List<OnlineSong>, history: List<OnlineSong>): AppleHomePlan {
    val data = if (live.isEmpty() && history.isEmpty()) AuraSeedCatalog.homeFeedFallback(feed) else feed
    val selection = SongSelection()
    val candidates = data.bestNewSongs + data.everyoneListening + data.newThisWeek + data.trendingSongs + live + data.topSongsOfYear
    val picks = selection.take(candidates.filter { it.artworkUrl.isNotBlank() } + candidates, 5)
    val recent = selection.take(history, 12)
    val albums = selection.take((data.newAlbums + data.recentReleases).distinctBy {
        it.releaseName().ifBlank { it.title }.key() + "|" + it.artist.key()
    }, 10)
    val trending = selection.take(data.trendingSongs + live, 10)
    val popular = selection.take(data.topSongsOfYear + data.dailyTop100, 8)
    return AppleHomePlan(picks, recent, albums, trending, popular,
        data.updatedPlaylists.distinctBy { it.title.key() }.take(10))
}

private val singleReleaseTag = Regex("""\bsingle\b""", RegexOption.IGNORE_CASE)

internal fun OnlinePlaylist.isLikelySmallRelease(): Boolean {
    if (songCount in 1..2 || songs.size in 1..2) return true
    return singleReleaseTag.containsMatchIn(subtitle)
}

internal fun filterHomeAlbums(
    albums: List<OnlinePlaylist>,
    trackCounts: Map<String, Int> = emptyMap()
): List<OnlinePlaylist> = albums.filter { album ->
    val knownCount = trackCounts[album.id] ?: album.songCount.takeIf { it > 0 } ?: album.songs.size.takeIf { it > 0 }
    if (knownCount != null && knownCount <= 2) return@filter false
    !album.isLikelySmallRelease()
}

internal data class AppleExplorePlan(
    val heroes: List<OnlineSong>, val newSongs: List<OnlineSong>,
    val currents: List<OnlineSong>, val videos: List<OnlineSong>, val samples: List<OnlineSong>
)

internal fun explorePlan(feed: AuraExploreFeed, live: List<OnlineSong>, featured: List<OnlineSong>,
    latest: List<OnlineSong>, videos: List<OnlineSong>, home: AppleHomePlan): AppleExplorePlan {
    val data = if (featured.isEmpty() && latest.isEmpty() && live.isEmpty()) AuraSeedCatalog.exploreFeedFallback(feed) else feed
    val selection = SongSelection()
    val homeSongs = home.picks + home.recent + home.albums + home.trending + home.popular
    val pool = listOfNotNull(data.trackOfTheMoment) + featured + data.freshCurrents + data.newReleases + latest + live
    selection.take(homeSongs, Int.MAX_VALUE)
    // Sparse offline catalogues can share a lead story, but never repeat a song within this tab.
    val heroes = selection.take(pool, 4).ifEmpty { SongSelection().take(pool, 1) }
    val releases = selection.take(data.newReleases + latest, 12)
    val currents = selection.take(data.freshCurrents + featured + live, 12)
    val videoShelf = selection.take(videos, 8)
    return AppleExplorePlan(heroes, releases, currents, videoShelf, selection.take(data.samples, 8))
}

internal object AuraArtistSanitizer {
    private val topicSuffix = Regex("(?i)\\s*-\\s*topic\\b")
    private val vevoSuffix = Regex("(?i)\\s*vevo\\b")
    private val officialSuffix = Regex("(?i)\\s*\\b(?:official|music\\s*channel)\\b$")
    private val nonArtistTokens = listOf(
        "various artists", "unknown artist", "unknown", "untitled",
        "records", "entertainment", "lyrics", "lyric", "audio", "video",
        "playlist", "radio", "hits", "charts", "youtube", "studio",
        "channel", "soundtrack", "remix", "karaoke", "cover", "covers",
        "fan club", "lofi", "lo-fi", "slowed", "reverb", "mashup",
        "unplugged", "status", "shorts", "production", "network",
        "media", "films", "creation", "presents", "t-series", "sony",
        "zee music", "saregama", "tips", "yrf", "podcast", "news",
        "compilation", "ost", "bgm", "ringtone", "ai music", "ai cover",
        "suno", "udio", "ai generated", "artificial intelligence", "bot"
    )
    private val aiWordRegex = Regex("\\b(?:ai|ost|bgm|dj\\s*mix|8d|3d)\\b", RegexOption.IGNORE_CASE)

    fun cleanName(raw: String): String = raw
        .replace(topicSuffix, "")
        .replace(vevoSuffix, "")
        .replace(officialSuffix, "")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun key(name: String): String {
        val decomposed = java.text.Normalizer.normalize(cleanName(name).lowercase(), java.text.Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]"), "")
    }

    fun isValid(raw: String): Boolean {
        val name = cleanName(raw)
        if (name.length !in 2..32) return false
        if (name.split(Regex("\\s+")).size > 4) return false
        if (name.any { it in listOf('[', ']', '(', ')', '|', '/', '\\', '#', '@') }) return false
        if (name.all { it.isDigit() || !it.isLetterOrDigit() }) return false
        val lower = name.lowercase()
        if (aiWordRegex.containsMatchIn(lower)) return false
        return nonArtistTokens.none { lower.contains(it) }
    }

    fun isUsablePortraitUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim().lowercase()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return false
        if (trimmed.contains("default_artist") || trimmed.contains("avatar_placeholder")) return false
        return true
    }

    private val followerRegex = Regex("(\\d+(?:[.,]\\d+)?)\\s*([kmb])?", RegexOption.IGNORE_CASE)

    fun parseSubscriberCount(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val lower = raw.lowercase()
        if (lower.contains("youtube music") && followerRegex.find(lower) == null) return null
        val match = followerRegex.find(lower) ?: return null
        val number = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].lowercase()) {
            "b" -> 1_000_000_000.0
            "m" -> 1_000_000.0
            "k" -> 1_000.0
            else -> 1.0
        }
        return (number * multiplier).toLong()
    }

    fun hasEnoughFollowers(subscriberCountText: String?, minFollowers: Long = 100L): Boolean {
        val count = parseSubscriberCount(subscriberCountText) ?: return true
        return count >= minFollowers
    }

    fun filterAndDedupe(artists: List<Pair<String, String?>>, limit: Int = 16): List<Pair<String, String?>> =
        artists.mapNotNull { (name, image) ->
            val cleaned = cleanName(name)
            if (isValid(cleaned) && isUsablePortraitUrl(image)) cleaned to image else null
        }.distinctBy { key(it.first) }.take(limit)
}
