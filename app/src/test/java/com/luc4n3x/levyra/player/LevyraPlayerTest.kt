package com.luc4n3x.levyra.player

import androidx.media3.common.PlaybackException
import androidx.media3.session.MediaController
import com.luc4n3x.levyra.data.PlaybackSourceIdentity
import com.luc4n3x.levyra.data.TrackJson
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.hasVideoPlaybackPayload
import com.luc4n3x.levyra.viewmodel.playbackIdentity
import com.luc4n3x.levyra.viewmodel.youtubePlayableTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.CALLS_REAL_METHODS
import org.mockito.Mockito.RETURNS_DEFAULTS
import org.mockito.Mockito.mock

class LevyraPlayerTest {
    @Test
    fun trackJsonDoesNotPersistTransientStreamUrl() {
        val json = TrackJson.toJson(track(streamUrl = "https://rr.example.test/audio?sig=abc"))
        val restored = TrackJson.fromJson(json)

        assertEquals("", restored?.streamUrl)
    }

    @Test
    fun trackJsonPersistsYoutubeLoudnessMetadata() {
        val json = TrackJson.toJson(
            track(streamUrl = "").copy(
                youtubeLoudnessDb = 5.5f,
                youtubePerceptualLoudnessDb = 3.25f
            )
        )

        val restored = TrackJson.fromJson(json)

        assertEquals(5.5f, restored?.youtubeLoudnessDb)
        assertEquals(3.25f, restored?.youtubePerceptualLoudnessDb)
    }

    @Test
    fun trackJsonPersistsAudioIdentityAcrossVideoModeRestoration() {
        val json = TrackJson.toJson(
            track(streamUrl = "").copy(
                videoUrl = "https://www.youtube.com/watch?v=video123456",
                audioVideoId = "audio123456"
            )
        )

        val restored = TrackJson.fromJson(json)

        assertEquals("audio123456", restored?.audioVideoId)
    }

    @Test
    fun trackJsonUsesAudioIdentityWhenPersistedVideoUrlIsBlank() {
        val json = TrackJson.toJson(
            track(streamUrl = "").copy(
                id = "video123456",
                videoUrl = "",
                audioVideoId = "audio123456"
            )
        )

        val restored = TrackJson.fromJson(json)

        assertEquals("https://www.youtube.com/watch?v=audio123456", restored?.videoUrl)
        assertEquals("audio123456", restored?.audioVideoId)
        assertEquals("audio123456", restored?.let(PlaybackSourceIdentity::sourceVideoId))
    }

    @Test
    fun playbackIdentitySeparatesTracksWithBlankIds() {
        val first = track(streamUrl = "").copy(
            id = "",
            title = "First song",
            artist = "First artist",
            videoUrl = ""
        )
        val second = track(streamUrl = "").copy(
            id = "",
            title = "Second song",
            artist = "Second artist",
            videoUrl = ""
        )

        assertEquals("first artist|first song", playbackIdentity(first))
        assertEquals("second artist|second song", playbackIdentity(second))
    }

    @Test
    fun youtubePlayableTrackUsesVideoUrlWithoutReplacingCanonicalId() {
        val chartTrack = track(streamUrl = "").copy(
            id = "chart-abc",
            videoUrl = "https://www.youtube.com/watch?v=video123456"
        )

        val playable = youtubePlayableTrack(chartTrack)

        assertEquals("chart-abc", playable?.id)
        assertEquals("https://www.youtube.com/watch?v=video123456", playable?.videoUrl)
    }

    @Test
    fun youtubePlayableTrackRoundTripsOfficialVideoWithoutLosingAudioIdentity() {
        val songTrack = track(streamUrl = "").copy(
            id = "audio123456",
            videoUrl = "https://www.youtube.com/watch?v=audio123456",
            counterpartVideoId = "video123456"
        )

        val video = youtubePlayableTrack(songTrack, preferVideo = true)

        assertEquals("audio123456", video?.id)
        assertEquals("https://www.youtube.com/watch?v=video123456", video?.videoUrl)

        val audio = youtubePlayableTrack(video!!, preferVideo = false)
        assertEquals("audio123456", audio?.id)
        assertEquals("https://www.youtube.com/watch?v=audio123456", audio?.videoUrl)
    }

