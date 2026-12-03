package com.luc4n3x.levyra.desktop.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollableColumnTest {
    @Test
    fun `veil is off at rest and follows the scroll offset`() {
        assertEquals(0f, topVeilProgress(0, 0, 140f) { null }, 0f)
        assertEquals(0.5f, topVeilProgress(0, 70, 140f) { null }, 0.0001f)
    }

    @Test
    fun `veil stays continuous past a short first item`() {
        val sizes = mapOf(0 to 2, 1 to 60)
        assertEquals(2f / 140f, topVeilProgress(1, 0, 140f, sizes::get), 0.0001f)
        assertEquals(72f / 140f, topVeilProgress(2, 10, 140f, sizes::get), 0.0001f)
        assertEquals(1f, topVeilProgress(3, 0, 140f, sizes::get), 0f)
    }
}
