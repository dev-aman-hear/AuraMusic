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
