package com.luc4n3x.levyra.ui.tv

import android.view.View
import org.junit.Assert.assertSame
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
}
