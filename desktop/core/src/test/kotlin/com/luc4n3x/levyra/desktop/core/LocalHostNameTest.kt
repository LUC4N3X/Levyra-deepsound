package com.luc4n3x.levyra.desktop.core

import com.luc4n3x.levyra.desktop.core.account.isMac
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test

class LocalHostNameTest {

    @Test
    fun macHostNameIsReadableWithoutTheMulticastSuffix() {
        assumeTrue(isMac)
        val name = localHostName()

        assertNotNull(name)
        assertFalse(name!!.endsWith(".local"))
    }
}
