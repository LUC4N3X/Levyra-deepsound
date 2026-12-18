package com.luc4n3x.levyra.ui.components

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.roundToInt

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

    private fun press(
        value: Float,
        now: Long,
        step: Float,
        direction: Int = 1,
        key: String = "first",
        seek: Boolean = true
    ): Float {
        val target = keyAdjustedValue(burst.base(key, now, value, step), direction, step, 0f..200f)!!
        burst.record(key, now, target, seek && target >= 200f)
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
    fun aRejectedPressAtTheEdgeDropsTheStaleTarget() {
        assertEquals(52.5f, press(50f, now = 1_000L, step = 2.5f, seek = false), 0f)
        assertNull(keyAdjustedValue(burst.base("first", 1_100L, 200f, 2.5f), 1, 2.5f, 0f..200f))
        assertEquals(197.5f, press(200f, now = 1_200L, step = 2.5f, direction = -1, seek = false), 0f)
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
    fun aPointerEditInsideTheBurstRangeBecomesTheNewStart() {
        assertEquals(52.5f, press(50f, now = 1_000L, step = 2.5f), 0f)
        burst.onPointer(pointerEvent(pressed = false))
        assertEquals(55f, press(50f, now = 1_100L, step = 2.5f), 0f)
        burst.onPointer(pointerEvent(pressed = true))
        assertEquals(50.5f, press(48f, now = 1_200L, step = 2.5f), 0f)
    }

    @Test
    fun slowPressesAlwaysMoveARoundedSlider() {
        val crossfade = slowPresses(0f, 0f..12f, minimum = 1f) { it.roundToInt().toFloat() }
        assertEquals(listOf(1f, 2f, 3f), crossfade)
        val playbackBuffer = slowPresses(0.5f, 0.5f..2f, minimum = 0.1f) { (it * 10f).roundToInt() / 10f }
        assertEquals(listOf(0.6f, 0.7f, 0.8f), playbackBuffer)
    }

    @Test
    fun aWideSliderKeepsItsProportionalStep() {
        assertEquals(2.5f, keyAdjustStep(0f..100f, minimum = 0f), 0f)
        assertEquals(2.5f, keyAdjustStep(0f..100f, minimum = 1f), 0f)
    }

    private fun slowPresses(
        start: Float,
        range: ClosedFloatingPointRange<Float>,
        minimum: Float,
        round: (Float) -> Float
    ): List<Float> {
        val step = keyAdjustStep(range, minimum)
        var value = start
        return List(3) { index ->
            val now = 1_000L * (index + 1)
            val target = keyAdjustedValue(burst.base("slider", now, value, step), 1, step, range)!!
            burst.record("slider", now, target, restarts = false)
            value = round(target)
            value
        }
    }

    private fun pointerEvent(pressed: Boolean) = PointerEvent(
        listOf(
            PointerInputChange(
                id = PointerId(0L),
                uptimeMillis = 0L,
                position = Offset.Zero,
                pressed = pressed,
                previousUptimeMillis = 0L,
                previousPosition = Offset.Zero,
                previousPressed = false,
                isInitiallyConsumed = false
            )
        )
    )

    @Test
    fun aTrackThatRestartsIgnoresTheSeekTargetNearItsEnd() {
        press(190f, now = 1_000L, step = 10f)
        assertEquals(10f, press(0f, now = 1_100L, step = 10f), 0f)
    }

    @Test
    fun aRestartAfterABurstToTheEndStepsFromTheRestartedPosition() {
        var value = 0f
        repeat(4) { value = press(value, now = 1_000L + it * 100L, step = 50f) }
        assertEquals(200f, value, 0f)
        assertEquals(0f, burst.base("first", 1_400L, 0f, 50f), 0f)
    }

    @Test
    fun aBurstThatReachesTheEndStepsFromTheRestartedPosition() {
        assertEquals(100f, press(0f, now = 1_000L, step = 100f), 0f)
        assertEquals(200f, press(0f, now = 1_100L, step = 100f), 0f)
        assertEquals(0f, burst.base("first", 1_200L, 0f, 100f), 0f)
    }

    @Test
    fun aPagerKeepsItsTargetAtTheLastPage() {
        assertEquals(200f, press(100f, now = 1_000L, step = 100f, seek = false), 0f)
        assertEquals(100f, press(100f, now = 1_100L, step = 100f, direction = -1, seek = false), 0f)
    }

    @Test
    fun aShortTrackRestartStepsFromTheRestartedPosition() {
        assertEquals(100f, press(0f, now = 1_000L, step = 100f), 0f)
        assertEquals(200f, press(100f, now = 1_100L, step = 100f), 0f)
        assertEquals(0f, burst.base("first", 1_200L, 0f, 100f), 0f)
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
