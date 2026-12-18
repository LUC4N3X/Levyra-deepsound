package com.luc4n3x.levyra.ui.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevyraTvPlayerLayoutTest {
    @Test
    fun aLandscapeStageKeepsTheFullHeightArtwork() {
        assertEquals(280, tvArtworkSide(maxWidth = 864, maxHeight = 280))
    }

    @Test
    fun aPortraitStageLeavesWidthForTheHeadline() {
        val side = tvArtworkSide(maxWidth = 400, maxHeight = 640)
        assertEquals(200, side)
        assertTrue(400 - side - 40 > 0)
    }
}
