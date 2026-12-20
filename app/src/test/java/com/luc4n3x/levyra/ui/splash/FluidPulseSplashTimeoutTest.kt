package com.luc4n3x.levyra.ui.splash

import com.luc4n3x.levyra.domain.animationDurationScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FluidPulseSplashTimeoutTest {
    @Test
    fun slowSpeedsLeaveRoomForTheWholeAnimation() {
        listOf(1f, 2f, 10f).forEach { systemScale ->
            val scale = animationDurationScale(systemScale, speed = 0.5f)
            assertTrue(splashTimeoutMs(scale) > TotalMs * scale)
        }
    }

    @Test
    fun normalAndFastSpeedsKeepTheThreeSecondLimit() {
        assertEquals(3_000L, splashTimeoutMs(1f))
        assertEquals(3_000L, splashTimeoutMs(0.5f))
    }

    @Test
    fun extremeAndInvalidScalesStayBounded() {
        assertEquals(20f, splashDurationScale(100f), 0f)
        assertEquals(20f, splashDurationScale(1e10f), 0f)
        assertEquals(20f, splashDurationScale(Float.MAX_VALUE), 0f)
        assertEquals(1f, splashDurationScale(0f), 0f)
        assertEquals(1f, splashDurationScale(-2f), 0f)
        assertEquals(1f, splashDurationScale(Float.NaN), 0f)
        assertEquals(1f, splashDurationScale(Float.POSITIVE_INFINITY), 0f)
        assertEquals(1f, splashDurationScale(Float.NEGATIVE_INFINITY), 0f)
        assertEquals(30_000L, splashTimeoutMs(20f))
        assertEquals(30_000L, splashTimeoutMs(100f))
        assertEquals(30_000L, splashTimeoutMs(1e10f))
        assertEquals(30_000L, splashTimeoutMs(Float.MAX_VALUE))
        assertEquals(3_000L, splashTimeoutMs(Float.NaN))
        assertEquals(3_000L, splashTimeoutMs(Float.POSITIVE_INFINITY))
    }
}
