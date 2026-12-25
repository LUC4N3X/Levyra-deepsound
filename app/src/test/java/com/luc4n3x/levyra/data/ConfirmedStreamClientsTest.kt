package com.luc4n3x.levyra.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmedStreamClientsTest {
    private var now = 0L
    private val clients = ConfirmedStreamClients(ttlMs = 600_000L, clock = { now })

    @Test
    fun oneSongNeverEarnsTrustEvenWhenItIsPlayedAgain() {
        assertFalse(clients.confirm(CLIENT, SCOPE, "exempt"))
        assertFalse(clients.confirm(CLIENT, SCOPE, "exempt"))
        assertFalse(clients.isTrusted(CLIENT, SCOPE))
    }

    @Test
    fun aSecondSongEarnsTrustUntilItExpires() {
        clients.confirm(CLIENT, SCOPE, "first")
        now = 200_000L
        assertTrue(clients.confirm(CLIENT, SCOPE, "second"))
        now = 800_000L
        assertTrue(clients.isTrusted(CLIENT, SCOPE))
        now = 800_001L
        assertFalse(clients.isTrusted(CLIENT, SCOPE))
        assertFalse(clients.confirm(CLIENT, SCOPE, "third"))
    }

    @Test
    fun repeatingASongKeepsTrustAlreadyEarned() {
        clients.confirm(CLIENT, SCOPE, "first")
        clients.confirm(CLIENT, SCOPE, "second")
        assertTrue(clients.confirm(CLIENT, SCOPE, "second"))
    }

    @Test
    fun anotherVisitorOrNetworkStartsFromZero() {
        clients.confirm(CLIENT, SCOPE, "first")
        assertFalse(clients.confirm(CLIENT, "1:4:100:other", "second"))
        assertFalse(clients.isTrusted(CLIENT, SCOPE))
    }

    @Test
    fun aRefusedOrFailedSongClearsTrust() {
        clients.confirm(CLIENT, SCOPE, "first")
        clients.confirm(CLIENT, SCOPE, "second")
        clients.forget(CLIENT)
        assertFalse(clients.isTrusted(CLIENT, SCOPE))
        assertFalse(clients.confirm(CLIENT, SCOPE, "third"))
    }

    @Test
    fun clientsEarnTrustSeparately() {
        clients.confirm(CLIENT, SCOPE, "first")
        assertFalse(clients.confirm("ANDROID_VR", SCOPE, "second"))
    }

    private companion object {
        const val CLIENT = "VISIONOS"
        const val SCOPE = "1:4:100:visitor"
    }
}
