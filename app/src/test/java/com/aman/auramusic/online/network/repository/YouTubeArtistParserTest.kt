package com.aman.auramusic.online.network.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeArtistParserTest {
    private fun parse(json: String) = YouTubeArtistRepositoryImpl.parseInnerTubeArtistResults(json)

    private fun endpoint(id: String, type: String = "") = """
        {"browseEndpoint":{"browseId":"$id","browseEndpointContextSupportedConfigs":{
          "browseEndpointContextMusicConfig":{"pageType":"$type"}}}}
    """.trimIndent()

    private fun thumbnail(path: String, type: String = "musicThumbnailRenderer") = """
        {"$type":{"thumbnail":{"thumbnails":[{"url":"//example.org/small"},{"url":"//example.org/$path"}]}}}
    """.trimIndent()

    @Test
    fun cardPrefersTitleEndpointAndGridPrefersRendererEndpointKeepingFirstId() {
        val items = parse("""
            {"contents":[
              {"musicCardShelfRenderer":{
                "title":{"runs":[{"text":"Luna - Topic","navigationEndpoint":${endpoint("UC1", "MUSIC_PAGE_TYPE_ARTIST")}}]},
                "navigationEndpoint":${endpoint("UC2")},"thumbnailRenderer":${thumbnail("card")}}},
              {"musicTwoRowItemRenderer":{
                "title":{"runs":[{"text":"Nova","navigationEndpoint":${endpoint("UC1")}}]},
                "navigationEndpoint":${endpoint("UC2")},"subtitle":{"simpleText":"10 subscribers"},
                "thumbnailRenderer":${thumbnail("grid")}}},
              {"musicTwoRowItemRenderer":{"title":{"simpleText":"Duplicate"},
                "navigationEndpoint":${endpoint("UC1")},"subtitle":{"simpleText":"Artist"}}}
            ]}
        """)
        assertEquals(listOf(
            YouTubeArtist("UC1", "Luna", "https://example.org/card", "YouTube Music Artist", isVerified = true),
            YouTubeArtist("UC2", "Nova", "https://example.org/grid", "10 subscribers", isVerified = true)
        ), items)
    }

    @Test
    fun responsiveRowsAcceptCroppedPortraitAndFlexEndpointButRejectTrackMarkers() {
        val fields = """
            "flexColumns":[
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[
                {"text":"Iris","navigationEndpoint":${endpoint("profile")}}]}}},
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"simpleText":"2 monthly audience"}}}],
            "thumbnail":${thumbnail("square", "croppedSquareThumbnailRenderer")}
        """
        val items = parse("""
            {"contents":[
              {"musicResponsiveListItemRenderer":{$fields,"navigationEndpoint":${endpoint("track1")},"playlistItemData":{}}},
              {"musicResponsiveListItemRenderer":{$fields,"navigationEndpoint":${endpoint("track2")},
                "overlay":{"musicItemThumbnailOverlayRenderer":{"content":{"musicPlayButtonRenderer":{}}}}}},
              {"musicResponsiveListItemRenderer":{$fields}}
            ]}
        """)
        assertEquals(YouTubeArtist("profile", "Iris", "https://example.org/square", "2 monthly audience", isVerified = true), items.single())
    }

    @Test
    fun excludedPagesAndInvalidNamesAreRejectedBeforeReadingArtwork() {
        val pages = listOf("SONG", "VIDEO", "ALBUM", "PLAYLIST").joinToString { type ->
            """{"musicTwoRowItemRenderer":{"title":{"simpleText":"Echo"},"subtitle":{"simpleText":"Artist"},
                "navigationEndpoint":${endpoint(type, "MUSIC_PAGE_TYPE_$type")},"thumbnailRenderer":false}}"""
        }
        val items = parse("""
            {"contents":[$pages,
              {"musicCardShelfRenderer":{"title":{"simpleText":"Various Artists"},"subtitle":{"simpleText":"Artist"}}},
              {"musicCardShelfRenderer":{"title":{"simpleText":"Echo Official"},"subtitle":{"simpleText":"Artist"}}}
            ]}
        """)
        assertEquals(YouTubeArtist("yt_artist_${"Echo".hashCode()}", "Echo", null, "Artist", isVerified = true), items.single())
        assertTrue(parse("{").isEmpty())
    }
}
