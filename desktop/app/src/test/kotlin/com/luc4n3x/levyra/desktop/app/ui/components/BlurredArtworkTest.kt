package com.luc4n3x.levyra.desktop.app.ui.components

import coil3.size.Size
import com.luc4n3x.levyra.domain.ArtworkBlurPlan
import com.luc4n3x.levyra.domain.artworkBlurPlan
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class BlurredArtworkTest {
    @Test
    fun `transformation returns the blurred copy in the planned size and colour`() {
        val color = 0xFF3080C0.toInt()
        val source = Bitmap().apply { allocPixels(ImageInfo.makeN32Premul(120, 80)) }
        Canvas(source).clear(color)

        val blurred = runBlocking { ArtworkBlurTransformation(30, 40, radiusPx = 4f).transform(source, Size(30, 40)) }

        assertEquals(32, blurred.width)
        assertEquals(42, blurred.height)
        assertEquals(color, blurred.getColor(16, 21))
        assertEquals(color, blurred.getColor(0, 0))
    }

    @Test
    fun `blurred copy matches the platform blur of the cropped cover in any aspect ratio`() {
        val source = landscapeArtwork()
        val results = mutableListOf<Triple<String, Double, Int>>()
        for ((width, height) in listOf(360 to 640, 400 to 400, 640 to 360, 900 to 240)) {
            val radiusPx = 96f
            val reference = platformBlur(source, width, height, radiusPx)
            val small = runBlocking { ArtworkBlurTransformation(width, height, radiusPx).transform(source, Size(width, height)) }
            val ours = stretched(small, width, height, checkNotNull(artworkBlurPlan(width, height, radiusPx, unbounded = false)))
            var total = 0L
            var worst = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val expected = reference.getColor(x, y)
                    val actual = ours.getColor(x, y)
                    for (shift in intArrayOf(0, 8, 16)) {
                        val delta = abs(((expected shr shift) and 0xFF) - ((actual shr shift) and 0xFF))
                        total += delta
                        worst = max(worst, delta)
                    }
                }
            }
            val mean = total.toDouble() / (width * height * 3)
            results += Triple("${width}x$height", mean, worst)
        }
        assertTrue(results.toString(), results.all { it.second < 2.0 && it.third < 10 })
    }

    private fun landscapeArtwork(): Bitmap {
        val bitmap = Bitmap().apply { allocPixels(ImageInfo.makeN32Premul(480, 270)) }
        Canvas(bitmap).apply {
            clear(0xFF1A2A6C.toInt())
            drawRect(Rect.makeXYWH(240f, 0f, 240f, 270f), Paint().apply { color = 0xFFFDBB2D.toInt() })
            drawCircle(240f, 135f, 70f, Paint().apply { color = 0xFFB21F1F.toInt() })
            drawRect(Rect.makeXYWH(0f, 200f, 480f, 30f), Paint().apply { color = 0xFFFFFFFF.toInt() })
        }
        return bitmap
    }

    private fun platformBlur(source: Bitmap, width: Int, height: Int, radiusPx: Float): Bitmap {
        val cropped = Surface.makeRasterN32Premul(width, height)
        val scale = max(width.toFloat() / source.width, height.toFloat() / source.height)
        val drawnWidth = source.width * scale
        val drawnHeight = source.height * scale
        Image.makeFromBitmap(source).use { image ->
            cropped.canvas.drawImageRect(
                image,
                Rect.makeWH(source.width.toFloat(), source.height.toFloat()),
                Rect.makeXYWH((width - drawnWidth) / 2f, (height - drawnHeight) / 2f, drawnWidth, drawnHeight),
                SamplingMode.LINEAR,
                null,
                true
            )
        }
        val sigma = radiusPx * 0.57735f + 0.5f
        val blurred = Surface.makeRasterN32Premul(width, height)
        cropped.makeImageSnapshot().use { image ->
            blurred.canvas.drawImage(image, 0f, 0f, Paint().apply { imageFilter = ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP) })
        }
        return Bitmap.makeFromImage(blurred.makeImageSnapshot())
    }

    private fun stretched(small: Bitmap, width: Int, height: Int, plan: ArtworkBlurPlan): Bitmap {
        val spillX = (width * plan.margin / plan.width).toFloat()
        val spillY = (height * plan.margin / plan.height).toFloat()
        val surface = Surface.makeRasterN32Premul(width, height)
        Image.makeFromBitmap(small).use { image ->
            surface.canvas.drawImageRect(
                image,
                Rect.makeWH(small.width.toFloat(), small.height.toFloat()),
                Rect.makeLTRB(-spillX, -spillY, width + spillX, height + spillY),
                SamplingMode.LINEAR,
                null,
                true
            )
        }
        return Bitmap.makeFromImage(surface.makeImageSnapshot())
    }
}
