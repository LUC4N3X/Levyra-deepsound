package com.luc4n3x.levyra.data.donation

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DonationGoalTest {
    private val today = "2026-12-12"
    private val noonToday = 1_797_076_800_000L

    private fun payload(
        date: String = today,
        goal: String = "50",
        raised: String = "12.5",
        supporters: String = "3",
        currency: String = "USD",
        schema: String = "1"
    ) = """{"schemaVersion":$schema,"date":"$date","goal":$goal,"raised":$raised,"supporters":$supporters,"currency":"$currency"}"""

    @Test
    fun parsesValidPayload() {
        val goal = DonationGoalParser.parse(payload(), today)!!
        assertEquals(50.0, goal.goalUsd, 0.0)
        assertEquals(12.5, goal.raisedUsd, 0.0)
        assertEquals(3, goal.supporters)
        assertEquals(0.25f, goal.progress, 0.0001f)
        assertFalse(goal.reached)
    }

    @Test
    fun clampsProgressAndMarksReached() {
        val goal = DonationGoalParser.parse(payload(raised = "80"), today)!!
        assertEquals(1f, goal.progress, 0f)
        assertTrue(goal.reached)
    }

    @Test
    fun staleDayResetsRaisedAndSupporters() {
        val goal = DonationGoalParser.parse(payload(date = "2026-12-11"), today)!!
        assertEquals(today, goal.date)
        assertEquals(0.0, goal.raisedUsd, 0.0)
        assertEquals(0, goal.supporters)
    }

    @Test
    fun rejectsInvalidPayloads() {
        assertNull(DonationGoalParser.parse("not json", today))
        assertNull(DonationGoalParser.parse(payload(schema = "2"), today))
        assertNull(DonationGoalParser.parse(payload(currency = "EUR"), today))
        assertNull(DonationGoalParser.parse(payload(date = "12/12/2026"), today))
        assertNull(DonationGoalParser.parse(payload(goal = "0"), today))
        assertNull(DonationGoalParser.parse(payload(goal = "100001"), today))
        assertNull(DonationGoalParser.parse(payload(raised = "-1"), today))
        assertNull(DonationGoalParser.parse(payload(supporters = "-1"), today))
    }

    @Test
    fun utcDateUsesUtcDay() {
        assertEquals(today, donationGoalUtcDate(noonToday))
    }

    @Test
    fun formatsWholeAndFractionalDollars() {
        assertEquals("$50", formatDonationUsd(50.0, "en-US"))
        assertEquals("$12.50", formatDonationUsd(12.5, "en-US"))
    }

    @Test
    fun formatsDailyPercentWithoutRoundingUpToTheGoal() {
        assertEquals("25%", formatDonationPercent(DonationGoal(today, 50.0, 12.5, 3), "en-US"))
        assertEquals("99%", formatDonationPercent(DonationGoal(today, 50.0, 49.99, 3), "en-US"))
        assertEquals("120%", formatDonationPercent(DonationGoal(today, 50.0, 60.0, 3), "en-US"))
        assertEquals("0%", formatDonationPercent(DonationGoal(today, 50.0, 0.0, 0), "en-US"))
    }

    @Test
    fun updatePromptShowsOnlyAfterAnUpdate() {
        assertTrue(DonationUpdatePrompt.shouldShow(seenVersion = "", currentVersion = "4.0.0", existingUser = true))
        assertTrue(DonationUpdatePrompt.shouldShow(seenVersion = "3.9.0", currentVersion = "4.0.0", existingUser = false))
        assertFalse(DonationUpdatePrompt.shouldShow(seenVersion = "", currentVersion = "4.0.0", existingUser = false))
        assertFalse(DonationUpdatePrompt.shouldShow(seenVersion = "4.0.0", currentVersion = "4.0.0", existingUser = true))
        assertFalse(DonationUpdatePrompt.shouldShow(seenVersion = "3.9.0", currentVersion = "", existingUser = true))
    }

    @Test
    fun blankUrlDisablesRepository() {
        val calls = AtomicInteger()
        val repository = DonationGoalRepository(client(calls) { payload() }, "", "test", CoroutineScope(Dispatchers.Unconfined))
        repository.requestRefresh()
        assertFalse(repository.enabled)
        assertEquals(0, calls.get())
        assertNull(repository.goal.value)
    }

    @Test
    fun repositoryLoadsOnceWithinRefreshInterval() = runBlocking {
        val calls = AtomicInteger()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val repository = DonationGoalRepository(
                client = client(calls) { payload() },
                url = "https://donations.test/v1/goal",
                userAgent = "test",
                scope = scope,
                clock = { noonToday }
            )
            repository.requestRefresh()
            val loaded = withTimeout(5_000) { repository.goal.first { it != null } }!!
            assertEquals(12.5, loaded.raisedUsd, 0.0)
            repository.requestRefresh()
            assertEquals(1, calls.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun newUtcDayResetsTotalAndRefetchesWithinRefreshInterval() = runBlocking {
        val calls = AtomicInteger()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var now = noonToday
        val tomorrow = "2026-12-13"
        try {
            val repository = DonationGoalRepository(
                client = client(calls) { if (calls.get() == 1) payload() else payload(date = tomorrow, raised = "4") },
                url = "https://donations.test/v1/goal",
                userAgent = "test",
                scope = scope,
                clock = { now }
            )
            repository.requestRefresh()
            withTimeout(5_000) { repository.goal.first { it != null } }
            now = noonToday + 24L * 60L * 60L * 1_000L
            repository.requestRefresh()
            val refreshed = withTimeout(5_000) { repository.goal.first { it?.date == tomorrow && it.raisedUsd > 0.0 } }!!
            assertEquals(4.0, refreshed.raisedUsd, 0.0)
            assertEquals(2, calls.get())
        } finally {
            scope.cancel()
        }
    }

    private fun client(calls: AtomicInteger, body: () -> String): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                calls.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body().toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
}
