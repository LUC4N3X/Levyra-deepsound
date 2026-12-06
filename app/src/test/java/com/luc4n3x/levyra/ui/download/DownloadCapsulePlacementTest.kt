package com.luc4n3x.levyra.ui.download

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadCapsulePlacementTest {
    private val container = IntSize(1000, 2000)
    private val capsule = IntSize(200, 100)

    @Test
    fun anchorsToTheChosenEdgeInsideTheAllowedBand() {
        assertEquals(IntOffset(30, 50), downloadCapsuleOffset(DownloadCapsuleSide.Left, 0f, container, capsule, 30, 50, 1650))
        assertEquals(IntOffset(770, 1550), downloadCapsuleOffset(DownloadCapsuleSide.Right, 1f, container, capsule, 30, 50, 1650))
        assertEquals(IntOffset(770, 800), downloadCapsuleOffset(DownloadCapsuleSide.Right, 0.5f, container, capsule, 30, 50, 1650))
    }

    @Test
    fun collapsesTheBandWhenThereIsNoRoom() {
        assertEquals(IntOffset(30, 400), downloadCapsuleOffset(DownloadCapsuleSide.Left, 1f, container, capsule, 30, 400, 420))
    }

    @Test
    fun snapsToTheNearestEdgeAndKeepsTheRelativeHeight() {
        assertEquals(DownloadCapsuleSide.Left, downloadCapsuleSideAfterDrag(499, 1000))
        assertEquals(DownloadCapsuleSide.Right, downloadCapsuleSideAfterDrag(500, 1000))
        assertEquals(0.25f, downloadCapsuleFraction(300, 50, 1000, 1f), 0.0001f)
        assertEquals(1f, downloadCapsuleFraction(5000, 50, 1000, 0f), 0.0001f)
        assertEquals(0.7f, downloadCapsuleFraction(300, 50, 0, 0.7f), 0.0001f)
    }

    @Test
    fun keepsTheCapsuleInTheArtworkBandOverThePlayer() {
        assertEquals(800, downloadCapsuleBottomLimit(overPlayer = true, containerHeight = 2000, bottomReservePx = 300))
        assertEquals(1700, downloadCapsuleBottomLimit(overPlayer = false, containerHeight = 2000, bottomReservePx = 300))
    }

    @Test
    fun startsOnTheTrailingEdgeUntilTheUserMovesIt() {
        assertEquals(DownloadCapsuleSide.Right, downloadCapsuleResolvedSide(DownloadCapsuleSide.Unset, rtl = false))
        assertEquals(DownloadCapsuleSide.Left, downloadCapsuleResolvedSide(DownloadCapsuleSide.Unset, rtl = true))
        assertEquals(DownloadCapsuleSide.Right, downloadCapsuleResolvedSide(DownloadCapsuleSide.Right, rtl = true))
    }
}