    @Test
    fun youtubePlayableTrackKeepsCurrentOfficialVideoInsteadOfAudioCounterpart() {
        val officialVideo = track(streamUrl = "").copy(
            id = "video123456",
            videoUrl = "https://www.youtube.com/watch?v=video123456",
            counterpartVideoId = "audio123456",
            videoType = "MUSIC_VIDEO_TYPE_OMV"
        )

        val playable = youtubePlayableTrack(officialVideo, preferVideo = true)

        assertEquals("https://www.youtube.com/watch?v=video123456", playable?.videoUrl)
    }

    @Test
    fun youtubePlayableTrackUsesOfficialCounterpartForAudioTrack() {
        val audioTrack = track(streamUrl = "").copy(
            id = "audio123456",
            videoUrl = "https://www.youtube.com/watch?v=audio123456",
            counterpartVideoId = "video123456",
            videoType = "MUSIC_VIDEO_TYPE_ATV"
        )

        val playable = youtubePlayableTrack(audioTrack, preferVideo = true)

        assertEquals("https://www.youtube.com/watch?v=video123456", playable?.videoUrl)
        assertEquals("audio123456", playable?.audioVideoId)
    }

    @Test
    fun youtubePlayableTrackDoesNotUseUnverifiedCurrentVideoInVideoMode() {
        val unverified = track(streamUrl = "").copy(counterpartVideoId = "")

        assertNull(youtubePlayableTrack(unverified, preferVideo = true))
    }

    @Test
    fun remoteAndTimeoutPlaybackErrorsUseRecoverableStreamPath() {
        assertTrue(isRecoverablePlaybackErrorCode(PlaybackException.ERROR_CODE_REMOTE_ERROR))
        assertTrue(isRecoverablePlaybackErrorCode(PlaybackException.ERROR_CODE_TIMEOUT))
    }

