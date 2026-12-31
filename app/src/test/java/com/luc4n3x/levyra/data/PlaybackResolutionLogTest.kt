package com.luc4n3x.levyra.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResolutionLogTest {
    private val plan = PlaybackStrategyPlan(
        configured = listOf(PlaybackVideoStrategy.PERSISTED, PlaybackVideoStrategy.STANDARD, PlaybackVideoStrategy.REEL),
        order = listOf(PlaybackVideoStrategy.STANDARD, PlaybackVideoStrategy.REEL, PlaybackVideoStrategy.PERSISTED),
        demotions = mapOf(PlaybackVideoStrategy.PERSISTED to "low_score")
    )

    @Test
    fun onlyStrategiesOvertakenByALaterOneAreDemoted() {
        assertEquals(listOf("a"), demotedStrategies(listOf("a", "b", "c"), listOf("b", "c", "a")))
        assertEquals(listOf("a", "b"), demotedStrategies(listOf("a", "b", "c"), listOf("c", "a", "b")))
        assertEquals(emptyList<String>(), demotedStrategies(listOf("a", "b", "c"), listOf("a", "c")))
    }

    @Test
    fun aFinalResultReplacesItsPlaceholderWithoutChangingTheAttemptOrder() {
        val log = PlaybackResolutionLog()
        val id = log.begin(RESOLUTION_MODE_VIDEO, plan)
        log.record(id, "STANDARD", PlaybackStrategyAttempt("muxed_only", 300L))
        log.record(id, "REEL", PlaybackStrategyAttempt("Network", 40L))
        log.record(id, "STANDARD", PlaybackStrategyAttempt("success", 300L, "VISIONOS"))

        val attempts = log.recent().single().attempts
        assertEquals(listOf("STANDARD", "REEL"), attempts.keys.toList())
        assertEquals("success", attempts.getValue("STANDARD").outcome)
    }

    @Test
    fun anInterruptedAttemptSaysWhetherTheDeadlineOrTheUserStoppedIt() = runBlocking {
        val log = PlaybackResolutionLog()
        val late = log.begin(RESOLUTION_MODE_VIDEO, plan)
        withTimeoutOrNull(30L) { log.attempt(late, "STANDARD") { awaitCancellation() } }
        val skipped = log.begin(RESOLUTION_MODE_VIDEO, plan)
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            log.attempt(skipped, "STANDARD") { awaitCancellation() }
        }
        assertEquals("unfinished", log.recent().first().attempts.getValue("STANDARD").outcome)
        job.cancelAndJoin()

        val (skippedAttempt, lateAttempt) = log.recent().map { it.attempts.getValue("STANDARD") }
        assertEquals("cancelled", skippedAttempt.outcome)
        assertEquals("Timeout", lateAttempt.outcome)
        assertTrue(lateAttempt.latencyMs >= 20L)
    }

    @Test
    fun clientsOfOtherResolutionsAreLeftOutAndSilentOnesStayUnfinished() {
        fun event(profile: String, outcome: String, resolutionId: String = "a") =
            PlaybackTraceEvent(0L, "resolve", profile, "audio", 5L, outcome, "", resolutionId, "DIRECT")
        val events = listOf(
            event("VISIONOS", "attempt"),
            event("ANDROID_VR", "attempt"),
            event("IOS", "success", resolutionId = "b"),
            event("VISIONOS", "Forbidden")
        )

        assertEquals(
            listOf("VISIONOS" to "Forbidden", "ANDROID_VR" to "unfinished"),
            clientAttempts(events, "a").map { it.profile to it.outcome }
        )
    }

    @Test
    fun oldResolutionsAreDroppedAndLateResultsForThemAreIgnored() {
        val log = PlaybackResolutionLog()
        val first = log.begin(RESOLUTION_MODE_VIDEO, plan)
        repeat(40) { log.begin(RESOLUTION_MODE_VIDEO, plan) }
        log.record(first, "STANDARD", PlaybackStrategyAttempt("success"))

        assertEquals(24, log.recent().size)
        assertTrue(log.recent().none { it.id == first || it.attempts.isNotEmpty() })
    }

    @Test
    fun exportKeepsConfiguredAndEffectiveOrderApart() {
        val log = PlaybackResolutionLog()
        val id = log.begin(RESOLUTION_MODE_VIDEO, plan)
        log.record(id, "STANDARD", PlaybackStrategyAttempt("success", 300L, "VISIONOS"))

        val json = log.recent().single().toJson()
        assertEquals("PERSISTED", json.getJSONArray("configuredOrder").getString(0))
        assertEquals("STANDARD", json.getJSONArray("effectiveOrder").getString(0))
        assertEquals("low_score", json.getJSONObject("demotions").getString("PERSISTED"))
        assertEquals("VISIONOS", json.getJSONArray("attempts").getJSONObject(0).getString("client"))
    }
}
