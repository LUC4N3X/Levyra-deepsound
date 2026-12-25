package com.luc4n3x.levyra.desktop.core.stream

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeStreamNetworkPolicyTest {
    @Test
    fun acceptsOnlyStrictGooglevideoHttpsTargets() {
        assertTrue(YoutubeStreamNetworkPolicy.isAllowedUrl("https://r1.googlevideo.com/videoplayback".toHttpUrl()))
        assertTrue(YoutubeStreamNetworkPolicy.isAllowedUrl("https://googlevideo.com/videoplayback".toHttpUrl()))
        assertFalse(YoutubeStreamNetworkPolicy.isAllowedUrl("http://r1.googlevideo.com/videoplayback".toHttpUrl()))
        assertFalse(YoutubeStreamNetworkPolicy.isAllowedUrl("https://user:pass@r1.googlevideo.com/videoplayback".toHttpUrl()))
        assertFalse(YoutubeStreamNetworkPolicy.isAllowedUrl("https://googlevideo.com:444/videoplayback".toHttpUrl()))
        assertFalse(YoutubeStreamNetworkPolicy.isAllowedUrl("https://googlevideo.com.example.test/videoplayback".toHttpUrl()))
        assertFalse(YoutubeStreamNetworkPolicy.isAllowedUrl("https://127.0.0.1/videoplayback".toHttpUrl()))
    }

    @Test
    fun rejectsNonPublicDestinations() {
        assertFalse(YoutubeStreamNetworkPolicy.isPublicInternetAddress(InetAddress.getByName("127.0.0.1")))
        assertFalse(YoutubeStreamNetworkPolicy.isPublicInternetAddress(InetAddress.getByName("10.0.0.1")))
        assertFalse(YoutubeStreamNetworkPolicy.isPublicInternetAddress(InetAddress.getByName("100.64.0.1")))
        assertFalse(YoutubeStreamNetworkPolicy.isPublicInternetAddress(InetAddress.getByName("2001:db8::1")))
        assertTrue(YoutubeStreamNetworkPolicy.isPublicInternetAddress(InetAddress.getByName("8.8.8.8")))
    }

    @Test
    fun probeRejectsRedirectBeforeConnectingOutsideTheValidatedHost() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/audio") { exchange ->
            exchange.responseHeaders.add("Location", "https://example.com/private")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/audio"
            val verified = probeDirectAudioUrlFast(
                url = url,
                client = OkHttpClient.Builder().followRedirects(false).build(),
                isFresh = { true },
                isAllowed = { it.host == "127.0.0.1" }
            )

            assertEquals(StreamProbeVerdict.Rejected, verified)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun probeTransportFailureIsInconclusiveNotRejected() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        val port = server.address.port
        server.stop(0)
        val verdict = probeDirectAudioUrlFast(
            url = "http://127.0.0.1:$port/audio",
            client = OkHttpClient.Builder().connectTimeout(500, java.util.concurrent.TimeUnit.MILLISECONDS).build(),
            isFresh = { true },
            isAllowed = { it.host == "127.0.0.1" }
        )

        assertEquals(StreamProbeVerdict.Inconclusive, verdict)
    }

    @Test
    fun probeForbiddenResponseIsReportedAsForbidden() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/audio") { exchange ->
            exchange.sendResponseHeaders(403, -1)
            exchange.close()
        }
        server.start()
        try {
            val verdict = probeDirectAudioUrlFast(
                url = "http://127.0.0.1:${server.address.port}/audio",
                client = OkHttpClient.Builder().followRedirects(false).build(),
                isFresh = { true },
                isAllowed = { it.host == "127.0.0.1" }
            )

            assertEquals(StreamProbeVerdict.Forbidden, verdict)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun probeReadsOnlyTheStreamTail() {
        val ranges = mutableListOf<String>()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/audio") { exchange ->
            ranges += exchange.requestHeaders.getFirst("Range")
            exchange.sendResponseHeaders(206, 32)
            exchange.responseBody.use { it.write(ByteArray(32)) }
        }
        server.start()
        try {
            listOf("?clen=5956710", "?clen=4000", "").forEach { query ->
                val verdict = probeDirectAudioUrlFast(
                    url = "http://127.0.0.1:${server.address.port}/audio$query",
                    client = OkHttpClient(),
                    isFresh = { true },
                    isAllowed = { it.host == "127.0.0.1" }
                )
                assertEquals(StreamProbeVerdict.Confirmed, verdict)
            }
            assertEquals(listOf("bytes=5948518-5956709", "bytes=0-8191", "bytes=0-8191"), ranges)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun probeCleartextPolicyViolationIsRejected() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/audio") { exchange ->
            exchange.sendResponseHeaders(206, 32)
            exchange.responseBody.use { it.write(ByteArray(32)) }
        }
        server.start()
        try {
            val verdict = probeDirectAudioUrlFast(
                url = "http://127.0.0.1:${server.address.port}/audio",
                client = OkHttpClient.Builder().connectionSpecs(listOf(okhttp3.ConnectionSpec.MODERN_TLS)).build(),
                isFresh = { true },
                isAllowed = { it.host == "127.0.0.1" }
            )

            assertEquals(StreamProbeVerdict.Rejected, verdict)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun probeFailureClassificationSeparatesTransientFromPolicy() {
        assertEquals(StreamProbeVerdict.Inconclusive, streamProbeFailureVerdict(java.net.SocketTimeoutException()))
        assertEquals(StreamProbeVerdict.Rejected, streamProbeFailureVerdict(javax.net.ssl.SSLPeerUnverifiedException("pin")))
        assertEquals(StreamProbeVerdict.Rejected, streamProbeFailureVerdict(IllegalStateException("bad")))
    }
}
