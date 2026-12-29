package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioQualityTierTest {

    @Test
    fun theStreamTierFollowsTheHighQualityMode() {
        assertEquals(AudioQualityTier.STANDARD, expectedStreamTier(false, HighQualityAudioMode.OFF))
        assertEquals(AudioQualityTier.MAX_BITRATE, expectedStreamTier(false, HighQualityAudioMode.AUTOMATIC))
        assertEquals(AudioQualityTier.MAX_BITRATE, expectedStreamTier(false, HighQualityAudioMode.PREFER_320))
        assertEquals(AudioQualityTier.LOSSLESS, expectedStreamTier(false, HighQualityAudioMode.PREFER_LOSSLESS))
    }

    @Test
    fun dataSaverStreamsStayLowInEveryMode() {
        HighQualityAudioMode.entries.forEach { mode ->
            assertEquals(AudioQualityTier.LOW, expectedStreamTier(true, mode))
        }
    }

    @Test
    fun labelsGiveTheirCodecOrStatedBitrate() {
        assertEquals(AudioQualityTier.LOSSLESS, audioQualityTier("Provider · FLAC 24-bit/96 kHz"))
        assertEquals(AudioQualityTier.LOSSLESS, audioQualityTier("PCM · 16bit · 44.1kHz"))
        assertEquals(AudioQualityTier.MAX_BITRATE, audioQualityTier("Provider · ~318 kbps"))
        assertEquals(AudioQualityTier.MAX_BITRATE, audioQualityTier("MP3 · 44.1kHz · 320kbps"))
        assertEquals(AudioQualityTier.HIGH_BITRATE, audioQualityTier("AAC · 256 kbps"))
        assertEquals(AudioQualityTier.STANDARD, audioQualityTier("Opus · 137 kbps · itag 251"))
        assertEquals(AudioQualityTier.LOW, audioQualityTier("AAC · 48 kbps · itag 139"))
        assertNull(audioQualityTier("Local"))
    }

    @Test
    fun filesWithoutAStatedBitrateAreMeasured() {
        assertEquals(AudioQualityTier.STANDARD, savedCopyTier("audio/mp4", 3_300_000L, 200_000L))
        assertEquals(AudioQualityTier.MAX_BITRATE, savedCopyTier("AAC · 16bit · 44.1kHz", 8_000_000L, 200_000L))
        assertEquals(AudioQualityTier.HIGH_BITRATE, savedCopyTier("audio/mp4", 6_400_000L, 200_000L))
        assertEquals(AudioQualityTier.LOSSLESS, savedCopyTier("audio/mp4", 22_000_000L, 200_000L))
        assertEquals(AudioQualityTier.LOSSLESS, savedCopyTier("audio/flac", 0L, 0L))
        assertEquals(AudioQualityTier.LOSSLESS, savedCopyTier("flac", 10_000_000L, 200_000L))
        assertEquals(AudioQualityTier.LOW, savedCopyTier("audio/mp4", 8_000_000L, 0L))
    }
}
