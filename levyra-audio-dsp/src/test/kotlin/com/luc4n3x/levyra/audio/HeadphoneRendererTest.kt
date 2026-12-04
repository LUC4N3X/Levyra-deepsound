package com.luc4n3x.levyra.audio

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class HeadphoneRendererTest {
    @Test
    fun virtualSpeakersHaveMirroredEarResponsesAndAFiniteTail() {
        val left = HeadphoneRenderer(48_000)
        val right = HeadphoneRenderer(48_000)
        var crossed = false
        repeat(left.tailFrames + 2) { frame ->
            left.process(if (frame == 0) 1f else 0f, 0f)
            right.process(0f, if (frame == 0) 1f else 0f)
            assertEquals(left.left, right.right, 0.000001f)
            assertEquals(left.right, right.left, 0.000001f)
            if (abs(left.right) > 0.001f) crossed = true
        }
        assertTrue(crossed)
        assertEquals(0f, left.left, 0f)
        assertEquals(0f, left.right, 0f)
    }

    @Test
    fun monoRemainsCenteredAndResetDropsTheOldTrackTail() {
        val renderer = HeadphoneRenderer(44_100)
        repeat(400) { frame ->
            val input = if (frame % 2 == 0) 1f else -1f
            renderer.process(input, input)
            assertEquals(renderer.left, renderer.right, 0.000001f)
            assertTrue(abs(renderer.left) <= 1f)
        }
        renderer.reset()
        repeat(renderer.tailFrames + 1) {
            renderer.process(0f, 0f)
            assertEquals(0f, renderer.left, 0f)
            assertEquals(0f, renderer.right, 0f)
        }
    }

    @Test
    fun fullScaleAndNonFiniteInputAreBoundedAtEverySupportedRate() {
        for (rate in listOf(8_000, 44_100, 48_000, 96_000, 192_000)) {
            val renderer = HeadphoneRenderer(rate)
            repeat(3_000) { frame ->
                renderer.process(if (frame % 3 == 0) 1f else -1f, if (frame % 7 == 0) 1f else -1f)
                assertTrue(renderer.left.isFinite() && abs(renderer.left) <= 1f)
                assertTrue(renderer.right.isFinite() && abs(renderer.right) <= 1f)
            }
            renderer.process(Float.NaN, Float.POSITIVE_INFINITY)
            assertTrue(renderer.left.isFinite() && renderer.right.isFinite())
        }
    }
}
