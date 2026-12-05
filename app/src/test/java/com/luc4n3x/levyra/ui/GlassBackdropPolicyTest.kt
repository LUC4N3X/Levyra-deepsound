package com.luc4n3x.levyra.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassBackdropPolicyTest {
    @Test
    fun `quality buckets follow the glass blur families`() {
        assertEquals(GlassBackdropQuality.Native, resolveGlassBackdropQuality(8f))
        assertEquals(GlassBackdropQuality.Efficient, resolveGlassBackdropQuality(12f))
        assertEquals(GlassBackdropQuality.Efficient, resolveGlassBackdropQuality(16f))
        assertEquals(GlassBackdropQuality.Compact, resolveGlassBackdropQuality(24f))
        assertEquals(GlassBackdropQuality.Compact, resolveGlassBackdropQuality(30f))
    }

    @Test
    fun `scaled layer rounds outward and never becomes empty`() {
        assertEquals(76, glassBackdropLayerDimension(101f, 0.75f))
        assertEquals(1, glassBackdropLayerDimension(0f, 0.5f))
    }
}
