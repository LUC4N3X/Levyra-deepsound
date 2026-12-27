package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogControllerArtistPreviewTest {
    private val artist = CollectionRef("UCartist", "Artist", url = "https://www.youtube.com/channel/UCartist", kind = CollectionKind.ARTIST)

    @Test fun theArtistPageIsShownWhileItsFullSectionsAreStillLoading() = withBlockedSections { controller, sections ->
        controller.openCollection(artist)

        val shown = withTimeout(5_000) { controller.collection.first { it.artist != null } }
        assertTrue(shown.loading)
        assertEquals("Song", shown.artist?.tracks?.single()?.title)

        sections.countDown()
        val complete = withTimeout(5_000) { controller.collection.first { it.artist != null && !it.loading } }
        assertEquals(listOf("First", "Second"), complete.artist?.albums?.map { it.title })
    }

    @Test fun anEarlyArtistPageStillReloadsWhenItsLoadWasInterrupted() = withBlockedSections { controller, _ ->
        controller.openCollection(artist)
        withTimeout(5_000) { controller.collection.first { it.artist != null } }
        controller.pushCollectionHistory()
        controller.showTracks(CollectionRef("other", "Other", url = "", kind = CollectionKind.PLAYLIST), emptyList())

        assertTrue(controller.back())

        assertTrue(controller.collection.value.loading)
        assertEquals("UCartist", controller.collection.value.ref?.id)
    }

    @Test fun artistActionsReachEverySongBeyondTheOnesShownWhenAPageFailsOnce() = withBlockedSections { controller, sections ->
        controller.openCollection(artist)
        val early = withTimeout(5_000) { controller.collection.first { it.artist != null } }
        sections.countDown()

        val remaining = withTimeout(5_000) { controller.remainingArtistTracks(requireNotNull(early.artist)) }

        assertEquals((1..120).map { "Deep cut $it" }, remaining.map { it.title })
    }

    private fun withBlockedSections(block: suspend (CatalogController, CountDownLatch) -> Unit) = runBlocking {
        val directory = Files.createTempDirectory("levyra-artist-preview-test")
        val sections = CountDownLatch(1)
        val failedOnce = AtomicBoolean()
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val failed = request.contains("\"continuation\":\"next\"") && failedOnce.compareAndSet(false, true)
            val body = if (request.contains("UCartist")) {
                ARTIST_PAGE
            } else {
                sections.await(10, TimeUnit.SECONDS)
                when {
                    request.contains("VLsongs") -> songPage("musicPlaylistShelfRenderer", listOf(song("video", "Song")) + deepCuts(1..60), "next")
                    request.contains("\"continuation\":\"next\"") -> songPage("musicPlaylistShelfContinuation", deepCuts(61..120), "")
                    else -> """{"contents":[${album("MPREfirst", "First")},${album("MPREsecond", "Second")}]}"""
                }
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(if (failed) 503 else 200).message("OK").body(body.toResponseBody()).build()
        }.build()
        try {
            block(
                CatalogController(
                    scope,
                    CatalogRepository(musicClient = client),
                    LibraryStore(JsonFileStore(directory.resolve("library.json"), LibraryData.serializer(), ::LibraryData))
                ),
                sections
            )
        } finally {
            sections.countDown()
            scope.coroutineContext.job.cancelAndJoin()
            directory.toFile().deleteRecursively()
        }
    }

    private companion object {
        fun album(id: String, title: String) =
            """{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"$title"}]},"subtitle":{"runs":[{"text":"Album • 2024"}]},
                "navigationEndpoint":{"browseEndpoint":{"browseId":"$id"}}}}"""

        fun song(id: String, title: String) = """{"musicResponsiveListItemRenderer":{
            "playlistItemData":{"videoId":"$id"},
            "flexColumns":[
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$title"}]}}},
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist"}]}}}
            ]
        }}"""

        fun deepCuts(numbers: IntRange) = numbers.map { song("deep$it", "Deep cut $it") }

        fun songPage(container: String, songs: List<String>, next: String): String {
            val shelf = """{"$container":{"contents":[${songs.joinToString(",")}],
                "continuations":[{"nextContinuationData":{"continuation":"$next"}}]}}"""
            return if (container.endsWith("Continuation")) """{"continuationContents":$shelf}""" else """{"contents":$shelf}"""
        }

        val ARTIST_PAGE = """{"header":{"musicImmersiveHeaderRenderer":{
            "title":{"runs":[{"text":"Artist"}]},
            "monthlyListenerCount":{"runs":[{"text":"4.2M monthly listeners"}]}
        }},"contents":[{"musicShelfRenderer":{
            "title":{"runs":[{"text":"Top songs"}]},
            "bottomEndpoint":{"browseEndpoint":{"browseId":"VLsongs"}},
            "contents":[${song("video", "Song")}]
        }},{"musicCarouselShelfRenderer":{
            "header":{"musicCarouselShelfBasicHeaderRenderer":{
                "title":{"runs":[{"text":"Album","navigationEndpoint":{"browseEndpoint":{"browseId":"MPADalbums","params":"all"}}}]}
            }},
            "contents":[${album("MPREfirst", "First")}]
        }}]}"""
    }
}
