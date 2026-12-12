package com.luc4n3x.levyra.ui

import androidx.compose.ui.graphics.Color
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassLookTest {
    @After fun reset() = LevyraGlassLook.sync(LevyraGlassLook.DEFAULT)

    @Test fun `default look leaves every glass factor untouched`() {
        val look = LevyraGlassLook.DEFAULT
        assertEquals(1f, glassLookBlurFactor(look))
        assertEquals(1f, glassLookVeilScale(look))
        assertEquals(0f, glassLookFrosting(look))
        assertEquals(0f, glassLookClearing(look))
    }

    @Test fun `clear thins blur and veil, tinted thickens blur and adds frost`() {
        assertEquals(0.35f, glassLookBlurFactor(0), 0.0001f)
        assertEquals(0.45f, glassLookVeilScale(0), 0.0001f)
        assertEquals(0f, glassLookFrosting(0))
        assertEquals(2.5f, glassLookBlurFactor(100), 0.0001f)
        assertEquals(1f, glassLookVeilScale(100))
        assertEquals(1f, glassLookFrosting(100))
    }

    @Test fun `factors move monotonically across the slider`() {
        var previousBlur = 0f
        var previousFrost = -1f
        for (look in 0..100) {
            val blur = glassLookBlurFactor(look)
            val frost = glassLookFrosting(look)
            assertTrue(blur >= previousBlur)
            assertTrue(frost >= previousFrost)
            assertTrue(glassLookVeilScale(look) in 0.45f..1f)
            previousBlur = blur
            previousFrost = frost
        }
    }

    @Test fun `out of range values are clamped`() {
        assertEquals(glassLookBlurFactor(0), glassLookBlurFactor(-20))
        assertEquals(glassLookBlurFactor(100), glassLookBlurFactor(180))
        LevyraGlassLook.sync(140)
        assertEquals(100, LevyraGlassLook.level)
        assertEquals(100, LevyraGlassLook.committed)
    }

    @Test fun `preview moves the live level without touching the committed one`() {
        LevyraGlassLook.sync(30)
        LevyraGlassLook.preview(80)
        assertEquals(80, LevyraGlassLook.level)
        assertEquals(30, LevyraGlassLook.committed)
    }

    @Test fun `tinted veil follows light, dark and amoled themes`() {
        assertEquals(Color.White, glassLookVeil(Color(0xFFF7F7FA)).color)
        assertEquals(Color(0xFF6B6B6B), glassLookVeil(Color(0xFF121218)).color)
        assertEquals(Color(0xFF151515), glassLookVeil(Color.Black).color)
    }
}
