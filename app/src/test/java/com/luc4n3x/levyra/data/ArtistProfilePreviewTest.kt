package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.domain.ArtistProfile
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistProfilePreviewTest {
    private val clients = listOf("mediaClient", "youtubePlayerClient").map { name ->
        LevyraHttpClientFactory::class.java.getDeclaredField(name).apply { isAccessible = true }
    }

    @After
    fun restoreClients() = clients.forEach { it.set(LevyraHttpClientFactory, null) }

    @Test
    fun theArtistPageIsShownWhileThePortraitSearchIsStillRunning() = runBlocking {
        val portraitSearch = CountDownLatch(1)
        respond { path, _ ->
            if (path.endsWith("/search")) {
                portraitSearch.await(10, TimeUnit.SECONDS)
                ARTIST_SEARCH
            } else {
                ARTIST_PAGE
            }
        }
        val preview = CompletableDeferred<ArtistProfile>()
        val profile = async(Dispatchers.IO) {
            ArtistRepository(YoutubeMusicRepository()).profile("UCartist", "Nova Lane") { preview.complete(it) }
        }

        val shown = try {
            withTimeout(5_000) { preview.await() }
        } finally {
            portraitSearch.countDown()
        }

        assertEquals("Song", shown.topSongs.single().title)
        assertEquals("https://example.test/header.jpg", shown.thumbnailUrl)
        assertEquals("https://example.test/portrait.jpg", profile.await()?.thumbnailUrl)
    }

    @Test
    fun aSlowPortraitSearchKeepsTheArtistPhotoWithoutHoldingThePage() = runBlocking {
        val slowSearch = CountDownLatch(1)
        val slowSearchStarted = CompletableDeferred<Unit>()
        respond { path, readTimeoutMs ->
            when {
                !path.endsWith("/search") -> ARTIST_PAGE
                readTimeoutMs < 10_000 -> throw SocketTimeoutException("timeout")
                else -> {
                    slowSearchStarted.complete(Unit)
                    slowSearch.await(10, TimeUnit.SECONDS)
                    ARTIST_SEARCH
                }
            }
        }
        val previews = CopyOnWriteArrayList<ArtistProfile>()
        val profile = async(Dispatchers.IO) {
            ArtistRepository(YoutubeMusicRepository()).profile("UCartist", "Nova Lane") { previews += it }
        }

        try {
            withTimeout(5_000) { slowSearchStarted.await() }
            assertEquals("Song", previews.last().topSongs.single().title)
            assertEquals("https://example.test/header.jpg", previews.last().thumbnailUrl)
        } finally {
            slowSearch.countDown()
        }

        assertEquals("https://example.test/portrait.jpg", profile.await()?.thumbnailUrl)
    }

    @Test
    fun anArtistOpenedByNameIsShownBeforeTheWholeCatalogLoads() = runBlocking {
        respond { path, _ -> if (path.endsWith("/search")) ARTIST_SEARCH else ARTIST_PAGE }
        val previews = mutableListOf<ArtistProfile>()

        val profile = ArtistRepository(YoutubeMusicRepository()).profileFor("Nova Lane") { previews += it }

        assertEquals("UCartist", profile?.browseId)
        assertEquals("UCartist", previews.first().browseId)
        assertEquals("https://example.test/portrait.jpg", previews.first().thumbnailUrl)
    }

    private fun respond(body: (path: String, readTimeoutMs: Int) -> String) {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body(chain.request().url.encodedPath, chain.readTimeoutMillis()).toResponseBody())
                .build()
        }.build()
        LevyraHttpClientFactory.media()
        clients.forEach { it.set(LevyraHttpClientFactory, client) }
    }

    private companion object {
        const val ARTIST_PAGE = """{"header":{"musicImmersiveHeaderRenderer":{
            "title":{"runs":[{"text":"Nova Lane"}]},
            "monthlyListenerCount":{"runs":[{"text":"4.2M monthly listeners"}]},
            "thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.test/header.jpg","width":544,"height":544}]}}}
        }},"contents":{"musicResponsiveListItemRenderer":{
            "overlay":{"watchEndpoint":{"videoId":"video"}},
            "flexColumns":[
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}},
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Nova Lane"}]}}}
            ]
        }}}"""
        const val ARTIST_SEARCH = """{"contents":{"musicResponsiveListItemRenderer":{
            "navigationEndpoint":{"browseEndpoint":{"browseId":"UCartist","browseEndpointContextSupportedConfigs":{
                "browseEndpointContextMusicConfig":{"pageType":"MUSIC_PAGE_TYPE_ARTIST"}}}},
            "thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.test/portrait.jpg","width":120,"height":120}]}}},
            "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Nova Lane"}]}}}]
        }}}"""
    }
}
