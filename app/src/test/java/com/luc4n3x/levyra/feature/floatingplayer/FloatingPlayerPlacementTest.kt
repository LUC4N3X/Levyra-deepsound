package com.luc4n3x.levyra.feature.floatingplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingPlayerPlacementTest {

    @Test
    fun anchorKeepsTheSameEdgeWhenThePlayerShrinksOrTheScreenRotates() {
        assertEquals(700, floatingPlayerOffset(1f, available = 1000, size = 300))
        assertEquals(900, floatingPlayerOffset(1f, available = 1000, size = 100))
        assertEquals(2100, floatingPlayerOffset(1f, available = 2400, size = 300))
        assertEquals(0, floatingPlayerOffset(0f, available = 2400, size = 300))
    }

    @Test
    fun draggingMovesByTheFingerDistanceAndStopsAtTheEdges() {
        val moved = floatingPlayerFraction(0f, delta = 70f, available = 1000, size = 300)
        assertEquals(70, floatingPlayerOffset(moved, available = 1000, size = 300))
        assertEquals(1f, floatingPlayerFraction(0.9f, delta = 5_000f, available = 1000, size = 300))
        assertEquals(0f, floatingPlayerFraction(0.1f, delta = -5_000f, available = 1000, size = 300))
    }

    @Test
    fun aPlayerWiderThanTheScreenStaysAtTheOrigin() {
        assertEquals(0, floatingPlayerOffset(0.7f, available = 200, size = 300))
        assertEquals(0.7f, floatingPlayerFraction(0.7f, delta = 40f, available = 200, size = 300))
    }

    @Test
    fun aDamagedSavedPositionStaysOnScreen() {
        assertEquals(700, floatingPlayerOffset(9f, available = 1000, size = 300))
        assertEquals(0, floatingPlayerOffset(-3f, available = 1000, size = 300))
    }

    @Test
    fun showsOnlyOutsideTheAppWithATrackAndUntilClosed() {
        assertTrue(floatingPlayerVisible(enabled = true, appVisible = false, dismissed = false, hasTrack = true))
        assertFalse(floatingPlayerVisible(enabled = false, appVisible = false, dismissed = false, hasTrack = true))
        assertFalse(floatingPlayerVisible(enabled = true, appVisible = true, dismissed = false, hasTrack = true))
        assertFalse(floatingPlayerVisible(enabled = true, appVisible = false, dismissed = true, hasTrack = true))
        assertFalse(floatingPlayerVisible(enabled = true, appVisible = false, dismissed = false, hasTrack = false))
    }
}
