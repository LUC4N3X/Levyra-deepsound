package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPriorityPolicyTest {

    @Test
    fun fromStorageDefaultsToDownloaded() {
        assertEquals(PlaybackPriority.DOWNLOADED, PlaybackPriority.fromStorage(null))
        assertEquals(PlaybackPriority.DOWNLOADED, PlaybackPriority.fromStorage(""))
        assertEquals(PlaybackPriority.DOWNLOADED, PlaybackPriority.fromStorage("nonsense"))
        assertEquals(PlaybackPriority.DOWNLOADED, PlaybackPriority.fromStorage("downloaded"))
        assertEquals(PlaybackPriority.ONLINE_WHEN_CONNECTED, PlaybackPriority.fromStorage("online_when_connected"))
        assertEquals(PlaybackPriority.HIGHEST_QUALITY, PlaybackPriority.fromStorage("highest_quality"))
    }

    @Test
    fun downloadedAlwaysWinsForDefaultPriority() {
        assertTrue(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.DOWNLOADED, true, "Low", "High"))
        assertTrue(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.DOWNLOADED, false, null, "High"))
    }

    @Test
    fun onlineWinsWhenConnectedButOfflineFallsBack() {
        assertFalse(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.ONLINE_WHEN_CONNECTED, true, "High", "Low"))
        assertTrue(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.ONLINE_WHEN_CONNECTED, false, "High", "High"))
    }

    @Test
    fun highestQualityKeepsEqualOrBetterDownload() {
        // 320 download vs High stream: keep the local copy
        assertTrue(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.HIGHEST_QUALITY, true, "High", "High"))
        // Lossless download vs anything streaming: keep the local copy
        assertTrue(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.HIGHEST_QUALITY, true, "Lossless", "High"))
        // 128 download vs High stream: stream wins, download stays as fallback
        assertFalse(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.HIGHEST_QUALITY, true, "Low", "High"))
        // Unknown download quality loses so the best stream is fetched
        assertFalse(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.HIGHEST_QUALITY, true, "Unknown", "High"))
        // No network: whatever exists on the device plays
        assertTrue(PlaybackPriorityPolicy.preferDownloadedFirst(PlaybackPriority.HIGHEST_QUALITY, false, "Low", "High"))
    }

    @Test
    fun qualityRankOrdering() {
        assertTrue(PlaybackPriority.qualityRank("Lossless") > PlaybackPriority.qualityRank("High"))
        assertTrue(PlaybackPriority.qualityRank("High") > PlaybackPriority.qualityRank("Low"))
        assertEquals(0, PlaybackPriority.qualityRank(null))
        assertEquals(0, PlaybackPriority.qualityRank("mystery label"))
    }
}
