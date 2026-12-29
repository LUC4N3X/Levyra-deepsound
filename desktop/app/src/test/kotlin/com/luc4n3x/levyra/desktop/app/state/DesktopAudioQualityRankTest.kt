package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopAudioQualityRankTest {

    @Test
    fun hiResLabelsInBothFormatsRankAtTheTop() {
        assertEquals(2304, desktopAudioQualityRank("Provider · FLAC 24-bit/96 kHz"))
        assertEquals(2304, desktopAudioQualityRank("Provider · FLAC 96/24"))
        assertEquals(1411, desktopAudioQualityRank("Provider · FLAC 44.1/16"))
    }

    @Test
    fun losslessDownloadLabelsRankAboveAnyStreamQuality() {
        assertEquals(1411, desktopAudioQualityRank("Jumo · FLAC"))
        assertEquals(2304, desktopAudioQualityRank("Provider · FLAC 96/24"))
        assertTrue(desktopAudioQualityRank("Jumo · FLAC") >= desktopStreamQualityRank(AudioQuality.HIGH))
    }

    @Test
    fun bitrateDownloadLabelsRankByTheirRate() {
        assertEquals(320, desktopAudioQualityRank("YouTube · 320 kbps"))
        assertEquals(256, desktopAudioQualityRank("MP3 · 256 kbps"))
        assertEquals(128, desktopAudioQualityRank("AAC · 128 kbps"))
    }

    @Test
    fun streamQualityLevelsRankAsExpected() {
        assertEquals(320, desktopStreamQualityRank(AudioQuality.HIGH))
        assertEquals(160, desktopStreamQualityRank(AudioQuality.BALANCED))
        assertEquals(96, desktopStreamQualityRank(AudioQuality.LOW))
    }

    @Test
    fun aLowBitrateCopyLosesToAHigherStreamSetting() {
        assertFalse(desktopAudioQualityRank("MP3 · 256 kbps") >= desktopStreamQualityRank(AudioQuality.HIGH))
        assertTrue(desktopAudioQualityRank("MP3 · 256 kbps") >= desktopStreamQualityRank(AudioQuality.LOW))
    }

    @Test
    fun unknownLabelsRankAtZero() {
        assertEquals(0, desktopAudioQualityRank(null))
        assertEquals(0, desktopAudioQualityRank("Local"))
        assertEquals(0, desktopAudioQualityRank(""))
    }
}
