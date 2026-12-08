package com.luc4n3x.levyra

import com.luc4n3x.levyra.player.PLAYBACK_THREAD_PRIORITY
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundUiPriorityTest {
    @Test
    fun foregroundUiThreadNeverOutranksPlaybackThread() {
        assertTrue(PLAYBACK_THREAD_PRIORITY <= ForegroundUiPriority.FOREGROUND_UI_THREAD_PRIORITY)
    }
}
