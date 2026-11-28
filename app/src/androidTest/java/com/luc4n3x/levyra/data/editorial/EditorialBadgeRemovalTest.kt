package com.luc4n3x.levyra.data.editorial

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.size.Size
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorialBadgeRemovalTest {
    @Test
    fun badgeAreaTakesTheSurroundingColour() = runBlocking {
        val side = 640
        val background = Color.rgb(32, 64, 160)
        val cover = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).apply { eraseColor(background) }
        Canvas(cover).drawRect(side * 0.82f, side * 0.04f, side * 0.93f, side * 0.12f, Paint().apply { color = Color.WHITE })

        val cleaned = EditorialBadgeRemoval(hardwareOutput = false).transform(cover, Size.ORIGINAL)

        assertEquals(side, cleaned.width)
        assertEquals(side, cleaned.height)
        val centre = cleaned.getPixel((side * 0.875f).toInt(), (side * 0.08f).toInt())
        assertTrue(abs(Color.red(centre) - Color.red(background)) < 24)
        assertTrue(abs(Color.green(centre) - Color.green(background)) < 24)
        assertTrue(abs(Color.blue(centre) - Color.blue(background)) < 24)
    }
}
