package com.luc4n3x.levyra.domain

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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

    @Test
    fun loadThatCrossesACountryChangeIsRepeatedOrDropped() = runBlocking {
        fun switchingOnce(vararg regions: String): suspend () -> String {
            var calls = 0
            return {
                if (calls++ == 0) regions.forEach(LevyraMusicRegion::apply)
                "${LevyraMusicRegion.selectedId}-$calls"
            }
        }
        val inItaly = { LevyraMusicRegion.selectedId == "it" }

        LevyraMusicRegion.apply("it")
        assertEquals("it-2", LevyraMusicRegion.loadWhile(inItaly, switchingOnce("fr", "it")))
        assertNull(LevyraMusicRegion.loadWhile(inItaly, switchingOnce("fr")))

        LevyraMusicRegion.apply("it")
        val switchedRightAfterTheCheck = { inItaly().also { LevyraMusicRegion.apply("fr") } }
        assertNull(LevyraMusicRegion.loadWhile(switchedRightAfterTheCheck) { LevyraMusicRegion.selectedId })
    }
}
