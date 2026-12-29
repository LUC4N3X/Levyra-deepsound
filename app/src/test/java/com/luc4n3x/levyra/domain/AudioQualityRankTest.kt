package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioQualityRankTest {

    @Test
    fun losslessHiResTopsTheScale() {
        assertEquals(2304, audioQualityRank("LosslessHiRes"))
        assertTrue(highestQualityCopyWins("LosslessHiRes", "Auto"))
    }

    @Test
    fun losslessBeatsAnyBitrateCopy() {
        assertEquals(1411, audioQualityRank("Lossless"))
        assertTrue(highestQualityCopyWins("Lossless", "HQ320"))
        assertFalse(highestQualityCopyWins("HQ320", "Lossless"))
    }

    @Test
    fun bitrateCopiesRankByTheirRate() {
        assertEquals(320, audioQualityRank("HQ320"))
        assertEquals(160, audioQualityRank("HQ160"))
        assertTrue(highestQualityCopyWins("HQ320", "High"))
        assertTrue(highestQualityCopyWins("HQ160", "Low"))
        assertFalse(highestQualityCopyWins("HQ160", "High"))
    }

    @Test
    fun streamingQualityLabelsRankAsExpected() {
        assertEquals(320, audioQualityRank("High"))
        assertEquals(160, audioQualityRank("Standard"))
        assertEquals(96, audioQualityRank("Low"))
        assertEquals(2304, audioQualityRank("Auto"))
    }

    @Test
    fun tiesGoToTheSavedCopy() {
        assertTrue(highestQualityCopyWins("HQ320", "High"))
        assertTrue(highestQualityCopyWins("HQ96", "Low"))
    }

    @Test
    fun unknownLabelsRankAtZero() {
        assertEquals(0, audioQualityRank(null))
        assertEquals(0, audioQualityRank(""))
        assertEquals(0, audioQualityRank("something else"))
        assertFalse(highestQualityCopyWins(null, "High"))
    }

    @Test
    fun caseAndWhitespaceDoNotMatter() {
        assertEquals(audioQualityRank("LosslessHiRes"), audioQualityRank(" losslesshires "))
        assertEquals(audioQualityRank("HQ320"), audioQualityRank("hq320"))
    }
}
