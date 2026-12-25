package com.luc4n3x.levyra.desktop.core.relay

import com.luc4n3x.levyra.desktop.core.account.KeyedSecretBox
import com.luc4n3x.levyra.desktop.core.account.SecretKeyUnavailable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopRelaySecureStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun aKeyThatComesBackLateNeverReplacesTheSavedIdentity() {
        val file = temporary.root.toPath().resolve("relay.bin")
        val key = ByteArray(32) { it.toByte() }
        DesktopRelaySecureStore(file, KeyedSecretBox { key.copyOf() }).write("identity", "paired")

        var available = false
        val store = DesktopRelaySecureStore(file, KeyedSecretBox { if (available) key.copyOf() else throw SecretKeyUnavailable() })
        assertNull(store.read("identity"))
        available = true
        store.write("identity", "temporary")

        assertEquals("temporary", store.read("identity"))
        assertEquals("paired", DesktopRelaySecureStore(file, KeyedSecretBox { key.copyOf() }).read("identity"))
    }
}
