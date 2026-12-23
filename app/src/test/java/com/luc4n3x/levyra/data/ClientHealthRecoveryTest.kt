package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientHealthRecoveryTest {
    private val nowMs = 1_000_000L

    @Test
    fun clientComingBackFromAnOutageRecoversWithinTwentyAcceptedStreams() {
        var health = ClientHealth(failures = 59)
        repeat(20) { health = accepted(health) }
        assertTrue("score=${health.score}", health.score >= 50.0)
    }

    @Test
    fun clientThatTimesOutEveryOtherTrackStaysBehindASteadyOne() {
        var flaky = ClientHealth()
        var steady = ClientHealth()
        repeat(200) {
            flaky = timedOut(accepted(flaky))
            steady = accepted(steady)
            assertTrue("score=${flaky.score}", flaky.score < 55.0)
        }
        assertTrue("score=${flaky.score}", flaky.score > 45.0)
        assertTrue("score=${steady.score}", steady.score > 99.0)
    }

    @Test
    fun rejectedStreamsNeverShortenTheFailureHistory() {
        var health = ClientHealth(failures = 59)
        repeat(20) { health = rejected(resolved(health)) }
        assertEquals(79, health.failures)
        assertEquals(20, health.successes)
    }

    @Test
    fun acceptedStreamLeavesAShortHistoryUntouched() {
        val health = ClientHealth(successes = 30, failures = 10)
        assertEquals(health, clientHealthAfterAcceptedStream(health))
    }

    @Test
    fun acceptedStreamHalvesBothCountersAndKeepsEveryOtherField() {
        val before = ClientHealth(
            successes = 300,
            failures = 100,
            consecutiveFailures = 2,
            averageLatencyMs = 320L,
            blockedUntilMs = 42L,
            canRecoverAtLowQuality = true,
            updatedAtMs = 100L
        )
        assertEquals(before.copy(successes = 150, failures = 50), clientHealthAfterAcceptedStream(before))
    }

    @Test
    fun firstAcceptedStreamAfterAnOutageKeepsItsSuccess() {
        val health = accepted(ClientHealth(failures = 59))
        assertEquals(1, health.successes)
        assertEquals(29, health.failures)
    }

    @Test
    fun rejectedStreamBlocksTheClientAndOffersOneLowQualityRecovery() {
        val health = rejected(resolved(ClientHealth()))
        assertEquals(1, health.consecutiveFailures)
        assertEquals(nowMs + 120_000L, health.blockedUntilMs)
        assertTrue(health.canRecoverAtLowQuality)
        assertFalse(rejected(health, allowLowQualityRecovery = false).canRecoverAtLowQuality)
    }

    @Test
    fun timeoutCountsAsFailureWithoutBlockingTheClient() {
        val before = resolved(ClientHealth())
        assertEquals(before.copy(failures = 1), timedOut(before))
    }

    @Test
    fun clientFailuresBlockLongerAsTheyRepeat() {
        fun failed(health: ClientHealth?, reason: String) =
            clientHealthAfterFailure(health, nowMs, 400L, YoutubeClientFailureScope.CLIENT, reason, true)

        val streak = generateSequence(failed(null, "Player response vuota")) { failed(it, "Player response vuota") }
        assertEquals(
            listOf(0L, 25_000L, 25_000L, 120_000L),
            streak.take(4).map { it.blockedUntilMs - nowMs }.toList()
        )
        listOf("HTTP 403", "HTTP 410", "HTTP 429", "Sign in to continue", "Login required").forEach { reason ->
            val blocked = failed(null, reason)
            assertEquals(reason, nowMs + 600_000L, blocked.blockedUntilMs)
            assertFalse(reason, blocked.canRecoverAtLowQuality)
        }
    }

    private fun resolved(health: ClientHealth) =
        clientHealthAfterResolvedStream(health, nowMs, latencyMs = 3_000L)

    private fun accepted(health: ClientHealth) = clientHealthAfterAcceptedStream(resolved(health))

    private fun timedOut(health: ClientHealth) =
        clientHealthAfterFailure(health, nowMs, null, YoutubeClientFailureScope.TRANSIENT, "timeout", true)

    private fun rejected(health: ClientHealth, allowLowQualityRecovery: Boolean = true) =
        clientHealthAfterFailure(
            health,
            nowMs,
            null,
            YoutubeClientFailureScope.CLIENT,
            "Stream non valido o URL scaduto",
            allowLowQualityRecovery
        )
}
