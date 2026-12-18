package com.luc4n3x.levyra.ui.tv

import android.view.View
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

class LevyraTvFocusStackTest {
    private val stack = LevyraTvFocusStack(mock(View::class.java))

    @Test
    fun aHigherLayerKeepsFocusWhenALowerOneOpensLater() {
        val terms = LevyraTvFocusLayer(100f)
        val onboarding = LevyraTvFocusLayer()
        stack.openBase(LevyraTvFocusLayer(Float.NEGATIVE_INFINITY))
        stack.open(terms)
        stack.open(onboarding)
        assertSame(terms, stack.top)
        stack.close(terms)
        assertSame(onboarding, stack.top)
    }

    @Test
    fun thePlayerShownOverAnOpenAlbumTakesTheFocus() {
        val album = LevyraTvFocusLayer(40f)
        val player = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(album)
        stack.open(player)
        assertSame(player, stack.top)
        assertFalse(stack.admits(album))
        val queue = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(queue)
        assertSame(queue, stack.top)
        stack.close(queue)
        assertSame(player, stack.top)
        val lyrics = LevyraTvFocusLayer(PlayerAboveDetailZ)
        val lyricsStudio = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(lyrics)
        stack.open(lyricsStudio)
        assertSame(lyricsStudio, stack.top)
    }

    @Test
    fun theQueueShortcutFromLyricsStudioOverAnAlbumLandsOnTheQueue() {
        val album = LevyraTvFocusLayer(40f)
        val player = LevyraTvFocusLayer(PlayerAboveDetailZ)
        val lyricsStudio = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(album)
        stack.open(player)
        stack.open(lyricsStudio)
        assertSame(lyricsStudio, stack.top)
        stack.close(lyricsStudio)
        val queue = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(queue)
        assertSame(queue, stack.top)
        assertFalse(stack.admits(album))
        assertFalse(stack.admits(lyricsStudio))
    }

    @Test
    fun theLyricsShortcutFromAutoMixStudioOverAnAlbumLandsOnTheLyrics() {
        val album = LevyraTvFocusLayer(40f)
        val player = LevyraTvFocusLayer(PlayerAboveDetailZ)
        val autoMixStudio = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(album)
        stack.open(player)
        stack.open(autoMixStudio)
        stack.close(autoMixStudio)
        val lyrics = LevyraTvFocusLayer(PlayerAboveDetailZ)
        stack.open(lyrics)
        assertSame(lyrics, stack.top)
        assertFalse(stack.admits(album))
    }

    @Test
    fun layersOnTheSameLevelFollowOpeningOrder() {
        val settings = LevyraTvFocusLayer()
        val lyrics = LevyraTvFocusLayer()
        stack.open(settings)
        stack.open(lyrics)
        assertSame(lyrics, stack.top)
    }

    @Test
    fun theBaseLayerStaysBelowEveryOverlay() {
        val base = LevyraTvFocusLayer(Float.NEGATIVE_INFINITY)
        val queue = LevyraTvFocusLayer()
        stack.open(queue)
        stack.openBase(base)
        assertSame(queue, stack.top)
        stack.close(queue)
        assertSame(base, stack.top)
    }

    @Test
    fun aNestedOverlayAdmitsOnlyTheLayersThatContainIt() {
        val player = LevyraTvFocusLayer()
        val settings = LevyraTvFocusLayer()
        val picker = LevyraTvFocusLayer().apply { parent = settings }
        stack.open(player)
        stack.open(settings)
        assertTrue(stack.admits(settings))
        stack.open(picker)
        assertTrue(stack.admits(picker))
        assertTrue(stack.admits(settings))
        assertFalse(stack.admits(player))
        stack.close(picker)
        assertFalse(stack.admits(picker))
        assertTrue(stack.admits(settings))
    }
}
