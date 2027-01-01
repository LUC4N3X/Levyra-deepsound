package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.viewmodel.isOfficialVideoSource
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistOfficialVideosTest {
    private val repository = ArtistRepository(YoutubeMusicRepository())

    @Test
    fun `the full list comes first and only official videos are kept`() {
        val list = JSONObject("""{"contents":[${row("dGR65RWwzg8", "First Song (Official Video)", "OMV")},${row("aaaaaaaaaaa", "Fan edit", "UGC")}]}""")
        val page = JSONObject("""{"contents":[${card("dGR65RWwzg8", "First Song", "OMV")},${card("5NPBIwQyPWE", "Second Song", "OMV")}]}""")

        val videos = repository.officialVideosOf(list, page, "UCexample", "Example Artist")

        assertEquals(listOf("dGR65RWwzg8", "5NPBIwQyPWE"), videos.map { it.id })
        assertEquals("First Song (Official Video)", videos.first().title)
        assertEquals(List(2) { listOf("UCexample") }, videos.map { it.artistBrowseIds })
    }

    @Test
    fun `an artist page without the full list still gives its videos`() {
        val page = JSONObject("""{"contents":[${card("5NPBIwQyPWE", "Second Song", "OMV")}]}""")

        assertEquals(listOf("5NPBIwQyPWE"), repository.officialVideosOf(null, page, "UCexample", "Example Artist").map { it.id })
        assertEquals(emptyList<String>(), repository.officialVideosOf(null, JSONObject(), "UCexample", "Example Artist").map { it.id })
    }

    @Test
    fun `videos shown as cards belong to the artist whose page lists them`() {
        val list = JSONObject("""{"contents":[${card("dGR65RWwzg8", "First Song", "OMV")}]}""")
        val page = JSONObject("""{"contents":[${card("5NPBIwQyPWE", "Second Song", "OMV")}]}""")

        val videos = repository.officialVideosOf(list, page, "UCexample", "Example Artist")

        assertEquals(listOf("dGR65RWwzg8", "5NPBIwQyPWE"), videos.map { it.id })
        assertEquals(List(2) { listOf("UCexample") }, videos.map { it.artistBrowseIds })
    }

    @Test
    fun `a page video counts as official only for the artist who owns the page`() {
        val page = JSONObject("""{"contents":[${card("5NPBIwQyPWE", "Second Song", "OMV")}]}""")
        val video = repository.officialVideosOf(null, page, "UCexample", "Example Artist").single()
        fun isOfficialFor(artistId: String) =
            isOfficialVideoSource(video.copy(id = "seed", artistBrowseIds = listOf(artistId)), video, upload = null)

        assertTrue(isOfficialFor("UCexample"))
        assertFalse(isOfficialFor("UCother"))
    }

    @Test
    fun `a failed full list keeps the page videos and is asked again`() = runBlocking {
        val more = """{"browseEndpoint":{"browseId":"VLexample","params":"all"}}"""
        val page = JSONObject(
            """{"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Videos"}]},"moreContentButton":{"buttonRenderer":{"navigationEndpoint":$more}}}},"contents":[${card("5NPBIwQyPWE", "Second Song", "OMV")}]}}"""
        )
        val list = JSONObject("""{"contents":[${row("dGR65RWwzg8", "First Song", "OMV")}]}""")
        val answers = ArrayDeque<() -> JSONObject>(listOf({ throw IOException("refused") }, { JSONObject() }, { list }))
        val videos = suspend {
            repository.officialMusicVideos("UCexample", "Example Artist") { id, _ ->
                if (id == "UCexample") page else answers.removeFirst()()
            }.let { found -> found.videos.map { it.id } to found.complete }
        }

        assertEquals(listOf("5NPBIwQyPWE") to false, videos())
        assertEquals(listOf("5NPBIwQyPWE") to false, videos())
        assertEquals(listOf("dGR65RWwzg8", "5NPBIwQyPWE") to true, videos())
        assertEquals(listOf("dGR65RWwzg8", "5NPBIwQyPWE") to true, videos())
    }

    @Test
    fun `a refused artist page is not a complete answer`() = runBlocking {
        val found = repository.officialMusicVideos("UCexample", "Example Artist") { _, _ -> JSONObject() }

        assertEquals(ArtistMusicVideos(emptyList(), complete = false), found)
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
