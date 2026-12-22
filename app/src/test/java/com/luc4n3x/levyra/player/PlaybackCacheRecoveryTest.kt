package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.data.PlaybackBlockedException
import com.luc4n3x.levyra.data.PlaybackFailureKind
import com.luc4n3x.levyra.data.classifyPlaybackFailureReason
import android.net.Uri
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.luc4n3x.levyra.data.playbackRecoveryPlanFor
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

class PlaybackCacheRecoveryTest {
    private fun invalidatesCache(error: Throwable): Boolean =
        playbackRecoveryPlanFor(classifyPlaybackFailureReason(playbackFailureReasonOf(error))).invalidateCache

    @Test
    fun completeCacheRequiresAKnownLengthFullyPresent() {
        assertTrue(playbackCacheIsComplete(contentLength = 1_000L, cachedLength = 1_000L))
        assertTrue(playbackCacheIsComplete(contentLength = 1_000L, cachedLength = 1_200L))
        assertFalse(playbackCacheIsComplete(contentLength = 1_000L, cachedLength = 999L))
    }

    @Test
    fun partialCacheIsNeverReportedAsComplete() {
        assertFalse(playbackCacheIsComplete(contentLength = 5_000_000L, cachedLength = 384L * 1024L))
        assertFalse(playbackCacheIsComplete(contentLength = 0L, cachedLength = 384L * 1024L))
        assertFalse(playbackCacheIsComplete(contentLength = -1L, cachedLength = 384L * 1024L))
    }

    @Test
    fun failedCachedCopyIsDiscardedByTheKeyItWasReadFromForAnyFailure() {
        val hint = PlaybackCacheHint("abcdefghijk", "levyra:abcdefghijk:stream-v2:itag-251", "audio/webm", 0L)
        val cachedCopy = playbackCacheOnlyUri(hint)
        assertTrue(isPlaybackCacheOnlyUri(cachedCopy))
        assertEquals(
            setOf("levyra:abcdefghijk:stream-v2:itag-251"),
            failedPlaybackCacheKeys(cachedCopy, hint.cacheKey, invalidateCache = false) { setOf("levyra:derived") }
        )
        assertEquals(
            setOf("levyra:derived", "levyra:item"),
            failedPlaybackCacheKeys("https://rr1.googlevideo.com/videoplayback?itag=251", "levyra:item", invalidateCache = true) {
                setOf("levyra:derived")
            }
        )
        assertTrue(
            failedPlaybackCacheKeys("https://rr1.googlevideo.com/videoplayback?itag=251", "levyra:item", invalidateCache = false) {
                setOf("levyra:derived")
            }.isEmpty()
        )
        assertFalse(isPlaybackCacheOnlyUri("https://rr1.googlevideo.com/videoplayback?itag=251"))
    }

    @Test
    fun decoderFailuresDropTheCachedBytesTheyWereDecoding() {
        assertTrue(playbackRecoveryPlanFor(PlaybackFailureKind.Decoder).invalidateCache)
        assertTrue(playbackRecoveryPlanFor(PlaybackFailureKind.Decoder).rotateCodec)
    }

    @Test
    fun discardedKeysMatchTheKeysThePlaybackModeActuallyUses() {
        assertEquals(
            setOf("stream"),
            playbackCacheKeysToDiscard("stream", "video", videoMode = false, hasSeparateVideoStream = false)
        )
        assertEquals(
            setOf("stream"),
            playbackCacheKeysToDiscard("stream", "video", videoMode = false, hasSeparateVideoStream = true)
        )
        assertEquals(
            setOf("video"),
            playbackCacheKeysToDiscard("stream", "video", videoMode = true, hasSeparateVideoStream = false)
        )
        assertEquals(
            setOf("stream", "video"),
            playbackCacheKeysToDiscard("stream", "video", videoMode = true, hasSeparateVideoStream = true)
        )
    }

