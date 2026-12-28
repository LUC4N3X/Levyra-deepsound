package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeDirectVisitorTest {
    private val preferences = MemoryRadioPreferences()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private var fetches = 0
    private var nowMs = 0L
    private val directVisitor = YoutubeDirectVisitor(preferences, scope, { nowMs }) { visitor(++fetches) }

    @Test
    fun sharedVisitorIsUsedUntilYoutubeBlocksIt() {
        assertEquals(SHARED, directVisitor.current(SHARED))
        assertTrue(directVisitor.replaceBlocked(SHARED, SHARED))
        assertEquals(visitor(1), directVisitor.current(SHARED))
    }

    @Test
    fun replacementSurvivesAnAppRestart() {
        directVisitor.replaceBlocked(SHARED, SHARED)

        val restarted = YoutubeDirectVisitor(preferences, scope) { error("must not fetch") }

        assertEquals(visitor(1), restarted.current(SHARED))
    }

    @Test
    fun parallelSongsShareOneReplacement() {
        val pending = CompletableDeferred<String>()
        val slow = YoutubeDirectVisitor(preferences, scope) {
            fetches++
            pending.await()
        }

        repeat(3) { assertTrue(slow.replaceBlocked(SHARED, SHARED)) }
        assertEquals(SHARED, slow.current(SHARED))
        pending.complete(visitor(1))

        assertEquals(1, fetches)
        assertEquals(visitor(1), slow.current(SHARED))
    }

    @Test
    fun lateRefusalOfTheOldVisitorKeepsTheNewOne() {
        directVisitor.replaceBlocked(SHARED, SHARED)

        assertTrue(directVisitor.replaceBlocked(SHARED, SHARED))

        assertEquals(1, fetches)
        assertEquals(visitor(1), directVisitor.current(SHARED))
    }

    @Test
    fun replacementsStopAfterThreeBlockedVisitorsAndResumeAfterAGoodStream() {
        repeat(3) { assertTrue(blockCurrentVisitor()) }
        assertFalse(blockCurrentVisitor())
        assertEquals(3, fetches)

        directVisitor.confirm(SHARED, directVisitor.current(SHARED))

        assertTrue(blockCurrentVisitor())
        assertEquals(4, fetches)
    }

    @Test
    fun replacementsResumeAfterAPause() {
        repeat(3) { blockCurrentVisitor() }

        nowMs += 5L * 60L * 1000L - 1L
        assertFalse(blockCurrentVisitor())
        nowMs += 1L

        assertTrue(blockCurrentVisitor())
        assertEquals(4, fetches)
    }

    @Test
    fun aRefusedSongWaitsForTheFreshVisitor() = runBlocking {
        val pending = CompletableDeferred<String>()
        val slow = YoutubeDirectVisitor(preferences, scope) { pending.await() }
        slow.replaceBlocked(SHARED, SHARED)

        val replaced = async(Dispatchers.Unconfined) { slow.awaitReplacement(SHARED, SHARED) }
        assertFalse(replaced.isCompleted)
        pending.complete(visitor(1))

        assertTrue(replaced.await())
    }

    @Test
    fun aRefusedSongIsNotRetriedWhenNoFreshVisitorArrives() = runBlocking {
        val offline = YoutubeDirectVisitor(preferences, scope) { throw IOException("offline") }
        offline.replaceBlocked(SHARED, SHARED)

        assertFalse(offline.awaitReplacement(SHARED, SHARED))
    }

    @Test
    fun lateSuccessOfAReplacedVisitorDoesNotRestoreTheReplacements() {
        repeat(3) { blockCurrentVisitor() }

        directVisitor.confirm(SHARED, visitor(2))

        assertFalse(blockCurrentVisitor())
        assertEquals(3, fetches)
    }

    @Test
    fun failedFetchesKeepTheVisitorAndNeverUseUpTheReplacements() {
        var offline = true
        val flaky = YoutubeDirectVisitor(preferences, scope) { if (offline) throw IOException("offline") else visitor(9) }

        repeat(4) { assertTrue(flaky.replaceBlocked(SHARED, SHARED)) }
        assertEquals(SHARED, flaky.current(SHARED))
        offline = false
        assertTrue(flaky.replaceBlocked(SHARED, SHARED))

        assertEquals(visitor(9), flaky.current(SHARED))
    }

    @Test
    fun refusalWithoutAVisitorIsNotBlamedOnTheVisitor() {
        assertFalse(directVisitor.replaceBlocked("", ""))
        assertEquals(0, fetches)
    }

    @Test
    fun observedVisitorIsAcceptedOnlyForTheSameIdentity() {
        val refreshed = SHARED.replaceRange(19, 23, "rbru")

        assertTrue(acceptsObservedVisitor(current = SHARED, sent = refreshed))
        assertTrue(acceptsObservedVisitor(current = "", sent = ""))
        assertFalse(acceptsObservedVisitor(current = SHARED, sent = visitor(1)))
        assertFalse(acceptsObservedVisitor(current = "", sent = SHARED))
    }

    private fun blockCurrentVisitor(): Boolean = directVisitor.replaceBlocked(SHARED, directVisitor.current(SHARED))

    private fun visitor(number: Int): String = "CgtWaXNpdG9yMDAw${number}yjarutaaMgoKAklUEgQaAgAe"

    private companion object {
        const val SHARED = "Cgs1NDVWSzdIYWx6ZyjarutaaMgoKAklUEgQaAgAe"
    }
}
