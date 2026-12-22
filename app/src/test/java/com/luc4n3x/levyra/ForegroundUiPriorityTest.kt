package com.luc4n3x.levyra

import com.luc4n3x.levyra.player.raiseCurrentThreadToPlaybackPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundUiPriorityTest {
    @Test
    fun playbackThreadIsRaisedToAtLeastTheForegroundUiPriority() {
        val applied = mutableListOf<Int>()

        val raised = raiseCurrentThreadToPlaybackPriority { applied += it }

        assertTrue(raised)
        assertEquals(1, applied.size)
        assertTrue(applied.single() <= ForegroundUiPriority.FOREGROUND_UI_THREAD_PRIORITY)
    }

    @Test
    fun rejectedPriorityChangeIsReportedWithoutStoppingPlayback() {
        val raised = raiseCurrentThreadToPlaybackPriority { throw SecurityException("denied") }

        assertFalse(raised)
    }
}
