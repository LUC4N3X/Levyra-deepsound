package com.luc4n3x.levyra.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressiveTopBlurTest {
    @Test
    fun `progress is zero at rest and follows the first item offset`() {
        assertEquals(0f, topBlurProgress(0, 0, 140f), 0f)
        assertEquals(0.5f, topBlurProgress(0, 70, 140f), 0.0001f)
        assertEquals(1f, topBlurProgress(0, 500, 140f), 0f)
    }

    @Test
    fun `progress is full once the first item has scrolled away`() {
        assertEquals(1f, topBlurProgress(1, 0, 140f), 0f)
    }

    @Test
    fun `blur radius steps stay off at rest and quantize scroll`() {
        assertEquals(0, topBlurStep(0f))
        assertEquals(1, topBlurStep(0.01f))
        assertEquals(3, topBlurStep(0.5f))
        assertEquals(5, topBlurStep(1f))
        assertEquals(5, topBlurStep(3f))
    }

    @Test
    fun `solid share keeps a fixed fade tail and never goes negative`() {
        assertEquals(0.6667f, topBlurSolidShare(315f, 105f), 0.001f)
        assertEquals(0f, topBlurSolidShare(50f, 105f), 0f)
        assertEquals(0f, topBlurSolidShare(0f, 105f), 0f)
    }
}
