package com.luc4n3x.levyra.desktop.app.ui.components

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformTest {
    @Test
    fun sameTrackAlwaysGetsTheSameShape() {
        assertArrayEquals(waveformFor("track-a"), waveformFor("track-a"), 0f)
    }

    @Test
    fun differentTracksGetDifferentShapes() {
        assertFalse(waveformFor("track-a").contentEquals(waveformFor("track-b")))
    }

    @Test
    fun levelsStayInsideTheDrawableRange() {
        val levels = waveformFor("track-a", points = 240)
        assertEquals(240, levels.size)
        assertTrue(levels.all { it in 0.1f..1f })
    }
}
