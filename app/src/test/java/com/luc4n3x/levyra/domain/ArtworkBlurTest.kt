package com.luc4n3x.levyra.domain

import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkBlurTest {
    @Test
    fun `plan works on a small copy with the platform blur strength`() {
        val plan = checkNotNull(artworkBlurPlan(1080, 2400, blurRadiusPx = 132f, unbounded = false))
        val scale = plan.height / 2400f
        val platformSigma = 132f * 0.57735f + 0.5f
        val workSigma = sqrt((plan.radius * (plan.radius + 1)).toFloat())
        assertTrue(plan.height in 16..256)
        assertEquals(1080f / 2400f, plan.width.toFloat() / plan.height, 0.02f)
        assertEquals(platformSigma, workSigma / scale, platformSigma * 0.15f)
        assertEquals(1, plan.margin)
    }

    @Test
    fun `light blur over a large area keeps its strength`() {
        for ((width, height, radius) in listOf(Triple(3000, 1500, 4f), Triple(1440, 3120, 20f), Triple(2560, 1600, 30f))) {
            val plan = checkNotNull(artworkBlurPlan(width, height, blurRadiusPx = radius, unbounded = false))
            val platformSigma = radius * 0.57735f + 0.5f
            val effectiveSigma = sqrt((plan.radius * (plan.radius + 1)).toFloat()) * maxOf(width, height) / maxOf(plan.width, plan.height)
            assertEquals("$width x $height r$radius", platformSigma, effectiveSigma, platformSigma * 0.05f)
        }
    }

    @Test
    fun `plan caps the copy and rejects empty areas`() {
        val plan = checkNotNull(artworkBlurPlan(3000, 1500, blurRadiusPx = 120f, unbounded = false))
        assertTrue(maxOf(plan.width, plan.height) <= 256)
        assertNull(artworkBlurPlan(0, 100, 10f, false))
        assertNull(artworkBlurPlan(100, 100, 0f, false))
    }

    @Test
    fun `unbounded plan leaves room for the spread`() {
        val plan = checkNotNull(artworkBlurPlan(400, 400, blurRadiusPx = 100f, unbounded = true))
        assertEquals(plan.radius * 3, plan.margin)
        assertEquals(plan.width + 2 * plan.margin, plan.outputWidth)
    }

    @Test
    fun `cover crop keeps the centre of the source`() {
        val crop = coverCrop(sourceWidth = 500, sourceHeight = 500, areaWidth = 50, areaHeight = 100)
        assertEquals(ArtworkCrop(left = 125, top = 0, right = 375, bottom = 500), crop)
    }

    @Test
    fun `uniform artwork stays unchanged`() {
        val color = 0xFF336699.toInt()
        val plan = ArtworkBlurPlan(width = 20, height = 12, radius = 3, margin = 1, unbounded = false)
        val blurred = blurredArtwork(IntArray(40 * 24) { color }, 40, 24, plan)
        assertTrue(blurred.all { it == color })
    }

    @Test
    fun `shrinking averages every source pixel instead of sampling a few`() {
        val plan = ArtworkBlurPlan(width = 16, height = 16, radius = 1, margin = 1, unbounded = false)
        val checkers = IntArray(128 * 128) { index -> if ((index % 128 + index / 128) % 2 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val blurred = blurredArtwork(checkers, 128, 128, plan)
        val centre = (5..12).flatMap { y -> (5..12).map { x -> blurred[y * plan.outputWidth + x] } }
        assertTrue(centre.all { kotlin.math.abs((it and 0xFF) - 0x80) <= 1 && it ushr 24 == 0xFF })
    }

    @Test
    fun `unbounded edges fade out without darkening`() {
        val color = 0xFF3080C0.toInt()
        val plan = ArtworkBlurPlan(width = 24, height = 24, radius = 2, margin = 6, unbounded = true)
        val blurred = blurredArtwork(IntArray(24 * 24) { color }, 24, 24, plan)
        assertEquals(0, blurred[0])
        assertEquals(color, blurred[(plan.outputHeight / 2) * plan.outputWidth + plan.outputWidth / 2])
        val fringe = blurred.filter { (it ushr 24) in 40..215 }
        assertTrue(fringe.isNotEmpty())
        assertTrue(fringe.all { kotlin.math.abs(((it shr 16) and 0xFF) - 0x30) <= 3 && kotlin.math.abs((it and 0xFF) - 0xC0) <= 3 })
    }
}
