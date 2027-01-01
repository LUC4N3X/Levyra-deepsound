package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.PlaybackSingleFlight
import com.luc4n3x.levyra.domain.Track
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSourceSelectionTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lookups = PlaybackSingleFlight<String, Track?>(scope)
    private val searchedVideos = CopyOnWriteArrayList<String>()
    private val searchStarted = CompletableDeferred<Unit>()
    private val network = CompletableDeferred<Unit>()
    private val knownVideos = mutableSetOf<String>()
    private var foundVideo: Track? = track("video")
    private var previousVideoPlaying = true
    private val selection = PlaybackSourceSelection(
        knowsVideo = { it.id in knownVideos },
        findVideo = { requested ->
            lookups.run(requested.id) {
                searchedVideos += requested.id
                searchStarted.complete(Unit)
                network.await()
                foundVideo
            }
        },
        findAudio = { track("audio") },
        stopCurrentPlayback = { previousVideoPlaying = false }
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `a skip silences the previous video while the next one is still being looked up`() = runBlocking {
        val skip = async(start = CoroutineStart.UNDISPATCHED) { selection.forPlayback(track("next"), videoMode = true) }

        assertFalse(previousVideoPlaying)
        assertFalse(skip.isCompleted)
        network.complete(Unit)
        assertEquals("video", withTimeout(5_000L) { skip.await() }.id)
    }

    @Test
    fun `a skip to the track being prepared waits for that same lookup`() = runBlocking {
        val slot = QueuePrefetchSlot()
        slot.launchIn(scope) { preparing ->
            preparing.set(setOf("next"))
            selection.forPrefetch(track("next"), videoMode = true)
        }
        withTimeout(5_000L) { searchStarted.await() }

        slot.cancelUnlessPreparing("next")
        val skip = async(start = CoroutineStart.UNDISPATCHED) { selection.forPlayback(track("next"), videoMode = true) }
        network.complete(Unit)

        assertEquals("video", withTimeout(5_000L) { skip.await() }.id)
        assertEquals(listOf("next"), searchedVideos)
    }

    @Test
    fun `a video that is already known starts without stopping the previous one first`() = runBlocking {
        knownVideos += "next"
        network.complete(Unit)

        assertEquals("video", selection.forPlayback(track("next"), videoMode = true).id)
        assertTrue(previousVideoPlaying)
    }

    @Test
    fun `songs and clips without a music video keep their own source`() = runBlocking {
        val short = track("short", videoUrl = "https://www.youtube.com/shorts/short")

        listOf(
            track("next") to false,
            short to true,
            track("story-post:1") to true,
            track("pc:1") to true
        ).forEach { (requested, videoMode) ->
            assertEquals("audio", selection.forPlayback(requested, videoMode).id)
            assertEquals("audio", selection.forPrefetch(requested, videoMode)?.id)
        }
        assertTrue(previousVideoPlaying)
        assertTrue(searchedVideos.isEmpty())
    }

    @Test
    fun `a track without a video plays as requested`() = runBlocking {
        foundVideo = null
        network.complete(Unit)

        assertEquals("next", selection.forPlayback(track("next"), videoMode = true).id)
    }

    private fun track(id: String, videoUrl: String = "") = Track(
        id = id,
        title = "Title",
        artist = "Artist",
        album = "Album",
        durationMs = 60_000L,
        streamUrl = "",
        videoUrl = videoUrl,
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "YouTube Music",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 70,
        cacheScore = 70,
        accentStart = 0,
        accentEnd = 0
    )
}