    @Test
    fun prematureStreamEndIsResumable() {
        assertTrue(isRecoverableStreamEnd(ProtocolException("unexpected end of stream")))
        assertTrue(isRecoverableStreamEnd(EOFException()))
        assertTrue(
            isRecoverableStreamEnd(
                IOException("read failed", ProtocolException("unexpected end of stream"))
            )
        )
    }

    @Test
    fun ordinaryTransportFailuresAreNotTreatedAsResumableStreamEnds() {
        assertFalse(isRecoverableStreamEnd(SocketTimeoutException("timeout")))
        assertFalse(isRecoverableStreamEnd(UnknownHostException("dns")))
        assertFalse(isRecoverableStreamEnd(IOException("connection reset")))
    }

    @Test
    fun temporaryFailuresPreserveCachedBytes() {
        assertFalse(invalidatesCache(SocketTimeoutException("timed out")))
        assertFalse(invalidatesCache(UnknownHostException("dns failure")))
        assertFalse(invalidatesCache(IOException("connection reset")))
        assertFalse(invalidatesCache(ProtocolException("unexpected end of stream")))
        assertFalse(invalidatesCache(IOException("stream expired, http 403 forbidden")))
        assertFalse(invalidatesCache(IOException("http 503 service unavailable")))
    }

    @Test
    fun rangeNotSatisfiableDiscardsTheIncompatibleEntry() {
        assertTrue(invalidatesCache(IOException("http 416 range not satisfiable")))
        assertEquals(
            PlaybackFailureKind.RangeNotSatisfiable,
            classifyPlaybackFailureReason("http 416 range not satisfiable")
        )
    }

    @Test
    fun missingCacheFileDiscardsTheIncompatibleEntry() {
        assertTrue(invalidatesCache(FileNotFoundException("/data/levyra_media_cache/x.exo")))
        assertEquals(
            PlaybackFailureKind.ResourceMissing,
            classifyPlaybackFailureReason("open failed: ENOENT (No such file or directory)")
        )
        assertTrue(invalidatesCache(IOException("open failed: ENOENT (No such file or directory)")))
    }

    @Test
    fun httpNotFoundIsNotMistakenForAMissingCacheFile() {
        assertEquals(PlaybackFailureKind.NotFound, classifyPlaybackFailureReason("http 404 not found"))
        assertFalse(invalidatesCache(IOException("http 404 not found")))
    }

    @Test
    fun failureReasonCarriesTheDecisiveCauseChainEvidence() {
        val reason = playbackFailureReasonOf(
            IOException("load failed", FileNotFoundException("cache span missing"))
        )
        assertTrue(reason.contains("enoent", ignoreCase = true))
        assertTrue(reason.contains("cache span missing"))
    }

    @Test
    fun midStreamTransportResetsAreResumableButCancellationAndConnectFailuresAreNot() {
        assertTrue(
            isTransientStreamTransportFailure(
                IOException("read failed", SocketException("Connection reset"))
            )
        )
        assertTrue(isTransientStreamTransportFailure(SocketTimeoutException("timeout")))
        assertTrue(isTransientStreamTransportFailure(IOException("stream was reset: INTERNAL_ERROR")))
        assertFalse(isTransientStreamTransportFailure(SocketException("Socket closed")))
        assertFalse(isTransientStreamTransportFailure(IOException("Canceled", SocketException("Connection reset"))))
        assertFalse(isTransientStreamTransportFailure(ConnectException("Connection refused")))
        assertFalse(isTransientStreamTransportFailure(UnknownHostException("rr1.googlevideo.com")))
    }

