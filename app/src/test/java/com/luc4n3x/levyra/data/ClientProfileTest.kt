package com.luc4n3x.levyra.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientProfileTest {
    private val direct = ClientProfile(
        clientName = "VISIONOS",
        clientVersion = "1.0",
        label = "visionOS",
        userAgent = "test",
        android = false,
        delayMs = 0L,
        tier = 0,
        requiresPoToken = false
    )

    @Test
    fun poTokenOverrideMovesTheClientToTheSharedVisitor() {
        assertTrue(direct.usesDirectVisitor)
        assertFalse(direct.copy(requiresPoToken = true).usesDirectVisitor)
    }

    @Test
    fun otherClientsNeverUseTheDirectVisitor() {
        assertFalse(direct.copy(clientName = "IOS").usesDirectVisitor)
    }
}
