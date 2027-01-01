package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.domain.AudioQualityTier
import com.luc4n3x.levyra.domain.PlaybackDeliveryMethod
import com.luc4n3x.levyra.domain.PlaybackStreamDescriptor
import com.luc4n3x.levyra.domain.PlaybackStreamKind
import com.luc4n3x.levyra.domain.ResolvedPlaybackManifest
import com.luc4n3x.levyra.domain.Track
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineAudioPreferenceTest {

    @Test
    fun aResolvedStreamIsUsed() = runBlocking {
        val stream = track(streamUrl = "https://audio.example/song")
        assertEquals(stream, streamWithin(1_000L) { stream })
    }

    @Test
    fun aFailedStreamLeavesTheSavedCopy() = runBlocking {
        assertNull(streamWithin(1_000L) { throw IOException("HTTP 403") })
    }

    @Test
    fun aStalledStreamStopsWaiting() = runBlocking {
        assertNull(withTimeout(5_000L) { streamWithin(50L) { awaitCancellation() } })
    }

    @Test
    fun aBlockedConnectionDoesNotHoldTheSavedCopy() = runBlocking {
        val started = System.nanoTime()
        assertNull(streamWithin(50L) { withContext(Dispatchers.IO) { Thread.sleep(2_000L) }; track() })
        assertTrue((System.nanoTime() - started) / 1_000_000L < 1_500L)
    }

    @Test
    fun skippingTheTrackCancelsTheStreamLookup() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val lookup = async {
            streamWithin(60_000L) {
                try {
                    started.complete(Unit)
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
        }
        withTimeout(5_000L) {
            started.await()
            lookup.cancelAndJoin()
            cancelled.await()
        }
        assertTrue(lookup.isCancelled)
    }

    @Test
    fun aFailedStreamIsTriedAgainAfterTheWindow() {
        var now = 0L
        val failures = RecentStreamFailures { now }
        failures.note("one")
        assertTrue("one" in failures)
        assertFalse("two" in failures)
        now = STREAM_FAILURE_WINDOW_MS
        assertFalse("one" in failures)
        failures.note("one")
        failures.forget("one")
        assertFalse("one" in failures)
    }

    @Test
    fun onlyDownloadsOfOnlineTracksReturnToTheirStream() {
        val videoUrl = "https://www.youtube.com/watch?v=AaBbCcDdE01"
        assertTrue(track(source = "Offline", videoUrl = videoUrl).isDownloadedOnlineTrack())
        assertFalse(track(source = "Offline").isDownloadedOnlineTrack())
        assertFalse(track(source = "YouTube Music", videoUrl = videoUrl).isDownloadedOnlineTrack())
    }

    @Test
    fun aResolvedStreamIsRankedByWhatItReallyDelivers() {
        assertEquals(AudioQualityTier.LOSSLESS, streamedWith("audio/flac", 0).streamTier())
        assertEquals(AudioQualityTier.STANDARD, streamedWith("audio/webm", 137_000).streamTier())
        assertNull(streamedWith("audio/webm", 0).streamTier())
        assertNull(track(streamUrl = STREAM_URL).streamTier())
    }

    private fun streamedWith(mimeType: String, bitsPerSecond: Int) = track(streamUrl = STREAM_URL).copy(
        playbackManifest = ResolvedPlaybackManifest(
            sourceVideoId = "AaBbCcDdE01",
            provider = "",
            resolvedAtMs = 0L,
            expiresAtMs = 0L,
            durationMs = 200_000L,
            selectedAudioUrl = STREAM_URL,
            selectedVideoUrl = "",
            streams = listOf(
                PlaybackStreamDescriptor(
                    url = STREAM_URL,
                    kind = PlaybackStreamKind.AUDIO,
                    deliveryMethod = PlaybackDeliveryMethod.PROGRESSIVE,
                    mimeType = mimeType,
                    averageBitrate = bitsPerSecond,
                    selected = true
                )
            )
        )
    )

    private fun track(streamUrl: String = "", source: String = "YouTube Music", videoUrl: String = "") = Track(
        id = "AaBbCcDdE01",
        title = "Song",
        artist = "Artist",
        album = "",
        durationMs = 200_000L,
        streamUrl = streamUrl,
        videoUrl = videoUrl,
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = source,
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )

    private companion object {
        const val STREAM_URL = "https://audio.example/song"
    }
}
