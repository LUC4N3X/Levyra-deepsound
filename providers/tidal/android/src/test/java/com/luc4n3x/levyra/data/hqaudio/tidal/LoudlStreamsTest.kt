package com.luc4n3x.levyra.data.hqaudio.tidal

import com.luc4n3x.levyra.data.hqaudio.FlacStreamInfo
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LoudlStreamsTest {
    private val served = mutableListOf<Request>()
    private var now = 1_000_000L
    private val streams = LoudlStreams { now }
    private var respond: (Request) -> Pair<Int, String> = { 200 to "audio" }
    private val client = OkHttpClient.Builder().addInterceptor(streams).addInterceptor { chain ->
        val request = chain.request().also(served::add)
        val (code, body) = respond(request)
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("test")
            .body(body.toResponseBody("application/octet-stream".toMediaType())).build()
    }.build()

    private fun grant(id: String, parts: Int = 4, expiresAt: Long = 2_000L) = LoudlFixtures.grant(id, parts, expiresAt)

    private fun fetch(index: Int) = client.newCall(Request.Builder().url(LoudlStreams.segmentUrl("tidal:42", index)).build()).execute().use { it.code }

    @Test
    fun everySegmentCarriesItsOwnCredentials() {
        streams.register("42", LoudlGrant.parse(grant("tidal:42")))
        assertEquals(200, fetch(2))
        val sent = served.single()
        assertEquals("/api/download/tidal:42/segment/2", sent.url.encodedPath)
        assertEquals("key-tidal-42-2", sent.url.queryParameter("v"))
        assertEquals("Bearer token-tidal-42-2", sent.header("Authorization"))
    }

    @Test
    fun expiredSessionIsRenewedOnceAndKeepsItsAddress() {
        streams.register("42", LoudlGrant.parse(grant("tidal:42")))
        now = 1_995_000L
        respond = { if (it.url.encodedPath == "/api/download") 200 to grant("second", expiresAt = 9_000L) else 200 to "audio" }
        assertEquals(200, fetch(1))
        assertEquals(200, fetch(3))
        assertEquals(1, served.count { it.url.encodedPath == "/api/download" })
        assertEquals("https://tidal.com/track/42", served.first().url.queryParameter("url"))
        assertEquals("Bearer token-second-3", served.last().header("Authorization"))
    }

    @Test
    fun everyLoudlRequestIdentifiesTheApp() {
        now = 1_995_000L
        respond = { if (it.url.encodedPath == "/api/download") 200 to grant("tidal:42", expiresAt = 9_000L) else 200 to "audio" }
        streams.register("42", LoudlGrant.parse(grant("tidal:42")))
        listOf(LoudlStreams.warmupUrl, LoudlStreams.prepareUrl("42"), LoudlStreams.segmentUrl("tidal:42", 1)).forEach { url ->
            client.newCall(Request.Builder().url(url).header("User-Agent", "okhttp/5.5.1").build()).execute().close()
        }
        client.newCall(Request.Builder().url("https://api.tidal.com/v1/tracks/1").build()).execute().close()
        assertEquals(listOf("/robots.txt", "/api/download", "/api/download", "/api/download/tidal:42/segment/1"), served.dropLast(1).map { it.url.encodedPath })
        served.dropLast(1).forEach { assertEquals(LoudlStreams.USER_AGENT, it.header("User-Agent")) }
        assertNull(served.last().header("User-Agent"))
        assertEquals("LevyraPlayer/1.13 Desktop Music", LoudlStreams.USER_AGENT)
    }

    @Test
    fun goneSegmentRenewsTheSessionAndRetries() {
        streams.register("42", LoudlGrant.parse(grant("tidal:42")))
        respond = {
            when {
                it.url.encodedPath == "/api/download" -> 200 to grant("second")
                it.url.pathSegments[2] == "tidal:42" -> 410 to ""
                else -> 200 to "audio"
            }
        }
        assertEquals(200, fetch(1))
        assertEquals(3, served.size)
    }

    @Test
    fun changedOrUnknownSessionsFail() {
        assertThrows(IOException::class.java) { fetch(1) }
        streams.register("42", LoudlGrant.parse(grant("tidal:42")))
        assertThrows(IOException::class.java) { fetch(9) }
        now = 1_995_000L
        respond = { 200 to grant("second", parts = 5) }
        assertThrows(IOException::class.java) { fetch(1) }
        respond = { 503 to "" }
        assertThrows(IOException::class.java) { fetch(1) }
    }

    @Test
    fun forgottenSessionIsRebuiltFromItsTrack() {
        respond = { if (it.url.encodedPath == "/api/download") 200 to grant("tidal:42") else 200 to "audio" }
        assertEquals(200, fetch(1))
        assertEquals(200, fetch(2))
        assertEquals("https://tidal.com/track/42", served.first().url.queryParameter("url"))
        assertEquals(1, served.count { it.url.encodedPath == "/api/download" })
        served.clear()
        listOf("other", "tidal:abc").forEach { id ->
            assertThrows(IOException::class.java) {
                client.newCall(Request.Builder().url(LoudlStreams.segmentUrl(id, 1)).build()).execute()
            }
        }
        assertEquals(0, served.size)
    }

    @Test
    fun onlySignedRequestsRefuseRedirects() {
        val base = OkHttpClient()
        val signed = streams.signedClient(base)
        assertFalse(signed.followRedirects)
        assertFalse(signed.followSslRedirects)
        assertTrue(base.followRedirects)
        assertTrue(streams in signed.interceptors)
        assertFalse(streams in base.interceptors)
    }

    @Test
    fun otherDestinationsNeverReceiveCredentials() {
        streams.register("42", LoudlGrant.parse(grant("tidal:42")))
        listOf("https://loudl.top.example.com/api/download/tidal:42/segment/1", "https://api.tidal.com/v1/tracks/1").forEach { url ->
            client.newCall(Request.Builder().url(url).build()).execute().close()
        }
        served.forEach { assertNull(it.header("Authorization")) }
    }

    @Test
    fun manifestTimelineMatchesTheRealSampleCount() {
        val grant = LoudlGrant.parse(grant("tidal:42", parts = 46))
        val manifest = TidalDashManifest.fromLoudl(grant, FlacStreamInfo(44_100, 2, 16, 7_887_690L), 176_128L)
        assertEquals(45, manifest.segmentCount)
        assertEquals(178_859L, manifest.durationMs)
        assertEquals(manifest, TidalDashManifest.parse(manifest.toMpd()))
        assertEquals(LoudlStreams.segmentUrl("tidal:42", 45), manifest.segmentUrls().last())
        assertThrows(IllegalArgumentException::class.java) {
            TidalDashManifest.fromLoudl(grant, FlacStreamInfo(44_100, 2, 16, 7_887_690L), 100_000L)
        }
    }

    @Test
    fun malformedGrantsAreRejected() {
        listOf(
            "{}",
            grant("tidal:42").replace("segments", "file"),
            grant("tidal:42").replace("\"container\":\"flac\"", "\"container\":\"mp4\""),
            grant("../tidal"),
            grant("tidal:42").replace("token-tidal-42-1", "bad\\ntoken")
        ).forEach { body -> assertThrows(Exception::class.java) { LoudlGrant.parse(body) } }
    }
}

internal object LoudlFixtures {
    fun grant(id: String, parts: Int, expiresAt: Long): String {
        fun list(kind: String) = (0 until parts).joinToString(",", "[", "]") { "\"$kind-${id.replace(':', '-')}-$it\"" }
        return """{"id":"$id","expiresAt":$expiresAt,"source":{"container":"flac","approxBytes":21852567},"transport":{"type":"segments","tokens":${list("token")},"cacheKeys":${list("key")}}}"""
    }
}
