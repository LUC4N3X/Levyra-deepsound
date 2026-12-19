package com.luc4n3x.levyra.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadyPlayingTest {

    @Test
    fun `the next song loading after a playing one keeps the playing shape`() {
        assertTrue(steadyPlaying(isPlaying = false, isResolving = true, settledPlaying = true))
    }

    @Test
    fun `a song loading after a paused one keeps the paused shape`() {
        assertFalse(steadyPlaying(isPlaying = false, isResolving = true, settledPlaying = false))
    }

    @Test
    fun `a pause outside loading shows the paused shape at once`() {
        assertFalse(steadyPlaying(isPlaying = false, isResolving = false, settledPlaying = true))
    }

    @Test
    fun `playing always shows the playing shape`() {
        assertTrue(steadyPlaying(isPlaying = true, isResolving = false, settledPlaying = false))
        assertTrue(steadyPlaying(isPlaying = true, isResolving = true, settledPlaying = false))
    }
}
