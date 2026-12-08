package com.luc4n3x.levyra.ui.player

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerExpansionTest {

    @Test
    fun `dragging up raises the expansion and dragging down lowers it`() {
        assertEquals(0.5f, playerExpansionFromDrag(0f, -500f, 1000f), 0.0001f)
        assertEquals(0.5f, playerExpansionFromDrag(1f, 500f, 1000f), 0.0001f)
    }

    @Test
    fun `expansion stays inside the collapsed and expanded bounds`() {
        assertEquals(PlayerExpansionExpanded, playerExpansionFromDrag(0.9f, -4000f, 1000f), 0.0001f)
        assertEquals(PlayerExpansionCollapsed, playerExpansionFromDrag(0.1f, 4000f, 1000f), 0.0001f)
    }

    @Test
    fun `a degenerate or invalid drag keeps a safe expansion`() {
        assertEquals(0.4f, playerExpansionFromDrag(0.4f, -900f, 0f), 0.0001f)
        assertEquals(0.4f, playerExpansionFromDrag(0.4f, Float.NaN, 1000f), 0.0001f)
        assertEquals(PlayerExpansionCollapsed, playerExpansionFromDrag(Float.NaN, -900f, 1000f), 0.0001f)
    }

    @Test
    fun `a fast upward fling expands regardless of distance`() {
        assertEquals(
            PlayerExpansionExpanded,
            resolvePlayerExpansionTarget(expansion = 0.05f, velocityPx = -1800f, wasExpanded = false),
            0.0001f
        )
    }

    @Test
    fun `a fast downward fling collapses regardless of distance`() {
        assertEquals(
            PlayerExpansionCollapsed,
            resolvePlayerExpansionTarget(expansion = 0.95f, velocityPx = 1800f, wasExpanded = true),
            0.0001f
        )
    }

    @Test
    fun `opening commits earlier than closing`() {
        assertEquals(
            PlayerExpansionExpanded,
            resolvePlayerExpansionTarget(expansion = 0.4f, velocityPx = 0f, wasExpanded = false),
            0.0001f
        )
        assertEquals(
            PlayerExpansionExpanded,
            resolvePlayerExpansionTarget(expansion = 0.75f, velocityPx = 0f, wasExpanded = true),
            0.0001f
        )
        assertEquals(
            PlayerExpansionCollapsed,
            resolvePlayerExpansionTarget(expansion = 0.6f, velocityPx = 0f, wasExpanded = true),
            0.0001f
        )
        assertEquals(
            PlayerExpansionCollapsed,
            resolvePlayerExpansionTarget(expansion = 0.2f, velocityPx = 0f, wasExpanded = false),
            0.0001f
        )
    }

    @Test
    fun `the shared motion curve is smooth symmetric and bounded`() {
        assertEquals(0f, playerMotionProgress(-1f), 0.0001f)
        assertEquals(0.5f, playerMotionProgress(0.5f), 0.0001f)
        assertEquals(1f, playerMotionProgress(2f), 0.0001f)
        assertEquals(0f, playerMotionProgress(Float.NaN), 0.0001f)
        assertEquals(1f - playerMotionProgress(0.25f), playerMotionProgress(0.75f), 0.0001f)
    }

    @Test
    fun `the mini player hands off quickly`() {
        assertEquals(1f, playerChromeAlpha(0f), 0.0001f)
        assertEquals(1f, playerChromeAlpha(0.02f), 0.0001f)
        assertTrue(playerChromeAlpha(0.1f) in 0.78f..0.82f)
        assertTrue(playerChromeAlpha(0.2f) in 0.27f..0.31f)
        assertEquals(0f, playerChromeAlpha(0.3f), 0.0001f)
        assertEquals(0f, playerChromeAlpha(1f), 0.0001f)
    }

    @Test
    fun `the full player dissolves across the lower part of its slide`() {
        assertEquals(0f, playerSurfaceAlpha(0f), 0.0001f)
        assertEquals(0.5f, playerSurfaceAlpha(0.225f), 0.0001f)
        assertEquals(1f, playerSurfaceAlpha(0.45f), 0.0001f)
        assertEquals(1f, playerSurfaceAlpha(1f), 0.0001f)
    }

    @Test
    fun `the player grows out of the mini player while it rises`() {
        val card = Rect(24f, 2400f, 1056f, 2560f)
        assertEquals(Rect(243f, 2400f, 837f, 4050f), playerContainerBounds(0f, card, 1080f, 3000f))
        assertEquals(Rect(121.5f, 1200f, 958.5f, 3525f), playerContainerBounds(0.5f, card, 1080f, 3000f))
        assertEquals(Rect(0f, 0f, 1080f, 3000f), playerContainerBounds(1f, card, 1080f, 3000f))
        assertEquals(Rect(0f, 0f, 1080f, 3000f), playerContainerBounds(2f, card, 1080f, 3000f))
        assertEquals(Rect(243f, 2640f, 837f, 4290f), playerContainerBounds(0f, null, 1080f, 3000f))
        assertEquals(Rect(243f, 300f, 837f, 1950f), playerContainerBounds(0f, Rect(0f, 300f, 1080f, 400f), 1080f, 3000f))
    }

    @Test
    fun `the classic player keeps its short rise and early fade`() {
        val card = Rect(24f, 2400f, 1056f, 2560f)
        assertEquals(Rect(0f, 480f, 1080f, 3480f), playerContainerBounds(0f, card, 1080f, 3000f, classic = true))
        assertEquals(Rect(0f, 240f, 1080f, 3240f), playerContainerBounds(0.5f, card, 1080f, 3000f, classic = true))
        assertEquals(Rect(0f, 0f, 1080f, 3000f), playerContainerBounds(1f, card, 1080f, 3000f, classic = true))
        assertEquals(0.5f, playerSurfaceAlpha(0.2f, classic = true), 0.0001f)
        assertEquals(1f, playerSurfaceAlpha(0.4f, classic = true), 0.0001f)
    }

    @Test
    fun `the sheet player rises at full size from the mini player edge`() {
        val card = Rect(24f, 2400f, 1056f, 2560f)
        assertEquals(Rect(0f, 2400f, 1080f, 5400f), playerContainerBounds(0f, card, 1080f, 3000f, sheet = true))
        assertEquals(Rect(0f, 1200f, 1080f, 4200f), playerContainerBounds(0.5f, card, 1080f, 3000f, sheet = true))
        assertEquals(Rect(0f, 0f, 1080f, 3000f), playerContainerBounds(1f, card, 1080f, 3000f, sheet = true))
        assertEquals(Rect(0f, 0f, 1080f, 3000f), playerContainerBounds(1.2f, card, 1080f, 3000f, sheet = true))
        assertEquals(Rect(0f, 2640f, 1080f, 5640f), playerContainerBounds(0f, null, 1080f, 3000f, sheet = true))
        assertEquals(1f, playerBackgroundScale(0.5f, sheet = true), 0.0001f)
        assertEquals(1f, playerBackgroundScale(1f, sheet = true), 0.0001f)
    }

    @Test
    fun `the sheet turns solid early so the page behind never ghosts through the cover`() {
        assertEquals(0f, playerSurfaceAlpha(0f, sheet = true), 0.0001f)
        assertEquals(0.75f, playerSurfaceAlpha(0.08f, sheet = true), 0.0001f)
        assertEquals(1f, playerSurfaceAlpha(0.16f, sheet = true), 0.0001f)
        assertEquals(1f, playerSurfaceAlpha(1f, sheet = true), 0.0001f)
        assertTrue(playerSurfaceAlpha(0.04f, sheet = true) > playerSurfaceAlpha(0.04f))
    }

    @Test
    fun `the sheet surface rises first and the player content shows through mid travel`() {
        assertEquals(1f, playerSheetVeilAlpha(0f), 0.0001f)
        assertEquals(1f, playerSheetVeilAlpha(0.15f), 0.0001f)
        assertEquals(0.5f, playerSheetVeilAlpha(0.275f), 0.0001f)
        assertEquals(0f, playerSheetVeilAlpha(0.4f), 0.0001f)
        assertEquals(0f, playerSheetVeilAlpha(1f), 0.0001f)
    }

    @Test
    fun `the sheet edge follows the finger one to one`() {
        val card = Rect(24f, 2400f, 1056f, 2560f)
        val expansion = playerExpansionFromDrag(0f, -600f, card.top)
        assertEquals(1800f, playerContainerBounds(expansion, card, 1080f, 3000f, sheet = true).top, 0.0001f)
    }

    @Test
    fun `the container sheds the pill corners as it opens`() {
        val card = Rect(24f, 2400f, 1056f, 2560f)
        assertEquals(80f, playerContainerCornerPx(0f, card), 0.0001f)
        assertEquals(40f, playerContainerCornerPx(0.5f, card), 0.0001f)
        assertEquals(0f, playerContainerCornerPx(1f, card), 0.0001f)
        assertEquals(0f, playerContainerCornerPx(0.3f, null), 0.0001f)
    }

    @Test
    fun `player anchors follow the container while it travels`() {
        val container = playerContainerBounds(0.5f, Rect(24f, 2400f, 1056f, 2560f), 1080f, 3000f)
        val artwork = Rect(108f, 300f, 972f, 1164f)
        val placed = artwork.placedInContainer(container, 1080f)
        assertEquals(121.5f + 108f * 0.775f, placed.left, 0.01f)
        assertEquals(1200f + 300f * 0.775f, placed.top, 0.01f)
        assertEquals(artwork.width * 0.775f, placed.width, 0.01f)
        assertEquals(artwork, artwork.placedInContainer(Rect(0f, 0f, 1080f, 3000f), 1080f))
        assertEquals(artwork, artwork.placedInContainer(container, 0f))
    }

    @Test
    fun `the artwork morph uses almost the entire gesture`() {
        assertFalse(playerMorphActive(0f))
        assertTrue(playerMorphActive(0.2f))
        assertTrue(playerMorphActive(0.99f))
        assertFalse(playerMorphActive(1f))
        assertEquals(1f, playerMorphFraction(0.96f), 0.0001f)
        assertEquals(1f, playerMorphFraction(1f), 0.0001f)
        assertEquals(0.5f, playerMorphFraction(0.48f), 0.0001f)
        assertTrue(playerMorphFraction(0.9f) < 1f)
    }

    @Test
    fun `the background depth stays subtle and readable`() {
        assertEquals(1f, playerBackgroundScale(0f), 0.0001f)
        assertEquals(0.94f, playerBackgroundScale(1f), 0.0001f)
        assertTrue(playerBackgroundScale(0.5f) > 0.96f)
        assertEquals(0f, playerBackgroundDim(0f), 0.0001f)
        assertEquals(0.42f, playerBackgroundDim(1f), 0.0001f)
    }

    @Test
    fun `the idle flight cover stays decoded at the landing size`() {
        val anchors = PlayerMorphAnchors()
        assertEquals(Rect(0f, 0f, 1080f, 1080f), anchors.idleBounds(1080f))
        assertEquals(null, anchors.idleBounds(0f))
        assertEquals(null, anchors.idleBounds(Float.NaN))

        val full = Rect(60f, 300f, 1020f, 1260f)
        anchors.update(PlayerMorphSlot.Full, full)
        assertEquals(full, anchors.idleBounds(1080f))

        val stage = Rect(0f, 0f, 1080f, 1350f)
        anchors.update(PlayerMorphSlot.Stage, stage)
        anchors.updateStageActive(true)
        assertEquals(stage, anchors.idleBounds(1080f))
    }

    @Test
    fun `the lifted mini rides the opening card edge while its stored rest bounds stay put`() {
        var expansion = 0f
        val anchors = PlayerMorphAnchors { expansion }
        val rest = Rect(40f, 2000f, 1040f, 2160f)
        anchors.miniLiftEnabled = true
        anchors.update(PlayerMorphSlot.MiniCard, rest)

        expansion = 0.2f
        val lift = anchors.miniLiftPx()
        assertEquals(-400f, lift, 0.0001f)
        assertEquals(playerContainerBounds(expansion, rest, 1080f, 2400f).top, rest.top + lift, 0.0001f)

        anchors.update(PlayerMorphSlot.MiniCard, rest.translate(0f, lift))
        assertEquals(rest, anchors.miniCardBounds)

        expansion = 0.9f
        assertEquals(-2000f * 0.3f, anchors.miniLiftPx(), 0.0001f)
    }

    @Test
    fun `without the lift the mini never moves and bounds are stored as measured`() {
        val anchors = PlayerMorphAnchors { 0.5f }
        val measured = Rect(40f, 1800f, 1040f, 1960f)
        anchors.update(PlayerMorphSlot.MiniCard, measured)
        assertEquals(0f, anchors.miniLiftPx(), 0f)
        assertEquals(measured, anchors.miniCardBounds)
    }
}
