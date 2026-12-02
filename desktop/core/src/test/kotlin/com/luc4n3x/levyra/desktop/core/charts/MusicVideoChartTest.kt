package com.luc4n3x.levyra.desktop.core.charts

import com.luc4n3x.levyra.desktop.core.catalog.YoutubeMusicArtistPage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicVideoChartTest {

    private fun card(title: String, browseId: String) =
        """{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"$title"}]},"navigationEndpoint":{"browseEndpoint":{"browseId":"$browseId"}}}}"""

    private fun row(id: String, title: String, artist: String, type: String) = """
        {"musicResponsiveListItemRenderer":{
          "playlistItemData":{"videoId":"$id"},
          "flexColumns":[
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$title","navigationEndpoint":{"watchEndpoint":{"videoId":"$id","watchEndpointMusicSupportedConfigs":{"watchEndpointMusicConfig":{"musicVideoType":"$type"}}}}}]}}},
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$artist"}]}}}
          ]
        }}
    """.trimIndent()

    @Test
    fun picksTheTopHundredMusicVideosPlaylist() {
        val page = JSONObject("""{"contents":[${card("Trending 20 Italy", "VLOLAK5uy_t")},${card("Daily Top Music Videos - Italy", "VLPL_daily")},${card("Top 100 Music Videos Italy", "VLPL_top")}]}""")
        assertEquals("PL_top", YoutubeMusicArtistPage.topMusicVideosPlaylistId(page))
    }

    @Test
    fun countryWithoutVideoChartHasNoPlaylist() {
        assertEquals("", YoutubeMusicArtistPage.topMusicVideosPlaylistId(JSONObject("""{"contents":[${card("Top artists", "VLPL_a")}]}""")))
        assertEquals("", YoutubeMusicArtistPage.topMusicVideosPlaylistId(JSONObject("{}")))
    }

    @Test
    fun keepsOfficialMusicVideosFromTheChartPlaylist() {
        val playlist = JSONObject("""{"contents":[${row("v1", "Song", "Artist", "MUSIC_VIDEO_TYPE_OMV")},${row("v2", "Other", "Band", "MUSIC_VIDEO_TYPE_OMV")},${row("v1", "Song", "Artist", "MUSIC_VIDEO_TYPE_OMV")}]}""")
        val videos = YoutubeMusicArtistPage.chartVideos(playlist)
        assertEquals(listOf("v1", "v2"), videos.map { it.id })
        assertEquals("Artist", videos.first().artist)
        assertTrue(videos.all { it.musicVideo })
    }

    @Test
    fun normalizeStripsAccentsAndPunctuation() {
        assertEquals("cafe del mar", MusicVideoChart.normalize("Café  del-Mar!"))
    }
}
