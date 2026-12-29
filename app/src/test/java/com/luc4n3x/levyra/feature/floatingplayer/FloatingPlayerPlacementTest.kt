package com.luc4n3x.levyra.feature.floatingplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingPlayerPlacementTest {
    private val expanded = FloatingPlayerWidth(screen = 1080, pill = 840, cover = 190, coverOnRight = false)
    private val collapsed = expanded.copy(pill = 190)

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
    fun theCoverStaysUnderTheFingerWhenThePillShrinksInTheMiddle() {
        val moved = expanded.drag(0f, delta = 159f)
        assertEquals(159f, expanded.left(moved), 0.01f)
        assertEquals(159f, collapsed.left(moved), 0.01f)

        val rtlMoved = expanded.copy(coverOnRight = true).drag(0f, delta = 100f)
        assertEquals(100f, expanded.copy(coverOnRight = true).left(rtlMoved), 0.01f)
        assertEquals(750f, collapsed.copy(coverOnRight = true).left(rtlMoved), 0.01f)
    }

    @Test
    fun thePillKeepsTheEdgeItTouches() {
        listOf(false, true).forEach { coverOnRight ->
            val wide = expanded.copy(coverOnRight = coverOnRight)
            val round = collapsed.copy(coverOnRight = coverOnRight)
            val right = wide.drag(0.5f, delta = 5_000f)
            assertEquals(240f, wide.left(right), 0f)
            assertEquals(890f, round.left(right), 0f)
            assertEquals(1560f, wide.copy(screen = 2400).left(right), 0f)
            val left = wide.drag(0.5f, delta = -5_000f)
            assertEquals(0f, wide.left(left), 0f)
            assertEquals(0f, round.left(left), 0f)
        }
    }

    @Test
    fun openingAndClosingThePillReturnsTheCoverToItsPlace() {
        val fraction = collapsed.drag(0f, delta = 600f)
        assertEquals(240f, expanded.left(fraction), 0f)
        assertEquals(600f, collapsed.left(fraction), 0.01f)
    }

    @Test
    fun aPillWiderThanTheScreenKeepsTheSavedPlace() {
        val narrow = expanded.copy(screen = 800)
        assertEquals(0f, narrow.left(0.7f), 0f)
        assertEquals(0.7f, narrow.drag(0.7f, delta = 40f), 0f)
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
