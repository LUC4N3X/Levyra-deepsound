package com.luc4n3x.levyra.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RadioFavoriteReorderTest {
    @Test
    fun accessibilityStepsMoveOnePlaceAndStopAtTheEdges() {
        val keys = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), movedRadioFavoriteKeys(keys, "b", -1))
        assertEquals(listOf("a", "c", "b"), movedRadioFavoriteKeys(keys, "b", 1))
        assertNull(movedRadioFavoriteKeys(keys, "a", -1))
        assertNull(movedRadioFavoriteKeys(keys, "c", 1))
        assertNull(movedRadioFavoriteKeys(keys, "missing", 1))
    }

    @Test
    fun draggedRowLandsWhereLayoutPlacesItWhenSizesDiffer() {
        assertEquals(150, reorderLandingOffset(targetOffset = 120, targetSize = 60, draggedSize = 30, forward = true))
        assertEquals(120, reorderLandingOffset(targetOffset = 120, targetSize = 60, draggedSize = 30, forward = false))
        assertEquals(120, reorderLandingOffset(targetOffset = 120, targetSize = 60, draggedSize = 60, forward = true))
    }
}
