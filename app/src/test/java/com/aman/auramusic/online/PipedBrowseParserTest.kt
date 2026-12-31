package com.aman.auramusic.online

import com.aman.auramusic.online.network.piped.BrowseItemKind
import com.aman.auramusic.online.network.piped.BrowseSectionItem
import com.aman.auramusic.online.network.piped.BrowseShelf
import com.aman.auramusic.online.network.piped.CategoryBrowsePage
import com.aman.auramusic.online.network.piped.previewArtwork
import com.aman.auramusic.online.network.piped.PipedService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PipedBrowseParserTest {

    private val pipedService = PipedService()

    @Test fun previewPrefersArtistsThenFirstCollectionAcrossShelves() {
        fun item(kind: BrowseItemKind, art: String) = BrowseSectionItem(kind, art, art, "", art)
        val page = CategoryBrowsePage("Browse", listOf(
            BrowseShelf("A", listOf(item(BrowseItemKind.ARTIST, " "), item(BrowseItemKind.SONG, "song"))),
            BrowseShelf("B", listOf(item(BrowseItemKind.ALBUM, "album"), item(BrowseItemKind.PLAYLIST, "playlist")))
        ))
        assertEquals("album", page.previewArtwork())
        val artist = BrowseShelf("C", listOf(item(BrowseItemKind.ARTIST, "artist")))
        assertEquals("artist", page.copy(shelves = page.shelves + artist).previewArtwork())
        assertEquals(null, page.copy(shelves = emptyList()).previewArtwork())
    }

    @Test
    fun parseMoodAndGenresExtractsColorsEndpointsAndDeduplicates() {
        val json = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "gridRenderer": {
                              "items": [
                                {
                                  "musicNavigationButtonRenderer": {
                                    "buttonText": { "runs": [{ "text": "Relax" }] },
                                    "solid": { "leftStripeColor": 4280315273 },
                                    "clickCommand": {
                                      "browseEndpoint": { "browseId": "FEmusic_moods_and_genres_category", "params": "abc" }
                                    }
                                  }
                                },
                                {
                                  "musicNavigationButtonRenderer": {
                                    "buttonText": { "runs": [{ "text": "Relax Duplicate" }] },
                                    "solid": { "leftStripeColor": 4280315273 },
                                    "clickCommand": {
                                      "browseEndpoint": { "browseId": "FEmusic_moods_and_genres_category", "params": "abc" }
                                    }
                                  }
                                },
                                {
                                  "musicNavigationButtonRenderer": {
                                    "buttonText": { "runs": [{ "text": "Commute" }] },
                                    "solid": { "leftStripeColor": 10845829 },
                                    "clickCommand": {
                                      "browseEndpoint": { "browseId": "FEmusic_moods_and_genres_category", "params": "xyz" }
                                    }
                                  }
                                }
                              ]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val categories = pipedService.parseMoodAndGenres(json)
        assertEquals(2, categories.size)
        assertEquals("Relax", categories[0].title)
        assertEquals("abc", categories[0].params)
        assertEquals("Commute", categories[1].title)
        // Ensures alpha byte is forced opaque even if leftStripeColor omits it
        assertEquals(0xFF000000L, categories[1].colorArgb and 0xFF000000L)
    }

    @Test
    fun parseCategoryBrowsePageParsesGridCarouselAndListShelves() {
        val json = """
            {
              "header": {
                "musicHeaderRenderer": {
                  "title": { "runs": [{ "text": "Focus" }] }
                }
              },
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [
                            {
                              "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": { "runs": [{ "text": "Featured Playlists" }] }
                                  }
                                },
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": { "runs": [{ "text": "Deep Focus" }] },
                                      "subtitle": { "runs": [{ "text": "YouTube Music" }] },
                                      "navigationEndpoint": {
                                        "browseEndpoint": {
                                          "browseId": "VLPL123",
                                          "browseEndpointContextSupportedConfigs": {
                                            "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_PLAYLIST" }
                                          }
                                        }
                                      },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": { "thumbnails": [{ "url": "https://img.example/pl.jpg" }] }
                                        }
                                      }
                                    }
                                  },
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": { "runs": [{ "text": "Artist One" }] },
                                      "subtitle": { "runs": [{ "text": "Artist" }] },
                                      "navigationEndpoint": {
                                        "browseEndpoint": {
                                          "browseId": "UCartist1",
                                          "browseEndpointContextSupportedConfigs": {
                                            "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ARTIST" }
                                          }
                                        }
                                      },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": { "thumbnails": [{ "url": "https://img.example/ar.jpg" }] }
                                        }
                                      }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "itemSectionRenderer": {
                                "contents": [{
                                  "musicShelfRenderer": {
                                    "title": { "runs": [{ "text": "Top Songs" }] },
                                    "contents": [{
                                      "musicResponsiveListItemRenderer": {
                                        "playlistItemData": { "videoId": "vid001" },
                                        "flexColumns": [
                                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Calm Rain" }] } } },
                                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Ambient Co • 3:20" }] } } }
                                        ],
                                        "thumbnail": {
                                          "musicThumbnailRenderer": {
                                            "thumbnail": { "thumbnails": [{ "url": "https://img.example/song.jpg" }] }
                                          }
                                        }
                                      }
                                    }]
                                  }
                                }]
                              }
                            }
                          ]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val page = pipedService.parseCategoryBrowsePage(json)
        assertEquals("Focus", page.title)
        assertEquals(2, page.shelves.size)
        assertEquals("Featured Playlists", page.shelves[0].title)
        assertEquals(BrowseItemKind.PLAYLIST, page.shelves[0].items[0].kind)
        assertEquals("ytmusic:VLPL123", page.shelves[0].items[0].playlist?.id)
        assertEquals(BrowseItemKind.ARTIST, page.shelves[0].items[1].kind)
        assertEquals("Top Songs", page.shelves[1].title)
        assertEquals(BrowseItemKind.SONG, page.shelves[1].items[0].kind)
        assertEquals("vid001", page.shelves[1].items[0].song?.id)
        assertTrue(page.shelves[1].items[0].song?.durationSeconds == 200L)
    }
}
