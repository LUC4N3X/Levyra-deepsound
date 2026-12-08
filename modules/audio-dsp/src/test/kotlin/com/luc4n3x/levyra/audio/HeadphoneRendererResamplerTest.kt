package com.luc4n3x.levyra.audio

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadphoneRendererResamplerTest {

    private fun impulseResponseSum(sampleRate: Int): Float {
        val renderer = HeadphoneRenderer(sampleRate)
        val frames = renderer.tailFrames + 64
        var sum = 0f
        repeat(frames) { i ->
            val sample = if (i == 0) 1f else 0f
            renderer.process(sample, sample)
            sum += renderer.left + renderer.right
        }
        return sum
    }

    @Test
    fun `impulse response gain is sample rate independent`() {
        val reference = impulseResponseSum(48_000)
        for (rate in intArrayOf(44_100, 96_000, 192_000)) {
            val gain = impulseResponseSum(rate)
            assertEquals("gain at $rate deviates from 48 kHz", reference, gain, reference * 0.05f)
        }
    }

    @Test
    fun `impulse response stays bounded across rates`() {
        for (rate in intArrayOf(44_100, 48_000, 96_000, 192_000)) {
            val gain = impulseResponseSum(rate)
            assertTrue("gain $gain at $rate is out of bounds", abs(gain) < 2f)
        }
    }
}
