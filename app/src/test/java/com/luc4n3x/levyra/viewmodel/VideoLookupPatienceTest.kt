package com.luc4n3x.levyra.viewmodel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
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

    private fun lookup(check: suspend (Job) -> Unit) = runBlocking {
        val waiting = launch(start = CoroutineStart.UNDISPATCHED) { awaitUsefulVideoLookups(trusted, searched, patience) }
        check(waiting)
    }

    private suspend fun assertWaiting(job: Job) {
        repeat(5) { yield() }
        assertFalse(job.isCompleted)
    }

    private suspend fun assertDone(job: Job) {
        repeat(5) { yield() }
        assertTrue(job.isCompleted)
    }
}
