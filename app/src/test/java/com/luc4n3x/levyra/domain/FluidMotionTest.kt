package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FluidMotionTest {

    @Test
    fun `settle duration is zero at the target and bounded elsewhere`() {
        assertEquals(0, FluidMotion.settleMillis(0f, 5f))
        for (distance in listOf(0.01f, 0.3f, 1f, 4f)) {
            for (velocity in listOf(0f, 0.5f, 3f, 40f, Float.NaN)) {
                val millis = FluidMotion.settleMillis(distance, velocity)
                assertTrue(millis in FluidMotion.MinSettleMillis..FluidMotion.MaxSettleMillis)
            }
        }
    }

    @Test
    fun `a faster release settles sooner`() {
        val slow = FluidMotion.settleMillis(0.6f, 2f)
        val fast = FluidMotion.settleMillis(0.6f, 12f)
        assertTrue(fast < slow)
    }

    @Test
    fun `a resting release scales with the remaining distance`() {
        assertTrue(FluidMotion.settleMillis(0.2f, 0f) < FluidMotion.settleMillis(0.9f, 0f))
    }

    @Test
    fun `easings start at zero and land exactly on one`() {
        assertEquals(0f, FluidMotion.quinticOut(0f), 0.0001f)
        assertEquals(1f, FluidMotion.quinticOut(1f), 0.0001f)
        assertEquals(0f, accelerateDecelerate(0f), 0.0001f)
        assertEquals(1f, accelerateDecelerate(1f), 0.0001f)
        assertEquals(0f, FluidMotion.overshoot(0f), 0.0001f)
        assertEquals(1f, FluidMotion.overshoot(1f), 0.0001f)
        assertTrue((1..9).any { FluidMotion.overshoot(it / 10f) > 1f })
    }

    @Test
    fun `push depth goes from untouched to the measured depth`() {
        assertEquals(1f, FluidMotion.pushDepthScale(0f), 0.0001f)
        assertEquals(FluidMotion.PushDepthScale, FluidMotion.pushDepthScale(1f), 0.0001f)
        assertEquals(1f, FluidMotion.pushDepthAlpha(0f), 0.0001f)
        assertEquals(FluidMotion.PushDepthAlpha, FluidMotion.pushDepthAlpha(1f), 0.0001f)
    }

    @Test
    fun `every entrance style ends at rest`() {
        for (style in ListEntranceStyle.entries) {
            assertEquals(EntranceFrame.Rest, style.frame(1f))
        }
        for (style in ListEntranceStyle.entries.filter { it.custom }) {
            assertTrue(style.frame(0f) != EntranceFrame.Rest)
            assertTrue(style.durationMillis > 0)
        }
        assertEquals(EntranceFrame.Rest, ListEntranceStyle.Default.frame(0f))
        assertEquals(EntranceFrame.Rest, ListEntranceStyle.None.frame(0f))
    }

    @Test
    fun `unknown stored styles fall back to the default entrance`() {
        assertEquals(ListEntranceStyle.Default, ListEntranceStyle.fromStorage(null))
        assertEquals(ListEntranceStyle.Default, ListEntranceStyle.fromStorage("sparkle"))
        for (style in ListEntranceStyle.entries) {
            assertEquals(style, ListEntranceStyle.fromStorage(style.storageValue))
        }
    }

    @Test
    fun `cascade delay is capped after a dozen rows`() {
        val style = ListEntranceStyle.Rise
        assertEquals(0L, FluidMotion.cascadeDelayMillis(0, style))
        assertEquals(
            FluidMotion.cascadeDelayMillis(FluidMotion.MaxCascadeSteps, style),
            FluidMotion.cascadeDelayMillis(200, style)
        )
    }

    @Test
    fun `cover alpha fades across the band`() {
        assertEquals(0f, FluidMotion.coverAlpha(0f, 100f), 0.0001f)
        assertEquals(0.5f, FluidMotion.coverAlpha(50f, 100f), 0.0001f)
        assertEquals(1f, FluidMotion.coverAlpha(500f, 100f), 0.0001f)
        assertEquals(1f, FluidMotion.coverAlpha(10f, 0f), 0.0001f)
    }
}
