package com.luc4n3x.levyra.data

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamProbeVerdictTest {
    @Test
    fun partialMediaResponseIsConfirmed() {
        assertEquals(StreamProbeVerdict.Confirmed, classifyStreamProbeResponse(206, "audio/webm", 32))
        assertEquals(StreamProbeVerdict.Confirmed, classifyStreamProbeResponse(200, "", 1))
    }

    @Test
    fun serverRejectionsAreRejected() {
        assertEquals(StreamProbeVerdict.Forbidden, classifyStreamProbeResponse(403, "text/html", 32))
        listOf(404, 410, 416, 302).forEach { code ->
            assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(code, "audio/webm", 32))
        }
    }

    @Test
    fun rateLimitsAndServerErrorsAreTemporarilyUnavailable() {
        listOf(429, 500, 502, 503, 504).forEach { code ->
            assertEquals(StreamProbeVerdict.Unavailable, classifyStreamProbeResponse(code, "text/html", 32))
        }
    }

    @Test
    fun errorPagesAndEmptyBodiesAreRejected() {
        assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(200, "text/html; charset=utf-8", 32))
        assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(206, "Application/JSON", 32))
        assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(206, "audio/mp4", 0))
    }

    @Test
    fun timeoutsAndTransientTransportErrorsAreInconclusive() {
        listOf(
            SocketTimeoutException("timeout"),
            UnknownHostException("rr1.googlevideo.com"),
            IOException("unexpected end of stream"),
            SSLHandshakeException("connection reset during handshake")
        ).forEach { error ->
            assertEquals(error.toString(), StreamProbeVerdict.Inconclusive, streamProbeFailureVerdict(error))
        }
    }

    @Test
    fun networkPolicyViolationsAndProgrammingErrorsAreRejected() {
        val untrusted = SSLHandshakeException("untrusted").apply { initCause(CertificateException("bad chain")) }
        listOf(
            UnknownServiceException("CLEARTEXT communication not permitted"),
            SSLPeerUnverifiedException("pin mismatch"),
            untrusted,
            IllegalArgumentException("bad url")
        ).forEach { error ->
            assertEquals(error.toString(), StreamProbeVerdict.Rejected, streamProbeFailureVerdict(error))
        }
    }

    @Test
    fun recentProbesExpireAfterTtl() {
        var now = 1_000L
        val probes = RecentStreamProbes(ttlMs = 60_000L, clock = { now })
        probes.remember("https://a", StreamProbeVerdict.Confirmed, SCOPE)
        probes.remember("https://slow", StreamProbeVerdict.Inconclusive, SCOPE)
        assertEquals(StreamProbeVerdict.Confirmed, probes.recall("https://a", SCOPE))
        assertEquals(StreamProbeVerdict.Inconclusive, probes.recall("https://slow", SCOPE))
        now += 60_001L
        assertNull(probes.recall("https://a", SCOPE))
        assertNull(probes.recall("https://slow", SCOPE))
        assertNull(probes.recall("https://b", SCOPE))
    }

    @Test
    fun clockGoingBackwardsDropsTheVerdict() {
        var now = 10_000L
        val probes = RecentStreamProbes(clock = { now })
        probes.remember("https://a", StreamProbeVerdict.Confirmed, SCOPE)
        now = 5_000L
        assertNull(probes.recall("https://a", SCOPE))
    }

    @Test
    fun networkProxyOrSessionChangeDropsTheVerdict() {
        val probes = RecentStreamProbes(clock = { 0L })
        probes.remember("https://a", StreamProbeVerdict.Inconclusive, "1:4:100")
        assertNull(probes.recall("https://a", "1:4:200"))
        assertNull(probes.recall("https://a", "1:4:100"))
        probes.remember("https://b", StreamProbeVerdict.Confirmed, "1:4:100")
        assertNull(probes.recall("https://b", "2:4:100"))
        probes.remember("https://c", StreamProbeVerdict.Confirmed, "1:4:100")
        assertNull(probes.recall("https://c", "1:5:100"))
    }

    @Test
    fun rejectionOrPlaybackFailureClearsEarlierVerdict() {
        val probes = RecentStreamProbes(clock = { 0L })
        probes.remember("https://a", StreamProbeVerdict.Confirmed, SCOPE)
        probes.remember("https://a", StreamProbeVerdict.Rejected, SCOPE)
        assertNull(probes.recall("https://a", SCOPE))
        probes.remember("https://b", StreamProbeVerdict.Inconclusive, SCOPE)
        probes.forget("https://b")
        assertNull(probes.recall("https://b", SCOPE))
    }

    @Test
    fun recentProbesStayBounded() {
        val probes = RecentStreamProbes(maxEntries = 2, clock = { 0L })
        probes.remember("https://a", StreamProbeVerdict.Confirmed, SCOPE)
        probes.remember("https://b", StreamProbeVerdict.Confirmed, SCOPE)
        probes.remember("https://c", StreamProbeVerdict.Inconclusive, SCOPE)
        assertNull(probes.recall("https://a", SCOPE))
        assertEquals(StreamProbeVerdict.Confirmed, probes.recall("https://b", SCOPE))
        assertEquals(StreamProbeVerdict.Inconclusive, probes.recall("https://c", SCOPE))
    }

    @Test
    fun probeReadsTheStreamTailWhenContentLengthIsKnown() {
        val base = "https://rr1---sn-test.googlevideo.com/videoplayback?itag=251"
        assertEquals("bytes=5948518-5956709", streamProbeRange("$base&clen=5956710"))
        assertEquals("bytes=0-8191", streamProbeRange("$base&clen=8192"))
        assertEquals("bytes=0-8191", streamProbeRange(base))
        assertEquals("bytes=0-8191", streamProbeRange("$base&clen=unknown"))
        assertEquals("bytes=0-8191", streamProbeRange("not a url"))
    }

    @Test
    fun selectionMovesPastStreamsTheServerRejects() = runBlocking {
        val blocked = mutableListOf<String>()
        val picked = firstPlayableSelection(
            select = { STREAMS.firstOrNull { it !in blocked } },
            probe = { url ->
                if (url == STREAMS.first()) StreamProbeVerdict.Rejected else StreamProbeVerdict.Inconclusive
            },
            block = { blocked += it }
        )
        assertEquals(STREAMS[1], picked)
        assertEquals(STREAMS.take(1), blocked)
    }

    @Test
    fun streamAnswering503IsNotBlockedAndPlaysOnTheNextAttempt() = runBlocking {
        val blocked = mutableListOf<String>()
        val probes = RecentStreamProbes(clock = { 0L })
        val statusCodes = ArrayDeque(listOf(503, 206))
        suspend fun attempt() = firstPlayableSelection(
            select = { STREAMS.firstOrNull { it !in blocked } },
            probe = { url ->
                probes.recall(url, SCOPE) ?: classifyStreamProbeResponse(statusCodes.removeFirst(), "video/mp4", 32)
                    .also { probes.remember(url, it, SCOPE) }
            },
            block = { blocked += it }
        )
        assertNull(attempt())
        assertEquals(STREAMS.first(), attempt())
        assertEquals(emptyList<String>(), blocked)
    }

    @Test
    fun audioModeMovesPastRefusedStreamsToTheFirstPlayableOne() = runBlocking {
        val verdicts = mapOf(
            STREAMS[0] to StreamProbeVerdict.Rejected,
            STREAMS[1] to StreamProbeVerdict.Unavailable,
            STREAMS[2] to StreamProbeVerdict.Confirmed
        )
        val picked = firstPlayableAudio(STREAMS, stopAtFirstFailure = false, urlOf = { it }, probe = { verdicts.getValue(it) })
        assertEquals(STREAMS[2], picked?.second)
    }

    @Test
    fun forbiddenAudioStopsAskingTheSameClientInEveryMode() = runBlocking {
        listOf(true, false).forEach { stopAtFirstFailure ->
            val probed = mutableListOf<String>()
            val picked = firstPlayableAudio(STREAMS, stopAtFirstFailure, urlOf = { it }) { url ->
                probed += url
                StreamProbeVerdict.Forbidden
            }
            assertNull(picked)
            assertEquals(STREAMS.take(1), probed)
        }
    }

    @Test
    fun videoModeAsksOnlyOnceWhenTheSessionIsRefused() = runBlocking {
        listOf(StreamProbeVerdict.Rejected, StreamProbeVerdict.Unavailable).forEach { verdict ->
            val probed = mutableListOf<String>()
            val picked = firstPlayableAudio(STREAMS, stopAtFirstFailure = true, urlOf = { it }) { url ->
                probed += url
                verdict
            }
            assertNull(picked)
            assertEquals(STREAMS.take(1), probed)
        }
    }

    @Test
    fun blockedOrExpiredAudioIsSkippedWithoutARequest() = runBlocking {
        val probed = mutableListOf<String>()
        val picked = firstPlayableAudio(
            STREAMS,
            stopAtFirstFailure = true,
            urlOf = { url -> url.takeIf { it != STREAMS.first() } }
        ) { url ->
            probed += url
            StreamProbeVerdict.Inconclusive
        }
        assertEquals(STREAMS[1], picked?.second)
        assertEquals(listOf(STREAMS[1]), probed)
    }

    @Test
    fun videoStreamIsTrustedOnlyWithConfirmedSeparateAudio() = runBlocking {
        suspend fun verdict(muxed: Boolean, audioConfirmed: Boolean) =
            videoStreamVerdict(muxed, audioConfirmed) { StreamProbeVerdict.Rejected }

        assertEquals(StreamProbeVerdict.Confirmed, verdict(muxed = false, audioConfirmed = true))
        assertEquals(StreamProbeVerdict.Rejected, verdict(muxed = false, audioConfirmed = false))
        assertEquals(StreamProbeVerdict.Rejected, verdict(muxed = true, audioConfirmed = true))
    }

    @Test
    fun selectionGivesUpAfterABoundedNumberOfRejections() = runBlocking {
        val blocked = mutableListOf<String>()
        val picked = firstPlayableSelection(
            select = { STREAMS.firstOrNull { it !in blocked } },
            probe = { StreamProbeVerdict.Rejected },
            block = { blocked += it }
        )
        assertNull(picked)
        assertEquals(STREAMS.take(MAX_STREAM_SELECTION_PROBES), blocked)
    }

    private companion object {
        val STREAMS = listOf("https://v/1080", "https://v/720", "https://v/480", "https://v/360")
        const val SCOPE = "1:1:1"
    }
}
