package com.luc4n3x.levyra.ui.components

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LevyraKeyAdjustTest {
    @Test
    fun keysMoveOnlyAlongTheControlAxis() {
        assertEquals(1, keyAdjustDirection(Key.DirectionRight, vertical = false, reversed = false))
        assertEquals(-1, keyAdjustDirection(Key.DirectionLeft, vertical = false, reversed = false))
        assertEquals(0, keyAdjustDirection(Key.DirectionUp, vertical = false, reversed = false))
        assertEquals(1, keyAdjustDirection(Key.DirectionUp, vertical = true, reversed = false))
        assertEquals(0, keyAdjustDirection(Key.DirectionRight, vertical = true, reversed = false))
        assertEquals(-1, keyAdjustDirection(Key.DirectionRight, vertical = false, reversed = true))
    }

    @Test
    fun valuesStayInRangeAndReportNothingAtTheEdge() {
        assertEquals(0.6f, keyAdjustedValue(0.5f, 1, 0.1f, 0f..1f)!!, 0.0001f)
        assertEquals(1f, keyAdjustedValue(0.95f, 1, 0.1f, 0f..1f)!!, 0.0001f)
        assertNull(keyAdjustedValue(1f, 1, 0.1f, 0f..1f))
        assertNull(keyAdjustedValue(0f, -1, 0.1f, 0f..1f))
    }

    @Test
    fun quickPressesContinueFromTheLastTargetOnTheSameTrack() {
        val burst = KeyAdjustBurst()
        assertNull(burst.valueFor("first", 1_000L))
        burst.record("first", 1_000L, 0.4f)
        assertEquals(0.4f, burst.valueFor("first", 1_899L)!!, 0f)
        assertNull(burst.valueFor("first", 1_900L))
    }

    @Test
    fun aNewTrackIgnoresTheSeekTargetOfThePreviousOne() {
        val burst = KeyAdjustBurst()
        burst.record("first", 1_000L, 1f)
        assertNull(burst.valueFor("second", 1_100L))
    }

    @Test
    fun ringFollowsCapsulesAndCapsTheCornerOnLargeSurfaces() {
        assertEquals(24f, focusRingRadius(48f, capsuleLimit = 72f, maxRadius = 20f), 0f)
        assertEquals(20f, focusRingRadius(200f, capsuleLimit = 72f, maxRadius = 20f), 0f)
    }
}
