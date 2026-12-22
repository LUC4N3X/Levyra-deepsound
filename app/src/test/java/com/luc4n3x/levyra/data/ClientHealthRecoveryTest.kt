package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientHealthRecoveryTest {
    private fun poisoned(): ClientHealth = ClientHealth(
        successes = 0,
        failures = 59,
        consecutiveFailures = 1,
        averageLatencyMs = 929L,
        blockedUntilMs = 1L
    )

    @Test
    fun decay_halvesFailureCountOnEachSuccess() {
        assertEquals(29, ClientHealthRecovery.decayFailuresOnSuccess(59))
        assertEquals(14, ClientHealthRecovery.decayFailuresOnSuccess(29))
        assertEquals(0, ClientHealthRecovery.decayFailuresOnSuccess(1))
        assertEquals(0, ClientHealthRecovery.decayFailuresOnSuccess(0))
    }

    @Test
    fun score_recoversAboveHealthyBaselineAfterRepeatedSuccesses() {
        var health = poisoned()
        repeat(8) {
            health = health.copy(
                successes = health.successes + 1,
                failures = ClientHealthRecovery.decayFailuresOnSuccess(health.failures),
                consecutiveFailures = 0,
                blockedUntilMs = 0L
            )
        }
        assertTrue(health.score > 50.0)
    }

    @Test
    fun score_staysNegativeForNeverRecoveredClient() {
        assertTrue(poisoned().score < 0.0)
    }

    @Test
    fun expiredBlock_resetsConsecutiveFailuresAndClearsBlock() {
        val normalized = ClientHealthRecovery.normalizeExpiredBlock(
            poisoned().copy(blockedUntilMs = 100L),
            now = 200L
        )

        assertNotNull(normalized)
        assertEquals(0, normalized!!.consecutiveFailures)
        assertEquals(0L, normalized.blockedUntilMs)
        assertEquals(59, normalized.failures)
    }

    @Test
    fun unexpiredBlock_isLeftUntouched() {
        assertNull(ClientHealthRecovery.normalizeExpiredBlock(poisoned().copy(blockedUntilMs = 500L), now = 200L))
    }

    @Test
    fun zeroBlock_isLeftUntouched() {
        assertNull(ClientHealthRecovery.normalizeExpiredBlock(ClientHealth(), now = 200L))
    }
}
