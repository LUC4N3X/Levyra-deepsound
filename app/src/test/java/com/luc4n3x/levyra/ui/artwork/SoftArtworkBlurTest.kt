package com.luc4n3x.levyra.ui.artwork

import com.luc4n3x.levyra.domain.softBlurPixels
import com.luc4n3x.levyra.ui.media.blurRadiusCap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftArtworkBlurTest {
    @Test
    fun `uniform image stays unchanged`() {
        val color = 0xFF336699.toInt()
        val pixels = IntArray(12 * 8) { color }
        softBlurPixels(pixels, 12, 8, radius = 2, passes = 3)
        assertTrue(pixels.all { it == color })
    }

    @Test
    fun `hard edge becomes a gradient`() {
        val width = 16
        val height = 4
        val pixels = IntArray(width * height) { index -> if (index % width < width / 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        softBlurPixels(pixels, width, height, radius = 2, passes = 3)
        val row = (0 until width).map { pixels[it] and 0xFF }
        assertEquals(0, row.first())
        assertEquals(255, row.last())
        assertTrue(row[width / 2 - 1] in 1..254)
        assertTrue(row[width / 2] in 1..254)
        assertTrue(row.zipWithNext().all { (left, right) -> left <= right })
    }

    @Test
    fun `blur radius is capped only up to android 14`() {
        assertEquals(54f, blurRadiusCap(90f, sdk = 34), 0f)
        assertEquals(30f, blurRadiusCap(30f, sdk = 34), 0f)
        assertEquals(90f, blurRadiusCap(90f, sdk = 35), 0f)
    }
}
