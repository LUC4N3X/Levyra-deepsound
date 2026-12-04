package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YoutubeRateLimitCooldownTest {
    @Test
    fun retryAfterAcceptsSecondsAndHttpDates() {
        assertEquals(120_000L, parseRetryAfterMs("120"))
        assertEquals(0L, parseRetryAfterMs("0"))
        assertEquals(86_400_000L, parseRetryAfterMs("999999999"))
        assertEquals(30_000L, parseRetryAfterMs("Thu, 01 Jan 1970 00:00:30 GMT", nowWallMs = 0L))
        assertEquals(0L, parseRetryAfterMs("Thu, 01 Jan 1970 00:00:30 GMT", nowWallMs = 60_000L))
        assertNull(parseRetryAfterMs(null))
        assertNull(parseRetryAfterMs("-5"))
        assertNull(parseRetryAfterMs("soon"))
    }

    @Test
    fun backoffDoublesHonoursRetryAfterAndIsCapped() {
        var now = 0L
        val cooldown = YoutubeRateLimitCooldown(clock = { now }, minBackoffMs = 5_000L, maxBackoffMs = 60_000L)
        cooldown.onRateLimited(null, "net")
        assertEquals(5_000L, cooldown.remainingMs("net"))
        now = 5_000L
        assertEquals(0L, cooldown.remainingMs("net"))
        cooldown.onRateLimited(null, "net")
        assertEquals(10_000L, cooldown.remainingMs("net"))
        cooldown.onRateLimited("40", "net")
        assertEquals(40_000L, cooldown.remainingMs("net"))
        cooldown.onRateLimited("3600", "net")
        assertEquals(60_000L, cooldown.remainingMs("net"))
    }

    @Test
    fun successResetsAndNetworkChangeIgnoresOldCooldown() {
        var now = 0L
        val cooldown = YoutubeRateLimitCooldown(clock = { now })
        cooldown.onRateLimited("30", "wifi")
        assertEquals(30_000L, cooldown.remainingMs("wifi"))
        assertEquals(0L, cooldown.remainingMs("cellular"))
        cooldown.onRateLimited(null, "cellular")
        assertEquals(5_000L, cooldown.remainingMs("cellular"))
        cooldown.onSuccess("wifi")
        assertEquals(5_000L, cooldown.remainingMs("cellular"))
        cooldown.onSuccess("cellular")
        assertEquals(0L, cooldown.remainingMs("cellular"))
        cooldown.onRateLimited(null, "cellular")
        assertEquals(5_000L, cooldown.remainingMs("cellular"))
    }
}
