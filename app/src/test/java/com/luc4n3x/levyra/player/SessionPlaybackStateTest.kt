package com.luc4n3x.levyra.player

import androidx.media3.common.Player
import com.luc4n3x.levyra.domain.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionPlaybackStateTest {
    @Test fun endedIsReportedAsBufferingOnlyWhileTheNextTrackIsLoading() {
        assertEquals(Player.STATE_BUFFERING, sessionPlaybackState(Player.STATE_ENDED, autoAdvancing = true))
        assertEquals(Player.STATE_ENDED, sessionPlaybackState(Player.STATE_ENDED, autoAdvancing = false))
    }

    @Test fun onlyARemotePlayerRepeatsTheWholeQueueItself() {
        assertEquals(Player.REPEAT_MODE_ONE, playerRepeatMode(RepeatMode.One, remote = false))
        assertEquals(Player.REPEAT_MODE_OFF, playerRepeatMode(RepeatMode.All, remote = false))
        assertEquals(Player.REPEAT_MODE_ALL, playerRepeatMode(RepeatMode.All, remote = true))
        assertEquals(Player.REPEAT_MODE_OFF, playerRepeatMode(RepeatMode.Off, remote = true))
    }

    @Test fun otherStatesPassThroughUnchanged() {
        listOf(Player.STATE_IDLE, Player.STATE_BUFFERING, Player.STATE_READY).forEach { state ->
            assertEquals(state, sessionPlaybackState(state, autoAdvancing = true))
            assertEquals(state, sessionPlaybackState(state, autoAdvancing = false))
        }
    }
}
