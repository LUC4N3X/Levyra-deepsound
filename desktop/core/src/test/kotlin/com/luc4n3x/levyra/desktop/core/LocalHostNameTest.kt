package com.luc4n3x.levyra.desktop.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class LocalHostNameTest {

    @Test
    fun hostNameIsReadableWithoutTheMulticastSuffix() {
        val name = localHostName()

        assertNotNull(name)
        assertFalse(name!!.endsWith(".local"))
    }
}