    @Test
    fun onlyDecoderAndUnexpectedErrorsLetAVideoContinueAsAudio() {
        assertTrue(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK))
        assertTrue(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
        assertTrue(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED))
        assertTrue(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED))
        assertFalse(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertFalse(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED))
        assertFalse(isAudioFallbackErrorCode(PlaybackException.ERROR_CODE_DRM_UNSPECIFIED))
    }

    @Test
    fun serviceRecoveryFollowsTheModeOnScreen() {
        val network = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        val decoder = PlaybackException.ERROR_CODE_DECODING_FAILED

        assertFalse(serviceRecoveryAllowsVideo(network, screenVideoMode = false))
        assertTrue(serviceRecoveryAllowsVideo(decoder, screenVideoMode = true))
        assertTrue(serviceRecoveryAllowsVideo(network, screenVideoMode = null))
        assertFalse(serviceRecoveryAllowsVideo(decoder, screenVideoMode = null))
    }

    @Test
    fun aPauseThenANetworkErrorKeepsTheScreenInAudio() {
        assertFalse(
            videoModeAfterHandoff(screenVideoMode = false, serviceRecovering = false, playerFailed = true, loadedVideoMode = true)
        )
        assertFalse(
            videoModeAfterHandoff(screenVideoMode = false, serviceRecovering = true, playerFailed = false, loadedVideoMode = true)
        )
    }

    @Test
    fun theScreenAdoptsTheModeTheServiceAlreadyRestored() {
        assertFalse(
            videoModeAfterHandoff(screenVideoMode = true, serviceRecovering = false, playerFailed = false, loadedVideoMode = false)
        )
        assertTrue(
            videoModeAfterHandoff(screenVideoMode = false, serviceRecovering = false, playerFailed = false, loadedVideoMode = true)
        )
    }

    @Test
    fun aDecoderErrorDuringWatchdogRecoveryResumesUnlessTheUserPaused() {
        assertTrue(playIntentAtRecoveryStart(recoveryInFlight = true, savedIntent = true, playWhenReady = false))
        assertFalse(playIntentAtRecoveryStart(recoveryInFlight = true, savedIntent = false, playWhenReady = false))
        assertTrue(playIntentAtRecoveryStart(recoveryInFlight = false, savedIntent = false, playWhenReady = true))
        assertFalse(playIntentAtRecoveryStart(recoveryInFlight = false, savedIntent = true, playWhenReady = false))
    }

    @Test
    fun resumingDuringRecoveryReplacesAnEarlierPause() {
        val player = mock(LevyraPlayer::class.java, CALLS_REAL_METHODS)

        player.play(track(streamUrl = "https://example.com/audio"))
        player.pause()
        assertFalse(player.recoveryPlayIntent)

        player.play(track(streamUrl = "https://example.com/audio"))
        assertTrue(player.recoveryPlayIntent)
    }

    @Test
    fun handingRecoveryBackResumesAfterTheWatchdogPauseButNotAfterTheUser() {
        val player = mock(LevyraPlayer::class.java, CALLS_REAL_METHODS)
        player.play(track(streamUrl = "https://example.com/audio"))
        player.controller = pausedController()

        player.deferRecoveryToService(screenVideoMode = false)
        assertTrue(player.playWhenReady)

        player.pause()
        player.deferRecoveryToService(screenVideoMode = false)
        assertFalse(player.playWhenReady)
    }

    private fun pausedController(): MediaController {
        var playing = false
        return mock(MediaController::class.java) { call ->
            when (call.method.name) {
                "play" -> playing = true
                "pause" -> playing = false
            }
            if (call.method.name == "getPlayWhenReady") playing else RETURNS_DEFAULTS.answer(call)
        }
    }

    @Test
    fun liveRadioRecoversBehindLiveWindowAndAudioErrorsButNotDrm() {
        assertTrue(isRecoverableLiveRadioErrorCode(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))
        assertTrue(isRecoverableLiveRadioErrorCode(PlaybackException.ERROR_CODE_UNSPECIFIED))
        assertTrue(isRecoverableLiveRadioErrorCode(PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED))
        assertTrue(isRecoverableLiveRadioErrorCode(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED))
        assertFalse(isRecoverableLiveRadioErrorCode(PlaybackException.ERROR_CODE_DRM_UNSPECIFIED))
        assertFalse(isRecoverableLiveRadioErrorCode(PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK))
    }

    private fun track(streamUrl: String): Track = Track(
        id = "video123456",
        title = "Song",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        streamUrl = streamUrl,
        videoUrl = "https://www.youtube.com/watch?v=video123456",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "YouTube Music",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 80,
        cacheScore = 80,
        accentStart = 0,
        accentEnd = 0
    )

    @Test
    fun playingUrlsKeepAudioAndVideoApart() {
        val queued = track("https://rr/old-audio").copy(videoStreamUrl = "https://rr/old-video")

        val split = queued.withPlayingUrls("https://rr/audio", videoMode = true, splitVideoUrl = "https://rr/video")
        assertEquals("https://rr/audio", split.streamUrl)
        assertEquals("https://rr/video", split.videoStreamUrl)

        val muxed = queued.withPlayingUrls("https://rr/muxed", videoMode = true, splitVideoUrl = "")
        assertEquals("https://rr/muxed", muxed.streamUrl)
        assertEquals("https://rr/muxed", muxed.videoStreamUrl)
        assertTrue(muxed.hasVideoPlaybackPayload())

        val audio = queued.withPlayingUrls("https://rr/audio", videoMode = false, splitVideoUrl = "")
        assertEquals("https://rr/audio", audio.streamUrl)
        assertEquals("https://rr/old-video", audio.videoStreamUrl)

        assertEquals(queued, queued.withPlayingUrls("", videoMode = true, splitVideoUrl = "https://rr/video"))
    }

    @Test
    fun normalizationPrefersRelativeLoudnessOverAbsolutePerceptualLoudness() {
        val processor = NormalizationAudioProcessor()

        processor.setYoutubeLoudness(0.98f, -13.01f)

        assertEquals(0.8934f, processor.metadataGain() ?: 0.0f, 0.001f)
    }

    @Test
    fun normalizationReadsPerceptualLoudnessAgainstStreamingReference() {
        val processor = NormalizationAudioProcessor()

        processor.setYoutubeLoudness(null, -8.0f)

        assertEquals(0.5012f, processor.metadataGain() ?: 0.0f, 0.001f)
    }

    @Test
    fun normalizationConvertsPositiveLoudnessToAttenuation() {
        val processor = NormalizationAudioProcessor()

        processor.setYoutubeLoudness(6.0f, null)

        assertEquals(0.5012f, processor.metadataGain() ?: 0.0f, 0.001f)
    }

    @Test
    fun normalizationDoesNotBoostNegativeYoutubeLoudness() {
        val processor = NormalizationAudioProcessor()

        processor.setYoutubeLoudness(-4.0f, null)

        assertEquals(1.0f, processor.metadataGain() ?: 0.0f, 0.0f)
    }
}
