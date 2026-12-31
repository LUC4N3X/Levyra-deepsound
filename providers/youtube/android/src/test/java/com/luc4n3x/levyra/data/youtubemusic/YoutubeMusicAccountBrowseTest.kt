package com.luc4n3x.levyra.data.youtubemusic

import com.luc4n3x.levyra.data.YoutubeMusicPlaylistPageParser
import com.luc4n3x.levyra.domain.LevyraMusicRegion
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeMusicAccountBrowseTest {
    @After
    fun resetRegion() = LevyraMusicRegion.apply(LevyraMusicRegion.AUTO)

    @Test
    fun signedInHomeAsksForTheChosenCountryAndKeepsTheDefaultWithoutOne() {
        assertEquals("en" to "US", homeRequestLocale(LevyraMusicRegion.AUTO))
        assertEquals("en" to "IT", homeRequestLocale("it"))
        assertEquals("en" to "FR", homeRequestLocale("fr"))
    }

    private fun homeRequestLocale(regionId: String): Pair<String, String> {
        LevyraMusicRegion.apply(regionId)
        val client = YoutubeMusicAccountClient()
            .browsePayload("FEmusic_home", "en", "", "", youtubeMusicHomeCountry("en"))
            .getJSONObject("context").getJSONObject("client")
        return client.getString("hl") to client.getString("gl")
    }

    @Test
    fun readsAuthenticatedTwoColumnSecondaryTrackShelf() {
        val root = JSONObject("""{
            "contents": {"twoColumnBrowseResultsRenderer": {
                "tabs": [{"tabRenderer": {"content": {"sectionListRenderer": {"contents": []}}}}],
                "secondaryContents": {"sectionListRenderer": {"contents": [{"musicPlaylistShelfRenderer": {
                    "contents": [${rendererItem("PRIVATE_TRACK")}],
                    "continuations": [{"nextContinuationData": {"continuation": "PRIVATE_NEXT"}}]
                }}]}}
            }}
        }""")
        assertEquals(listOf("PRIVATE_TRACK"), rendererVideoIds(root))
        assertEquals("PRIVATE_NEXT", YoutubeMusicPlaylistPageParser.continuation(root))
    }

    @Test
    fun emptyPersonalPlaylistNeverIncludesRecommendedSongsOrTheirContinuation() {
        val root = JSONObject("""{
            "contents": {"singleColumnBrowseResultsRenderer": {"tabs": [{"tabRenderer": {"content": {
                "sectionListRenderer": {"contents": [
                    {"musicPlaylistShelfRenderer": {"contents": []}},
                    {"musicCarouselShelfRenderer": {"contents": [${rendererItem("RECOMMENDATION")}],
                        "continuations": [{"nextContinuationData": {"continuation": "RECOMMENDED_NEXT"}}]}}
                ]}
            }}}]}}
        }""")
        assertEquals(emptyList<String>(), rendererVideoIds(root))
        assertEquals("", YoutubeMusicPlaylistPageParser.continuation(root))
    }

    private fun rendererItem(id: String): String = JSONObject().put("musicResponsiveListItemRenderer",
        JSONObject().put("playlistItemData", JSONObject().put("videoId", id))).toString()

    private fun rendererVideoIds(root: JSONObject): List<String> = YoutubeMusicPlaylistPageParser.renderers(root)
        .map { it.getJSONObject("playlistItemData").getString("videoId") }
}
