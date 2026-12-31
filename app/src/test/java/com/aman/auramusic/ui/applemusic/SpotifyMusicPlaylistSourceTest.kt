package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test
import com.aman.auramusic.spotify.isSavedMix

class SpotifyPlaylistSourceTest {
    private val source = SpotifyPlaylistSource
    private val key = "37i9dQZF1DXcBWIGoYBM5M"
    @Test fun acceptsCanonicalLinksAndRejectsOtherHosts() {
        assertEquals(key, source.id("https://open.spotify.com/playlist/$key?si=test"))
        assertEquals(key, source.id("spotify:playlist:$key"))
        assertNull(source.id("https://other.example/playlist/$key"))
        assertNull(source.id("https://open.spotify.com/track/$key"))
    }

    @Test fun playlistNameAloneDoesNotMakeAPersonalMix() {
        val saved = com.aman.auramusic.spotify.SpotifyPlaylist("1", name = "Discover Weekly", ownerId = "spotify")
        assertTrue(saved.isSavedMix())
        assertFalse(saved.copy(ownerId = "someone").isSavedMix())
        assertFalse(saved.copy(name = "Today’s Top Hits").isSavedMix())
        assertTrue(saved.copy(name = "Daily Mix 3").isSavedMix())
    }

    @Test fun updateOnlyTargetsUniqueSpotifyImports() {
        val imports = listOf("Road" to "Spotify · 4 tracks", "Liked Songs (2)" to "Spotify · 9 tracks")
        assertEquals("Road", source.previousImport(" road ", imports))
        assertEquals("Liked Songs (2)", source.previousImport("Liked Songs", imports))
        assertNull(source.previousImport("Road", imports + ("ROAD" to "Local")))
        assertNull(source.previousImport("Road", listOf("Road" to "Local")))
        assertNull(source.previousImport("Liked Songs", listOf("Liked Songs" to "Spotify · 1 tracks")))
    }

    @Test fun likedSongsFromYourLibrarySkipIncompleteEntries() {
        val data = """{"tracks":[{"track":"First","artist":"A"},{"track":"Missing artist"},{"track":"Last","artist":"B"}]}"""
        val liked = source.exported(data).single()
        assertEquals("Liked Songs", liked.title)
        assertEquals(listOf("First", "Last"), liked.tracks.map { it.title })
        assertEquals(1, liked.skipped)
        assertFalse(liked.preview)
    }

    @Test fun exportedListsKeepOrderAndSkipEpisodes() {
        val data = """{"playlists":[{"name":"Road","items":[{"track":{"trackName":"One","artistName":"X"}},{"episode":{}},{"track":{"trackName":"Two","artistName":"Y"}}]}]}"""
        val list = source.exported(data).single()
        assertEquals(listOf("One","Two"),list.tracks.map { it.title })
        assertEquals(1, list.skipped)
        assertFalse(list.preview)
    }

    @Test fun publicPreviewUsesTrackMetadata() {
        val html = """<script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"state":{"data":{"entity":{"title":"Hi","trackList":[{"title":"Song","subtitle":"Artist","duration":151000}]}}}}}}</script>"""
        val list = source.parseEmbed(html)
        assertTrue(list.preview)
        assertEquals(151L, list.tracks.single().seconds)
    }

    @Test fun rejectsDifferentArtistAndUnrequestedVersions() {
        val track = ImportTrack("Late nights", "Amélie", 180)
        val exact = OnlineSong("1","Late Nights","Amelie - Topic",durationSeconds = 181)
        val wrong = listOf(exact.copy(artist="Other"), exact.copy(title="Late Nights Remix"),exact.copy(durationSeconds=360))
        assertNull(source.match(track,wrong))
        assertEquals(exact,source.match(track,wrong + exact))
    }
}
