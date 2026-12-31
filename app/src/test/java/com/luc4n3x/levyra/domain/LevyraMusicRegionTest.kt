package com.luc4n3x.levyra.domain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LevyraMusicRegionTest {
    @After
    fun restoreAutomaticRegion() = LevyraMusicRegion.apply(LevyraMusicRegion.AUTO)

    @Test
    fun returningToTheSameRegionStillChangesTheRevision() {
        LevyraMusicRegion.apply("it")
        val started = LevyraMusicRegion.revision

        LevyraMusicRegion.apply("it")
        assertEquals(started, LevyraMusicRegion.revision)

        LevyraMusicRegion.apply("fr")
        LevyraMusicRegion.apply("it")
        assertEquals("it", LevyraMusicRegion.selectedId)
        assertNotEquals(started, LevyraMusicRegion.revision)
    }
}
