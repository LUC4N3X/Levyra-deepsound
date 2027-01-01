package com.luc4n3x.levyra.viewmodel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoLookupPatienceTest {
    private val trusted = CompletableDeferred<Boolean>()
    private val searched = CompletableDeferred<Boolean>()
    private val patience = Job()

    @Test
    fun `a good search answer does not wait for the artist page`() = lookup { waiting ->
        searched.complete(true)
        assertDone(waiting)
    }

    @Test
    fun `a refused search waits for the artist page`() = lookup { waiting ->
        searched.complete(false)
        assertWaiting(waiting)
        trusted.complete(true)
        assertDone(waiting)
    }

    @Test
    fun `a trusted video gives the searches only the remaining patience`() = lookup { waiting ->
        trusted.complete(true)
        assertWaiting(waiting)
        patience.complete()
        assertDone(waiting)
    }

    @Test
    fun `without a trusted video the searches keep their full time`() = lookup { waiting ->
        trusted.complete(false)
        patience.complete()
        assertWaiting(waiting)
        searched.complete(true)
        assertDone(waiting)
    }

    @Test
    fun `a stalled watch page leaves the artist page time to answer`() = runTest {
        val stalledWatch = Job()

        assertFalse(withTimeout(2_500L) { searchesAnswerBeforeArtistPage(stalledWatch, searched) })
    }

    @Test
    fun `the artist page is not asked when the searches already found a video`() = runTest {
        searched.complete(true)

        assertTrue(searchesAnswerBeforeArtistPage(Job().apply { complete() }, searched))
    }

    @Test
    fun `a lookup that dropped the artist page is not complete`() {
        val partial = discovery(artistAnswered = false)
        val complete = discovery(artistAnswered = true)

        assertFalse(partial.allSourcesAnswered)
        assertEquals(600_001L, partial.reusableUntilMs)
        assertTrue(complete.allSourcesAnswered)
        assertEquals(Long.MAX_VALUE, complete.reusableUntilMs)
    }

    private fun discovery(artistAnswered: Boolean) = discoveredVideoSources(
        ranked = emptyList(),
        evidence = emptyMap(),
        officialFound = false,
        watchAnswered = true,
        otherSourcesAnswered = artistAnswered,
        nowMs = 1L
    )

    private fun lookup(check: suspend (Job) -> Unit) = runBlocking {
        val waiting = launch(start = CoroutineStart.UNDISPATCHED) { awaitUsefulVideoLookups(trusted, searched, patience) }
        check(waiting)
    }

    private suspend fun assertWaiting(job: Job) {
        repeat(5) { yield() }
        assertFalse(job.isCompleted)
    }

    private suspend fun assertDone(job: Job) = withTimeout(5_000L) { job.join() }
}
