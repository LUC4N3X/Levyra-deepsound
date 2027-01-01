package com.luc4n3x.levyra.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioVersionFinderTest {

    @Test
    fun theOfficialUploadIsListedOnceAndTheSavedChoiceIsAlwaysVisible() = runTest {
        val finder = AudioVersionFinder(backgroundScope) { listOf(upload("official"), upload("older")) }

        finder.find(request(selected = "saved"))
        assertTrue(finder.state.value.loading)
        runCurrent()

        val state = finder.state.value
        assertFalse(state.loading)
        assertEquals("official", state.official?.videoId)
        assertEquals(listOf("saved", "older"), state.versions.map { it.videoId })
        assertEquals("saved", state.selectedVideoId)
    }

    @Test
    fun aSlowSearchNeverReplacesTheNextSong() = runTest {
        val slow = CompletableDeferred<List<AudioVersionUpload>>()
        val finder = AudioVersionFinder(backgroundScope) { query -> if (query.endsWith("Road")) slow.await() else emptyList() }

        finder.find(request())
        runCurrent()
        finder.find(request().copy(trackId = "next", title = "Shore"))
        runCurrent()
        slow.complete(listOf(upload("older")))
        runCurrent()

        assertEquals("next", finder.state.value.trackId)
        assertTrue(finder.state.value.versions.isEmpty())
        assertFalse(finder.state.value.loading)
    }

    private fun request(selected: String = "official") =
        AudioVersionRequest("song", "Road", "North Wind", 200_000L, "official", selected)

    private fun upload(videoId: String) = AudioVersionUpload(videoId, "North Wind - Road", "Archive", 200_000L, "8 years ago")
}
