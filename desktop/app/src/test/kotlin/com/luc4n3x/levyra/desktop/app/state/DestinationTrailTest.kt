package com.luc4n3x.levyra.desktop.app.state

import org.junit.Assert.assertEquals
import org.junit.Test

class DestinationTrailTest {
    @Test fun collapseStillLeavesNowPlayingAfterVisitingAnArtist() {
        val trail = DestinationTrail()
        trail.navigate(Destination.NOW_PLAYING)
        trail.navigate(Destination.COLLECTION)

        trail.back()
        assertEquals(Destination.NOW_PLAYING, trail.value)
        trail.back()
        assertEquals(Destination.HOME, trail.value)
    }
}
