package com.luc4n3x.levyra

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMemoryTest {
    private val gib = 1024L * 1024L * 1024L

    @Test
    fun systemLowRamFlagAlwaysCounts() {
        assertTrue(isMemoryConstrained(lowRamDevice = true, television = false, totalMemoryBytes = 8 * gib))
    }

    @Test
    fun televisionsWithTwoGigabytesOrLessAreConstrained() {
        assertTrue(isMemoryConstrained(lowRamDevice = false, television = true, totalMemoryBytes = gib))
        assertTrue(isMemoryConstrained(lowRamDevice = false, television = true, totalMemoryBytes = 1_900L * 1024L * 1024L))
        assertTrue(isMemoryConstrained(lowRamDevice = false, television = true, totalMemoryBytes = CONSTRAINED_TV_MAX_RAM_BYTES))
    }

    @Test
    fun largerTelevisionsAndPhonesKeepTheirBehavior() {
        assertFalse(isMemoryConstrained(lowRamDevice = false, television = true, totalMemoryBytes = 3 * gib))
        assertFalse(isMemoryConstrained(lowRamDevice = false, television = false, totalMemoryBytes = gib))
        assertFalse(isMemoryConstrained(lowRamDevice = false, television = true, totalMemoryBytes = 0L))
    }
}
