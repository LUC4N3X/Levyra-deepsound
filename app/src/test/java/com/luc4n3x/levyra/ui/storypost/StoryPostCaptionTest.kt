package com.luc4n3x.levyra.ui.storypost

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Test

class StoryPostCaptionTest {
    @Test
    fun theRemoteScrollsTheCaptionAndLeavesItAtTheEdges() {
        assertEquals(1, captionScrollDirection(Key.DirectionDown, canScrollBackward = false, canScrollForward = true))
        assertEquals(0, captionScrollDirection(Key.DirectionDown, canScrollBackward = true, canScrollForward = false))
        assertEquals(-1, captionScrollDirection(Key.DirectionUp, canScrollBackward = true, canScrollForward = false))
        assertEquals(0, captionScrollDirection(Key.DirectionUp, canScrollBackward = false, canScrollForward = true))
        assertEquals(0, captionScrollDirection(Key.DirectionRight, canScrollBackward = true, canScrollForward = true))
    }
}
