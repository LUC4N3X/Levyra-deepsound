package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeMusicChartPageParserTest {

    @Test
    fun selectsTheFirstChartPlaylistCarousel() {
        assertEquals("PL_TOP_ITALY", YoutubeMusicChartPageParser.firstPlaylistId(chartPage))
    }

    @Test
    fun ignoresNonPlaylistCarouselsBeforeCharts() {
        assertEquals("PL_TOP_ITALY", YoutubeMusicChartPageParser.firstPlaylistId(chartPage))
    }

    @Test
    fun stripsTheYoutubeMusicVirtualListPrefix() {
        assertEquals("PL_TOP_ITALY", YoutubeMusicChartPageParser.firstPlaylistId(chartPage))
    }

    @Test
    fun picksTheTopHundredMusicVideosPlaylistFromTheVideoShelf() {
        val page = """
            {"contents":{"musicCarouselShelfRenderer":{"contents":[
              ${videoCard("Trending 20 Italy", "VLOLAK5uy_trending")},
              ${videoCard("Daily Top Music Videos - Italy", "VLPL_daily")},
              ${videoCard("Top 100 Music Videos Italy", "VLPL_top_videos")}
            ]}}}
        """.trimIndent()
        assertEquals("PL_top_videos", YoutubeMusicChartPageParser.topMusicVideosPlaylistId(page))
    }

    @Test
    fun countryWithoutVideoChartReturnsEmpty() {
        val page = """{"contents":{"musicCarouselShelfRenderer":{"contents":[${videoCard("Top artists", "VLPL_artists")}]}}}"""
        assertEquals("", YoutubeMusicChartPageParser.topMusicVideosPlaylistId(page))
        assertEquals("", YoutubeMusicChartPageParser.topMusicVideosPlaylistId("""{"responseContext":{}}"""))
        assertEquals("", YoutubeMusicChartPageParser.topMusicVideosPlaylistId("not json"))
    }

    @Test
    fun readsViewCountsFromTheQueueBylineAndIgnoresLikes() {
        val body = """
            {"queueDatas":[
              {"content":{"playlistPanelVideoRenderer":{"videoId":"a","longBylineText":{"runs":[{"text":"Band"},{"text":" • "},{"text":"1.4B views"},{"text":" • "},{"text":"9M likes"}]}}}},
              {"content":{"playlistPanelVideoRenderer":{"videoId":"b","longBylineText":{"runs":[{"text":"Solo • 17K likes"}]}}}},
              {"content":{"playlistPanelVideoRenderer":{"videoId":"c","longBylineText":{"runs":[{"text":"Duo • 1 view"}]}}}}
            ]}
        """.trimIndent()
        assertEquals(mapOf("a" to 1_400_000_000L, "c" to 1L), YoutubeMusicChartPageParser.queueViewCounts(body))
        assertEquals(emptyMap<String, Long>(), YoutubeMusicChartPageParser.queueViewCounts("not json"))
    }

    private fun videoCard(title: String, browseId: String): String = """
        {"musicTwoRowItemRenderer":{
          "title":{"runs":[{"text":"$title"}]},
          "navigationEndpoint":{"browseEndpoint":{"browseId":"$browseId"}}
        }}
    """.trimIndent()

    @Test
    fun malformedOrUnsupportedPayloadReturnsEmpty() {
        assertEquals("", YoutubeMusicChartPageParser.firstPlaylistId("not json"))
        assertEquals("", YoutubeMusicChartPageParser.firstPlaylistId("""{"contents":{}}"""))
    }

    private val chartPage = """
        {
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "musicCarouselShelfRenderer": {
                              "contents": [
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": {
                                      "runs": [
                                        {
                                          "text": "Album popolari",
                                          "navigationEndpoint": {
                                            "browseEndpoint": {
                                              "browseId": "MPREb_album"
                                            }
                                          }
                                        }
                                      ]
                                    }
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "musicCarouselShelfRenderer": {
                              "contents": [
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": {
                                      "runs": [
                                        {
                                          "text": "Daily Top Music Videos - Italy",
                                          "navigationEndpoint": {
                                            "browseEndpoint": {
                                              "browseId": "VLPL_TOP_ITALY"
                                            }
                                          }
                                        }
                                      ]
                                    }
                                  }
                                },
                                {
                                  "musicTwoRowItemRenderer": {
                                    "navigationEndpoint": {
                                      "browseEndpoint": {
                                        "browseId": "VLPL_SECONDARY"
                                      }
                                    }
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          }
        }
    """.trimIndent()
}
