package com.aman.auramusic.online

import com.aman.auramusic.online.network.apple.AppleCatalogIds
import com.aman.auramusic.online.network.apple.AppleCatalogPageParser
import com.aman.auramusic.online.network.apple.AppleChartFeedParser
import com.aman.auramusic.online.network.apple.AppleCityCharts
import com.aman.auramusic.online.network.apple.AppleDailyTop100
import com.aman.auramusic.ui.themes.applemusic.AppleMusicArtistColors
import com.aman.auramusic.ui.themes.applemusic.dailyTop100HueSlots
import com.aman.auramusic.ui.themes.applemusic.appleMusicAlbumPagePalette
import com.aman.auramusic.ui.themes.applemusic.auraMusicToHsl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleChartsParserTest {

    @Test
    fun catalogUrlValidationAllowsOnlyCleanAppleMusicHttps() {
        assertTrue(AppleCatalogIds.isCatalogUrl("https://music.apple.com/in/room/6504092645?l=en"))
        assertFalse(AppleCatalogIds.isCatalogUrl("http://music.apple.com/in/room/6504092645"))
        assertFalse(AppleCatalogIds.isCatalogUrl("https://evil.example/in/room/6504092645"))
        assertFalse(AppleCatalogIds.isCatalogUrl("https://music.apple.com:8443/in/room/6504092645"))
        assertFalse(AppleCatalogIds.isCatalogUrl("https://user@music.apple.com/in/room/6504092645"))
    }

    @Test
    fun parseDailyTop100RoomOrdersLocalThenGlobalAndLeadingMarkets() {
        val html = """
            <html><head></head><body>
            <script id="serialized-server-data" type="application/json">
            {"data":[{"data":{"sections":[
              {"id":"sec-1","itemKind":"squareLockup","items":[
                {"id":"pl.606afcbb70264d2eb2b51d8dbcfa6a12","title":"Top 100: USA","contentDescriptor":{"kind":"playlist","identifiers":{"storeAdamID":"pl.606afcbb70264d2eb2b51d8dbcfa6a12"},"url":"https://music.apple.com/us/playlist/top-100-usa/pl.606afcbb70264d2eb2b51d8dbcfa6a12"}},
                {"id":"pl.d25f5d1181894928af76c85c967f8f31","title":"Top 100: Global","contentDescriptor":{"kind":"playlist","identifiers":{"storeAdamID":"pl.d25f5d1181894928af76c85c967f8f31"},"url":"https://music.apple.com/us/playlist/top-100-global/pl.d25f5d1181894928af76c85c967f8f31"}},
                {"id":"pl.c0e98d2423e54c39b3df955c24df3cc5","title":"Top 100: India","contentDescriptor":{"kind":"playlist","identifiers":{"storeAdamID":"pl.c0e98d2423e54c39b3df955c24df3cc5"},"url":"https://music.apple.com/in/playlist/top-100-india/pl.c0e98d2423e54c39b3df955c24df3cc5"}},
                {"id":"pl.c2273b7e89b44121b3093f67228918e7","title":"Top 100: UK","contentDescriptor":{"kind":"playlist","identifiers":{"storeAdamID":"pl.c2273b7e89b44121b3093f67228918e7"},"url":"https://music.apple.com/gb/playlist/top-100-uk/pl.c2273b7e89b44121b3093f67228918e7"}}
              ]}
            ]}}]}
            </script></body></html>
        """.trimIndent()

        val page = AppleCatalogPageParser.parse(html, "in", 1000L)
        assertNotNull(page)
        val charts = AppleDailyTop100.charts(page, "in")
        assertEquals(4, charts.size)
        assertEquals("India", charts[0].label)
        assertEquals("Global", charts[1].label)
        assertTrue(charts[1].global)
        assertEquals("USA", charts[2].label)
        assertEquals("UK", charts[3].label)
    }

    @Test
    fun parseCityChartsExcludesCountryTop100AndFallsBackWhenSparse() {
        val html = """
            <html><body>
            <script id="serialized-server-data" type="application/json">
            {"data":[{"data":{"sections":[
              {"id":"sec-city","itemKind":"squareLockup","items":[
                {"id":"pl.1111111111111111","title":"Top 25: Mumbai","contentDescriptor":{"kind":"playlist","identifiers":{"storeAdamID":"pl.1111111111111111"}}},
                {"id":"pl.d25f5d1181894928af76c85c967f8f31","title":"Top 100: Global","contentDescriptor":{"kind":"playlist","identifiers":{"storeAdamID":"pl.d25f5d1181894928af76c85c967f8f31"}}}
              ]}
            ]}}]}
            </script></body></html>
        """.trimIndent()
        val page = AppleCatalogPageParser.parse(html, "in", 1000L)
        val local = AppleCityCharts.charts(page)
        assertEquals(1, local.size)
        assertEquals("Top 25", local[0].badge)
        assertEquals("Mumbai", local[0].name)

        val merged = AppleCityCharts.withFallback("in", local) {
            listOf(
                com.aman.auramusic.online.network.apple.AppleCityChart("pl.2222222222222222", "Top 25", "London"),
                com.aman.auramusic.online.network.apple.AppleCityChart("pl.3333333333333333", "Top 25", "Tokyo")
            )
        }
        assertEquals(3, merged.size)
        assertEquals("us", merged[1].storefront)
    }

    @Test
    fun parseRssFeedsUpgradesArtworkAndBuildsStableIds() {
        val modernJson = """
            {
              "feed": {
                "results": [
                  {
                    "name": "Starboy",
                    "artistName": "The Weeknd",
                    "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/100x100bb.jpg"
                  }
                ]
              }
            }
        """.trimIndent()
        val songs = AppleChartFeedParser.modern(modernJson, 10)
        assertEquals(1, songs.size)
        assertTrue(songs[0].id.startsWith("chart-apple-"))
        assertTrue(songs[0].artworkUrl.contains("600x600bb"))

        val classicJson = """
            {
              "feed": {
                "entry": [
                  {
                    "im:name": { "label": "Blinding Lights" },
                    "im:artist": { "label": "The Weeknd" },
                    "im:image": [
                      { "label": "https://is1-ssl.mzstatic.com/image/thumb/55x55bb.jpg" },
                      { "label": "https://is1-ssl.mzstatic.com/image/thumb/170x170bb.jpg" }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        val classic = AppleChartFeedParser.classic(classicJson, 10)
        assertEquals(1, classic.size)
        assertEquals("Blinding Lights", classic[0].title)
        assertTrue(classic[0].artworkUrl.contains("600x600bb"))
    }

    @Test
    fun hueSlotsAndAuraMusicColorsProduceValidValues() {
        val slots = dailyTop100HueSlots(listOf("a", "b", "c", "d", "e"))
        assertEquals(5, slots.toSet().size)
        val darkened = AppleMusicArtistColors.pageBackground(0xF0F0F0)
        assertTrue(AppleMusicArtistColors.luminance(darkened) < AppleMusicArtistColors.luminance(0xF0F0F0))
        val alpha = AppleMusicArtistColors.cardFillAlpha(darkened)
        assertTrue(alpha in 0.08f..0.14f)
    }

    @Test
    fun appleMusicAlbumPagePalettePreservesChromaticHueAndNeutralGreys() {
        val purple = appleMusicAlbumPagePalette(0x7B2CBF)
        val (bgH, bgS, bgL) = purple.background.auraMusicToHsl()
        val (_, elevS, elevL) = purple.elevated.auraMusicToHsl()
        val (_, varS, varL) = purple.onBackgroundVariant.auraMusicToHsl()
        val (accH, accS, accL) = purple.accent.auraMusicToHsl()
        assertTrue("Purple bg hue should stay violet, got $bgH", bgH in 255f..290f)
        assertTrue("Purple accent hue should stay violet, got $accH", accH in 255f..290f)
        assertEquals(0.13f, bgL, 0.02f)
        assertEquals(0.22f, elevL, 0.02f)
        assertTrue(bgS in 0.22f..0.66f)
        assertTrue(elevS in 0.20f..0.64f)
        assertTrue(varS in 0.22f..0.54f)
        assertEquals(0.80f, varL, 0.03f)
        assertTrue(accS >= 0.53f)
        assertTrue(accL in 0.60f..0.80f)

        val grey = appleMusicAlbumPagePalette(0x808080)
        assertTrue("Neutral grey bg should stay neutral", grey.background.auraMusicToHsl().second < 0.01f)
        assertTrue("Neutral grey variant should stay neutral", grey.onBackgroundVariant.auraMusicToHsl().second < 0.01f)
        assertTrue("Neutral grey accent should stay neutral", grey.accent.auraMusicToHsl().second < 0.01f)
        assertEquals(0.13f, grey.background.auraMusicToHsl().third, 0.02f)
        assertEquals(0.22f, grey.elevated.auraMusicToHsl().third, 0.02f)
    }
}
