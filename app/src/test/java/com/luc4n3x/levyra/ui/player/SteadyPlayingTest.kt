package com.luc4n3x.levyra.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadyPlayingTest {

    @Test
    fun `the next song loading after a playing one keeps the playing shape`() {
        assertTrue(steadyPlaying(isPlaying = false, isResolving = true, hasStream = false, settledPlaying = true))
    }

    @Test
    fun `a song loading after a paused one keeps the paused shape`() {
        assertFalse(steadyPlaying(isPlaying = false, isResolving = true, hasStream = false, settledPlaying = false))
    }

    @Test
    fun `a pause with an existing stream shows the paused shape even during recovery`() {
        assertFalse(steadyPlaying(isPlaying = false, isResolving = true, hasStream = true, settledPlaying = true))
        assertFalse(steadyPlaying(isPlaying = false, isResolving = false, hasStream = true, settledPlaying = true))
    }

    @Test
    fun `playing always shows the playing shape`() {
        assertTrue(steadyPlaying(isPlaying = true, isResolving = false, hasStream = true, settledPlaying = false))
        assertTrue(steadyPlaying(isPlaying = true, isResolving = true, hasStream = false, settledPlaying = false))
    }
}
