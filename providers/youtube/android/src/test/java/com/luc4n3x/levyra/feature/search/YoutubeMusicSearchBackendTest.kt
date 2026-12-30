package com.luc4n3x.levyra.feature.search

import com.luc4n3x.levyra.data.ArtistRepository
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.YoutubeMusicResilienceClient
import com.luc4n3x.levyra.data.YoutubeMusicTransport
import com.luc4n3x.levyra.data.YoutubeMusicTransportResponse
import com.luc4n3x.levyra.domain.SearchFilter
import com.luc4n3x.levyra.domain.SearchResults
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.providers.LevyraProviderRouter
import com.luc4n3x.levyra.feature.providers.YoutubeMusicCatalogProvider
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeMusicSearchBackendTest {
    private val official = track("official", "Artist")
    private val upload = track("upload", "Someone's channel")

    @Test
    fun officialSongsReplaceUploadsWhenTheMusicCatalogFails() {
        val results = overview(catalog = REFUSED) { musicOnly -> listOf(if (musicOnly) official else upload) }

        assertEquals(listOf(official), results.songs)
        assertEquals(official, results.topTrack)
        assertTrue(results.videos.isEmpty())
    }

    @Test
    fun ordinaryUploadsAreShownAsVideosAndNeverAsSongs() {
        val results = overview(catalog = NO_RESULTS) { musicOnly -> if (musicOnly) emptyList() else listOf(upload) }

        assertTrue(results.songs.isEmpty())
        assertEquals(listOf(upload), results.videos)
    }

    @Test
    fun aFailedFallbackIsAnErrorAndNotAnEmptyResult() {
        listOf(REFUSED, NO_RESULTS).forEach { catalog ->
            assertThrows(IOException::class.java) {
                overview(catalog) { throw IOException("offline") }
            }
        }
    }

    @Test
    fun aSearchThatFindsNothingAnywhereIsEmpty() {
        assertTrue(overview(NO_RESULTS) { emptyList() }.isEmpty)
    }

    @Test
    fun androidAutoPlaysTheOriginalSongWhenTheMusicCatalogFails() {
        val cover = track("cover", "Another singer")
        val results = androidAuto(REFUSED) { musicOnly -> if (musicOnly) listOf(cover, official) else listOf(upload) }

        assertEquals(listOf(official, cover), results.songs)
        assertTrue(results.videos.isEmpty())
    }

    @Test
    fun androidAutoKeepsUploadsAmongTheVideos() {
        val results = androidAuto(REFUSED) { musicOnly -> if (musicOnly) emptyList() else listOf(upload) }

        assertTrue(results.songs.isEmpty())
        assertEquals(listOf(upload), results.videos)
    }

    @Test
    fun androidAutoReportsAFailedSearch() {
        assertThrows(IOException::class.java) { androidAuto(REFUSED) { throw IOException("offline") } }
    }

    @Test
    fun everySectionReportsARefusedRequest() {
        val backend = backend(repository(REFUSED) { emptyList() })

        SearchFilter.entries.filterNot { it == SearchFilter.All }.forEach { filter ->
            assertThrows(filter.name, IOException::class.java) {
                runBlocking { backend.section(filter, "dana winner", "en", "") }
            }
        }
    }

    @Test
    fun everySectionAcceptsARealEmptyAnswer() = runBlocking {
        val backend = backend(repository(NO_RESULTS) { emptyList() })

        SearchFilter.entries.forEach { filter ->
            assertTrue(filter.name, backend.section(filter, "zzqx", "en", "").isEmpty)
        }
    }

    private fun overview(
        catalog: YoutubeMusicTransportResponse,
        extractor: (musicOnly: Boolean) -> List<Track>
    ): SearchResults = runBlocking { backend(repository(catalog, extractor)).overview("dana winner", "en") }

    private fun androidAuto(
        catalog: YoutubeMusicTransportResponse,
        extractor: (musicOnly: Boolean) -> List<Track>
    ): SearchResults = runBlocking { repository(catalog, extractor).searchForAndroidAuto("song - artist", "en") }

    private fun backend(repository: YoutubeMusicRepository) = YoutubeMusicSearchBackend(
        repository = repository,
        artistRepository = ArtistRepository(repository),
        providerRouter = LevyraProviderRouter(listOf(YoutubeMusicCatalogProvider(repository)), emptyList()),
        localCandidateSource = { emptyList() },
        playableTrack = { true }
    )

    private fun repository(
        catalog: YoutubeMusicTransportResponse,
        extractor: (musicOnly: Boolean) -> List<Track>
    ): YoutubeMusicRepository {
        val repository = object : YoutubeMusicRepository() {
            override fun searchYoutubeExtractor(query: String, limit: Int, musicOnly: Boolean) = extractor(musicOnly)
        }
        YoutubeMusicRepository::class.java.getDeclaredField("resilienceClient").apply { isAccessible = true }.set(
            repository,
            YoutubeMusicResilienceClient(
                null,
                "test-key",
                "1.0",
                transport = YoutubeMusicTransport { request ->
                    if (request.profile.clientName in setOf("WEB_REMIX", "ANDROID_MUSIC")) catalog else ORDINARY_YOUTUBE
                }
            )
        )
        return repository
    }

    private fun track(id: String, artist: String) = Track(
        id = id, title = "Song", artist = artist, album = "", durationMs = 180_000L, streamUrl = "",
        videoUrl = "https://www.youtube.com/watch?v=$id", thumbnailUrl = "", largeThumbnailUrl = "",
        source = "YouTube Music", moodTags = emptySet(), energy = 50, vocal = 50, replayScore = 0, cacheScore = 0,
        accentStart = 0, accentEnd = 0
    )

    private companion object {
        val REFUSED = YoutubeMusicTransportResponse(403, "blocked", 10L)
        val ORDINARY_YOUTUBE = YoutubeMusicTransportResponse(
            200,
            """{"contents":{"videoRenderer":{"videoId":"upload","title":{"runs":[{"text":"Song"}]}}}}""",
            10L
        )
        val NO_RESULTS = YoutubeMusicTransportResponse(
            200,
            """{"contents":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[
                {"messageRenderer":{"text":{"runs":[{"text":"No results"}]}}}]}}]}}}""",
            10L
        )
    }
}
