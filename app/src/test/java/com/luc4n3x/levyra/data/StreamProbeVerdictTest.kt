package com.luc4n3x.levyra.data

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
        listOf(403, 404, 410, 416, 429, 500, 302).forEach { code ->
            assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(code, "audio/webm", 32))
        }
    }

    @Test
    fun errorPagesAndEmptyBodiesAreRejected() {
        assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(200, "text/html; charset=utf-8", 32))
        assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(206, "Application/JSON", 32))
        assertEquals(StreamProbeVerdict.Rejected, classifyStreamProbeResponse(206, "audio/mp4", 0))
    }

    @Test
    fun recentProbesExpireAfterTtl() {
        var now = 1_000L
        val probes = RecentStreamProbes(ttlMs = 60_000L, clock = { now })
        probes.remember("https://a", StreamProbeVerdict.Confirmed)
        probes.remember("https://slow", StreamProbeVerdict.Inconclusive)
        assertEquals(StreamProbeVerdict.Confirmed, probes.recall("https://a"))
        assertEquals(StreamProbeVerdict.Inconclusive, probes.recall("https://slow"))
        now += 60_001L
        assertNull(probes.recall("https://a"))
        assertNull(probes.recall("https://slow"))
        assertNull(probes.recall("https://b"))
    }

    @Test
    fun rejectionIsNeverReusedAndClearsEarlierVerdict() {
        val probes = RecentStreamProbes(clock = { 0L })
        probes.remember("https://a", StreamProbeVerdict.Confirmed)
        probes.remember("https://a", StreamProbeVerdict.Rejected)
        assertNull(probes.recall("https://a"))
    }

    @Test
    fun recentProbesStayBounded() {
        val probes = RecentStreamProbes(maxEntries = 2, clock = { 0L })
        probes.remember("https://a", StreamProbeVerdict.Confirmed)
        probes.remember("https://b", StreamProbeVerdict.Confirmed)
        probes.remember("https://c", StreamProbeVerdict.Inconclusive)
        assertNull(probes.recall("https://a"))
        assertEquals(StreamProbeVerdict.Confirmed, probes.recall("https://b"))
        assertEquals(StreamProbeVerdict.Inconclusive, probes.recall("https://c"))
    }
}