    @Test
    fun resolverConnectivityFailuresKeepPlaybackIntentButContentFailuresDoNot() {
        assertTrue(isTransientNetworkFailure(ConnectException("Failed to connect to youtubei.googleapis.com")))
        assertTrue(isTransientNetworkFailure(UnknownHostException("youtubei.googleapis.com")))
        assertTrue(
            isTransientNetworkFailure(
                IllegalStateException("LevyraExtractor: java.net.ConnectException: Failed to connect to www.youtube.com")
            )
        )
        assertTrue(isTransientNetworkFailure(IOException("isConnected failed: ECONNREFUSED (Connection refused)")))
        assertTrue(
            isTransientNetworkFailure(PlaybackBlockedException("Connessione Internet non disponibile", transientNetwork = true))
        )
        assertFalse(isTransientNetworkFailure(PlaybackBlockedException("Video unavailable")))
        assertFalse(isTransientNetworkFailure(SocketException("Socket closed")))
        assertFalse(isTransientNetworkFailure(IOException("Canceled", SocketException("Connection reset"))))
        assertFalse(isTransientNetworkFailure(IllegalStateException("Sign in to confirm you're not a bot")))
        assertFalse(isTransientNetworkFailure(IOException("stream expired, http 403 forbidden")))
        assertFalse(isTransientNetworkFailure(IllegalStateException("Video unavailable")))
    }

