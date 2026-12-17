package com.luc4n3x.levyra.ui.components

import androidx.compose.foundation.interaction.FocusInteraction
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

    private val burst = KeyAdjustBurst()

    private fun press(value: Float, now: Long, step: Float, direction: Int = 1, key: String = "first"): Float {
        val target = keyAdjustedValue(burst.base(key, now, value, step), direction, step, 0f..200f)!!
        burst.record(key, now, target)
        return target
    }

    @Test
    fun quickPressesContinueFromTheLastTargetOnTheSameTrack() {
        assertEquals(60f, press(50f, now = 1_000L, step = 10f), 0f)
        assertEquals(70f, press(50f, now = 1_100L, step = 10f), 0f)
        assertEquals(60f, press(50f, now = 1_200L, step = 10f, direction = -1), 0f)
        assertEquals(60f, press(50f, now = 2_100L, step = 10f), 0f)
    }

    @Test
    fun aNewTrackIgnoresTheSeekTargetOfThePreviousOne() {
        press(50f, now = 1_000L, step = 10f)
        assertEquals(60f, press(50f, now = 1_100L, step = 10f, key = "second"), 0f)
    }

    @Test
    fun aValueChangedElsewhereRestartsTheBurst() {
        press(50f, now = 1_000L, step = 2.5f)
        assertEquals(22.5f, press(20f, now = 1_100L, step = 2.5f), 0f)
    }

    @Test
    fun aTrackThatRestartsIgnoresTheSeekTargetNearItsEnd() {
        press(190f, now = 1_000L, step = 10f)
        assertEquals(10f, press(0f, now = 1_100L, step = 10f), 0f)
    }

    @Test
    fun aRingCreatedOnAFocusedControlReturnsWithTheNextFocus() {
        val previous = FocusInteraction.Focus()
        val afterExit = focusCountAfter(0, FocusInteraction.Unfocus(previous))
        assertEquals(0, afterExit)
        assertEquals(1, focusCountAfter(afterExit, FocusInteraction.Focus()))
    }

    @Test
    fun ringFollowsCapsulesAndCapsTheCornerOnLargeSurfaces() {
        assertEquals(24f, focusRingRadius(48f, capsuleLimit = 72f, maxRadius = 20f), 0f)
        assertEquals(20f, focusRingRadius(200f, capsuleLimit = 72f, maxRadius = 20f), 0f)
    }
}
