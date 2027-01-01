package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.AudioVersionChoices
import com.luc4n3x.levyra.data.VideoSourceChoiceStore
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.domain.ResolvedPlaybackManifest
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AudioVersionControllerTest {
    @Before
    fun openStore() = AudioVersionChoices.use(VideoSourceChoiceStore(MemoryRadioPreferences()))

    @After
    fun reset() {
        AudioVersionChoices.use(null)
        LocalModePolicy.resetForTest()
    }

    @Test
    fun localModeOffersNoOnlineSearch() {
        assertTrue(offersAudioVersions(playing(OFFICIAL)))
        LocalModePolicy.resetForTest(true)
        assertFalse(offersAudioVersions(playing(OFFICIAL)))
    }

    @Test
    fun theSameChoiceRestartsOnlyWhenAnotherUploadIsLoaded() = runTest {
        val controller = AudioVersionController(backgroundScope) { emptyList() }
        controller.load(playing(OFFICIAL))

        assertFalse(controller.choose(playing(OFFICIAL), OFFICIAL))
        assertTrue(controller.choose(playing(OFFICIAL), OLDER))
        assertFalse(controller.choose(playing(OLDER), OLDER))
        assertTrue(controller.choose(playing(OFFICIAL), OLDER))
    }

    private fun playing(videoId: String) = Track(
        id = OFFICIAL,
        title = "Road",
        artist = "North Wind",
        album = "Album",
        durationMs = 180_000L,
        streamUrl = STREAM,
        videoUrl = "https://www.youtube.com/watch?v=$OFFICIAL",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "YouTube Music",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0,
        playbackManifest = ResolvedPlaybackManifest(
            sourceVideoId = videoId,
            provider = "youtube",
            resolvedAtMs = 0L,
            expiresAtMs = 0L,
            durationMs = 180_000L,
            selectedAudioUrl = STREAM,
            selectedVideoUrl = "",
            streams = emptyList()
        )
    )

    private companion object {
        const val OFFICIAL = "official001"
        const val OLDER = "olderCopy01"
        const val STREAM = "https://audio.example/stream"
    }
}