    @Test
    fun loadRetriesAreBoundedAndOnlyForTransientNetworkFailures() {
        val refused = IOException("load failed", ConnectException("ECONNREFUSED"))
        val delays = (1..TRANSIENT_NETWORK_LOAD_RETRIES).map { transientNetworkRetryDelayMs(refused, it) }
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 5_000L, 5_000L, 5_000L, 5_000L, 5_000L), delays)
        assertEquals(
            androidx.media3.common.C.TIME_UNSET,
            transientNetworkRetryDelayMs(refused, TRANSIENT_NETWORK_LOAD_RETRIES + 1)
        )
        assertEquals(
            androidx.media3.common.C.TIME_UNSET,
            transientNetworkRetryDelayMs(IOException("stream expired, http 403 forbidden"), 1)
        )
    }

    @Test
    fun liveRadioLoadRetriesStopEarlySoFailuresSurfaceQuickly() {
        val refused = IOException("load failed", ConnectException("ECONNREFUSED"))
        val delays = (1..LIVE_RADIO_LOAD_RETRIES).map { liveRadioLoadRetryDelayMs(refused, it) }
        assertEquals(listOf(1_000L, 2_000L), delays)
        assertEquals(androidx.media3.common.C.TIME_UNSET, liveRadioLoadRetryDelayMs(refused, LIVE_RADIO_LOAD_RETRIES + 1))
        assertEquals(androidx.media3.common.C.TIME_UNSET, liveRadioLoadRetryDelayMs(IOException("http 404 not found"), 1))
    }

    @Test
    fun liveRadioReconnectsAStalledStationButNotARecoveredOne() {
        assertTrue(liveRadioReconnectNeeded(androidx.media3.common.Player.STATE_BUFFERING))
        assertTrue(liveRadioReconnectNeeded(androidx.media3.common.Player.STATE_IDLE))
        assertTrue(liveRadioReconnectNeeded(androidx.media3.common.Player.STATE_ENDED))
        assertFalse(liveRadioReconnectNeeded(androidx.media3.common.Player.STATE_READY))
    }

    @Test
    fun slowLiveRadioThatKeepsLoadingIsNotRestarted() {
        val buffering = androidx.media3.common.Player.STATE_BUFFERING
        assertFalse(liveRadioReconnectNeeded(buffering, bufferedBeforeMs = 4_000L, bufferedNowMs = 4_600L))
        assertTrue(liveRadioReconnectNeeded(buffering, bufferedBeforeMs = 4_000L, bufferedNowMs = 4_000L))
    }

    @Test
    fun closingTheAppKeepsTheServiceWhileLiveRadioReconnects() {
        val ended = androidx.media3.common.Player.STATE_ENDED
        val idle = androidx.media3.common.Player.STATE_IDLE
        assertTrue(keepServiceAfterTaskRemoval(true, ended, playWhenReady = true, playbackExpected = false, reconnectingLiveRadio = true))
        assertTrue(keepServiceAfterTaskRemoval(true, idle, playWhenReady = true, playbackExpected = false, reconnectingLiveRadio = true))
        assertFalse(keepServiceAfterTaskRemoval(true, ended, playWhenReady = true, playbackExpected = false, reconnectingLiveRadio = false))
        assertFalse(keepServiceAfterTaskRemoval(true, idle, playWhenReady = false, playbackExpected = false, reconnectingLiveRadio = true))
    }

    @Test
    fun closingTheAppDoesNotRetryAStationThatFailedForGood() {
        val idle = androidx.media3.common.Player.STATE_IDLE
        val dropped = androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        val drm = androidx.media3.common.PlaybackException.ERROR_CODE_DRM_UNSPECIFIED
        assertTrue(liveRadioTakeoverNeeded(idle, null))
        assertTrue(liveRadioTakeoverNeeded(idle, dropped))
        assertTrue(liveRadioTakeoverNeeded(androidx.media3.common.Player.STATE_ENDED, null))
        assertFalse(liveRadioTakeoverNeeded(idle, drm))
        assertFalse(liveRadioTakeoverNeeded(androidx.media3.common.Player.STATE_BUFFERING, null))
    }

    @Test
    fun liveRadioRetryBudgetResetsOnlyAfterStablePlayback() {
        val unset = androidx.media3.common.C.TIME_UNSET
        assertEquals(2, liveRadioAttemptsAfterLeavingReady(readyAtMs = 50_000L, nowMs = 52_000L, attempts = 2))
        assertEquals(0, liveRadioAttemptsAfterLeavingReady(readyAtMs = 50_000L, nowMs = 50_000L + LIVE_RADIO_STABLE_MS, attempts = 2))
        assertEquals(2, liveRadioAttemptsAfterLeavingReady(readyAtMs = unset, nowMs = 120_000L, attempts = 2))
    }

    @Test
    fun cronetConnectionResetIsTransientForStreamResumeAndLoadRetries() {
        val cronetReset = cronetReadFailure("net::ERR_CONNECTION_RESET")
        assertTrue(isTransientStreamTransportFailure(cronetReset))
        assertTrue(isTransientNetworkFailure(cronetReset))
        assertEquals(1_000L, transientNetworkRetryDelayMs(cronetReset, 1))
    }

    @Test
    fun cronetResetDoesNotOverrideCancellationClosedSocketsOrHttpErrors() {
        val cronetReset = cronetReadFailure("net::ERR_CONNECTION_RESET")
        val canceled = IOException("Canceled", cronetReset)
        val socketClosed = SocketException("Socket closed").apply { initCause(cronetReset) }
        val forbidden = HttpDataSource.InvalidResponseCodeException(
            403,
            "Forbidden",
            cronetReset,
            emptyMap(),
            DataSpec(Mockito.mock(Uri::class.java)),
            ByteArray(0)
        )
        listOf(canceled, socketClosed, forbidden).forEach { error ->
            assertFalse(isTransientStreamTransportFailure(error))
            assertFalse(isTransientNetworkFailure(error))
        }
        assertEquals(androidx.media3.common.C.TIME_UNSET, transientNetworkRetryDelayMs(forbidden, 1))
    }

    @Test
    fun otherCronetErrorsAreNotTreatedAsConnectionResets() {
        val protocolError = cronetReadFailure("net::ERR_HTTP2_PROTOCOL_ERROR")
        assertFalse(isTransientStreamTransportFailure(protocolError))
        assertFalse(isTransientNetworkFailure(protocolError))
    }

    private fun cronetReadFailure(netError: String): IOException {
        val networkException = IOException(
            "Exception in CronetUrlRequest: $netError, ErrorCode=4, InternalErrorCode=-101, Retryable=false"
        )
        return IOException(networkException.toString(), networkException)
    }
}
