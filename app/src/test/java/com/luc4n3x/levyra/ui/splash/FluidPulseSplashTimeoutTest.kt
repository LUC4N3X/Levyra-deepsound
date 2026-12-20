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
}
