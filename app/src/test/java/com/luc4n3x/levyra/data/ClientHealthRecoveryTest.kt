package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientHealthRecoveryTest {
    @Test
    fun decay_halvesTheFailureCount() {
        assertEquals(29, ClientHealthRecovery.decayFailuresOnAcceptedStream(59))
        assertEquals(14, ClientHealthRecovery.decayFailuresOnAcceptedStream(29))
        assertEquals(7, ClientHealthRecovery.decayFailuresOnAcceptedStream(14))
        assertEquals(3, ClientHealthRecovery.decayFailuresOnAcceptedStream(7))
        assertEquals(1, ClientHealthRecovery.decayFailuresOnAcceptedStream(3))
        assertEquals(0, ClientHealthRecovery.decayFailuresOnAcceptedStream(1))
    }

    @Test
    fun decay_reachesZeroInAFewAcceptedStreams() {
        var failures = 59
        var accepted = 0
        while (failures > 0) {
            failures = ClientHealthRecovery.decayFailuresOnAcceptedStream(failures)
            accepted++
        }
        assertEquals(6, accepted)
    }

    @Test
    fun decay_keepsZeroAtZero() {
        assertEquals(0, ClientHealthRecovery.decayFailuresOnAcceptedStream(0))
    }

    @Test
    fun confirmedSuccess_decaysFailuresAndKeepsEveryOtherField() {
        val before = ClientHealth(
            successes = 3,
            failures = 59,
            consecutiveFailures = 2,
            averageLatencyMs = 320L,
            blockedUntilMs = 42L,
            canRecoverAtLowQuality = true,
            updatedAtMs = 100L
        )
        val after = ClientHealthRecovery.clientHealthAfterConfirmedSuccess(before, nowMs = 200L)
        assertEquals(29, after.failures)
        assertEquals(3, after.successes)
        assertEquals(2, after.consecutiveFailures)
        assertEquals(320L, after.averageLatencyMs)
        assertEquals(42L, after.blockedUntilMs)
        assertTrue(after.canRecoverAtLowQuality)
        assertEquals(200L, after.updatedAtMs)
    }
}
