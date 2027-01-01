package com.luc4n3x.levyra.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistOfficialVideosTest {
    private val repository = ArtistRepository(YoutubeMusicRepository())

    @Test
    fun `the full list comes first and only official videos are kept`() {
        val list = JSONObject("""{"contents":[${row("dGR65RWwzg8", "First Song (Official Video)", "OMV")},${row("aaaaaaaaaaa", "Fan edit", "UGC")}]}""")
        val page = JSONObject("""{"contents":[${card("dGR65RWwzg8", "First Song", "OMV")},${card("5NPBIwQyPWE", "Second Song", "OMV")}]}""")

        val videos = repository.officialVideosOf(list, page, "Example Artist")

        assertEquals(listOf("dGR65RWwzg8", "5NPBIwQyPWE"), videos.map { it.id })
        assertEquals("First Song (Official Video)", videos.first().title)
    }

    @Test
    fun `an artist page without the full list still gives its videos`() {
        val page = JSONObject("""{"contents":[${card("5NPBIwQyPWE", "Second Song", "OMV")}]}""")

        assertEquals(listOf("5NPBIwQyPWE"), repository.officialVideosOf(null, page, "Example Artist").map { it.id })
        assertEquals(emptyList<String>(), repository.officialVideosOf(null, JSONObject(), "Example Artist").map { it.id })
    }

    private fun watch(id: String, type: String) =
        """{"watchEndpoint":{"videoId":"$id","watchEndpointMusicSupportedConfigs":{"watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_$type"}}}}"""

    private fun card(id: String, title: String, type: String) =
        """{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"$title"}]},"navigationEndpoint":${watch(id, type)}}}"""

    private fun row(id: String, title: String, type: String): String {
        val titleColumn = """{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$title","navigationEndpoint":${watch(id, type)}}]}}}"""
        val artistColumn = """{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Example Artist"}]}}}"""
        return """{"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"$id"},"flexColumns":[$titleColumn,$artistColumn]}}"""
    }
}
