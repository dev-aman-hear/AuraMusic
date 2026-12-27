package com.aman.auramusic.online.model

/**
 * Lightweight prebuilt seed catalog for instant first-launch Home and Explore rendering
 * before live online feeds finish loading (or while offline).
 *
 * Replaced seamlessly as soon as live provider feeds are returned.
 */
object AuraSeedCatalog {

    val seedSongs: List<OnlineSong> = listOf(
        OnlineSong(id = "seed_blinding_lights", title = "Blinding Lights", artist = "The Weeknd", album = "After Hours", durationSeconds = 200, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_kesariya", title = "Kesariya", artist = "Arijit Singh", album = "Brahmastra", durationSeconds = 268, source = AudioSource.JIOSAAVN),
        OnlineSong(id = "seed_cruel_summer", title = "Cruel Summer", artist = "Taylor Swift", album = "Lover", durationSeconds = 178, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_levitating", title = "Levitating", artist = "Dua Lipa", album = "Future Nostalgia", durationSeconds = 203, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_apna_bana_le", title = "Apna Bana Le", artist = "Arijit Singh", album = "Bhediya", durationSeconds = 261, source = AudioSource.JIOSAAVN),
        OnlineSong(id = "seed_starboy", title = "Starboy", artist = "The Weeknd", album = "Starboy", durationSeconds = 230, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_as_it_was", title = "As It Was", artist = "Harry Styles", album = "Harry's House", durationSeconds = 167, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_tum_hi_ho", title = "Tum Hi Ho", artist = "Arijit Singh", album = "Aashiqui 2", durationSeconds = 262, source = AudioSource.JIOSAAVN),
        OnlineSong(id = "seed_birds_of_a_feather", title = "Birds of a Feather", artist = "Billie Eilish", album = "HIT ME HARD AND SOFT", durationSeconds = 210, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_espresso", title = "Espresso", artist = "Sabrina Carpenter", album = "Short n' Sweet", durationSeconds = 175, source = AudioSource.YOUTUBE),
        OnlineSong(id = "seed_chaleya", title = "Chaleya", artist = "Arijit Singh, Shilpa Rao", album = "Jawan", durationSeconds = 200, source = AudioSource.JIOSAAVN),
        OnlineSong(id = "seed_midnight_city", title = "Midnight City", artist = "M83", album = "Hurry Up, We're Dreaming", durationSeconds = 243, source = AudioSource.YOUTUBE)
    )

    val seedPlaylists: List<OnlinePlaylist> = listOf(
        OnlinePlaylist(id = "seed_pl_nmd", title = "New Music Daily", subtitle = "Updated today", artworkUrl = "", source = AudioSource.YOUTUBE),
        OnlinePlaylist(id = "seed_pl_todays_hits", title = "Today's Hits", subtitle = "Pop & Dance", artworkUrl = "", source = AudioSource.YOUTUBE),
        OnlinePlaylist(id = "seed_pl_rnb_now", title = "R&B Now", subtitle = "Smooth & Soulful", artworkUrl = "", source = AudioSource.YOUTUBE),
        OnlinePlaylist(id = "seed_pl_chill_mix", title = "Chill Mix", subtitle = "Relaxed Favorites", artworkUrl = "", source = AudioSource.YOUTUBE)
    )

    val seedArtists: List<Pair<String, String?>> = listOf(
        "The Weeknd" to null,
        "Arijit Singh" to null,
        "Taylor Swift" to null,
        "Dua Lipa" to null,
        "Sabrina Carpenter" to null,
        "Billie Eilish" to null
    )

    fun homeFeedFallback(current: AuraHomeFeed): AuraHomeFeed {
        val hasContent = current.topSongsOfYear.isNotEmpty() ||
            current.bestNewSongs.isNotEmpty() ||
            current.trendingSongs.isNotEmpty() ||
            current.newAlbums.isNotEmpty()
        if (hasContent) return current
        return current.copy(
            newAlbums = seedSongs.take(6),
            topSongsOfYear = seedSongs.take(8),
            bestNewSongs = seedSongs.drop(2).take(8),
            newThisWeek = seedSongs.take(6),
            recentReleases = seedSongs.take(6),
            updatedPlaylists = seedPlaylists,
            trendingSongs = seedSongs.take(8),
            everyoneListening = seedSongs.drop(4).take(6),
            dailyTop100 = seedSongs.take(8)
        )
    }

    fun exploreFeedFallback(current: AuraExploreFeed): AuraExploreFeed {
        val hasContent = current.newReleases.isNotEmpty() || current.freshCurrents.isNotEmpty()
        if (hasContent) return current
        return current.copy(
            newReleases = seedSongs.take(8),
            freshCurrents = seedSongs.drop(2).take(6),
            trackOfTheMoment = seedSongs.firstOrNull()
        )
    }
}
