package com.luc4n3x.levyra.data.hqaudio.tidal

import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackCandidate
import com.luc4n3x.levyra.data.hqaudio.ProviderHttpResponse
import com.luc4n3x.levyra.data.hqaudio.ProviderSearchOutcome
import com.luc4n3x.levyra.data.hqaudio.ProviderStreamOutcome
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TidalAudioProviderTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test
    fun catalogSearchFinishesWhileStreamingAuthorizationIsStillPending() = runBlocking {
        val streamRequested = CompletableDeferred<Unit>()
        val exchange = TidalExchange { request, _ ->
            when (request.url.host) {
                "hifi.odskyler.com" -> {
                    streamRequested.complete(Unit)
                    awaitCancellation()
                }
                "auth.odskyler.workers.dev" -> response(200, "{\"access_token\":\"synthetic-test-token\",\"expires_in\":3600}")
                "proxy.odskyler.workers.dev" -> response(503, "")
                "api.tidal.com" -> {
                    assertEquals("/v1/search/tracks", request.url.encodedPath)
                    response(200, "{\"items\":[]}")
                }
                else -> error("Unexpected Tidal destination")
            }
        }
        val provider = TidalAudioProvider(temporaryFolder.root, TidalApi(exchange))
        val warming = launch { provider.prewarm() }
        try {
            withTimeout(2_000L) {
                streamRequested.await()
                assertEquals(ProviderSearchOutcome.Found(emptyList()), provider.search("Fluffing a Duck", 1))
                assertTrue(warming.isActive)
            }
        } finally {
            warming.cancelAndJoin()
        }
    }

    @Test
    fun unavailableRelayFallsBackToTheOriginalManifestAndIsSkippedForAWhile() = runBlocking {
        val hosts = mutableListOf<String>()
        val exchange = TidalExchange { request, _ ->
            synchronized(hosts) { hosts += request.url.host }
            if (request.url.host == "proxy.odskyler.workers.dev") {
                response(200, """{"active":[{"status":200,"url":"https://media.odskyler.com"}]}""")
            } else {
                response(503, "")
            }
        }
        val provider = TidalAudioProvider(temporaryFolder.root, TidalApi(exchange))
        repeat(2) { assertTrue(provider.resolveStream(candidate) is ProviderStreamOutcome.Failed) }
        assertEquals(1, hosts.count { it == "loudl.top" })
        assertTrue(hosts.any { it == "hifi.odskyler.com" })
    }

    @Test
    fun stalledRelayYieldsToTheOriginalManifestAndIsSkippedForAWhile() = runBlocking {
        val hosts = mutableListOf<String>()
        val exchange = TidalExchange { request, _ ->
            synchronized(hosts) { hosts += request.url.host }
            when (request.url.host) {
                "loudl.top" -> awaitCancellation()
                "proxy.odskyler.workers.dev" -> response(200, """{"active":[{"status":200,"url":"https://media.odskyler.com"}]}""")
                else -> response(503, "")
            }
        }
        val provider = TidalAudioProvider(temporaryFolder.root, TidalApi(exchange), loudlBudgetMs = 50L)
        withTimeout(5_000L) { repeat(2) { val outcome = provider.resolveStream(candidate); assertTrue("$outcome $hosts", outcome is ProviderStreamOutcome.Failed) } }
        assertEquals(1, hosts.count { it == "loudl.top" })
        assertTrue(hosts.any { it == "hifi.odskyler.com" })
    }

    @Test
    fun callerCancellationDoesNotDisableTheRelay() = runBlocking {
        val relayCalls = AtomicInteger()
        val requested = CompletableDeferred<Unit>()
        val exchange = TidalExchange { request, _ ->
            if (request.url.host != "loudl.top") return@TidalExchange response(503, "")
            if (relayCalls.incrementAndGet() > 1) return@TidalExchange response(503, "")
            requested.complete(Unit)
            awaitCancellation()
        }
        val provider = TidalAudioProvider(temporaryFolder.root, TidalApi(exchange))
        val abandoned = launch { provider.resolveStream(candidate) }
        requested.await()
        abandoned.cancelAndJoin()
        provider.resolveStream(candidate)
        assertEquals(2, relayCalls.get())
    }

    @Test
    fun decodeTimeReadsBothFragmentVersions() {
        val padding = ByteArray(8)
        val tfdt = "tfdt".toByteArray()
        assertEquals(176_128L, TidalPayload.decodeTime(tfdt + byteArrayOf(0, 0, 0, 0, 0, 2, 0xB0.toByte(), 0) + padding))
        assertEquals(176_128L, TidalPayload.decodeTime(padding + tfdt + byteArrayOf(1, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0xB0.toByte(), 0)))
        assertThrows(TidalFailure::class.java) { TidalPayload.decodeTime(ByteArray(64)) }
    }

    private val candidate = AlternativeTrackCandidate(
        providerId = TidalAudioProvider.PROVIDER_ID, providerTrackId = "42", title = "Song", primaryArtists = listOf("Artist"),
        featuredArtists = emptyList(), album = "Album", durationSeconds = 179, explicit = null, isrc = "", mediaToken = "LOSSLESS"
    )

    private fun response(code: Int, payload: String) = ProviderHttpResponse(code, emptyMap(), payload.toByteArray())
}
