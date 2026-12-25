package com.luc4n3x.levyra.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubePlaybackSecurityCoordinatorTest {

    @Test
    fun poTokenWaitBudgetBoundsTheWholeOperation() {
        val error = runCatching {
            runBlocking {
                withPoTokenWaitBudget(25L) {
                    delay(250L)
                    "unreachable"
                }
            }
        }.exceptionOrNull()

        assertTrue(error is YoutubePoTokenRuntimeUnavailableException)
    }

    @Test
    fun outerTimeoutIsNotConvertedIntoALocalRuntimeFailure() {
        val error = runCatching {
            runBlocking {
                withTimeout(25L) {
                    withPoTokenWaitBudget(1_000L) {
                        delay(250L)
                        "unreachable"
                    }
                }
            }
        }.exceptionOrNull()

        assertTrue(error is TimeoutCancellationException)
        assertFalse(error is YoutubePoTokenRuntimeUnavailableException)
    }

    @Test
    fun successfulWorkReturnsThroughTheBudgetWrapper() = runBlocking {
        assertEquals("ready", withPoTokenWaitBudget(500L) { "ready" })
    }

    @Test
    fun botguardHttpBuildFailureIsLocalizedWithoutLosingItsCause() {
        val source = YoutubePlayerRequestException(403, "BotGuard HTTP 403")
        val localized = localizePoTokenBuildFailure(source)

        assertTrue(localized is YoutubePoTokenRuntimeUnavailableException)
        assertSame(source, localized.cause)
        assertTrue(YoutubePlaybackSecurity.isLocalRuntimeFailure(localized))
    }

    @Test
    fun buildFailureLocalizationPreservesCancellationAndExistingLocalErrors() {
        val cancellation = CancellationException("cancelled")
        val local = YoutubePoTokenRuntimeUnavailableException("already local")

        assertSame(cancellation, localizePoTokenBuildFailure(cancellation))
        assertSame(local, localizePoTokenBuildFailure(local))
    }

    @Test
    fun playbackDeadlineCarriesOnlyTheRemainingBudget() {
        val deadline = safeElapsedDeadline(nowElapsedMs = 1_000L, budgetMs = 4_000L)

        assertEquals(5_000L, deadline)
        assertEquals(
            2_500L,
            remainingPoTokenWaitBudget(
                deadlineElapsedMs = deadline,
                fallbackBudgetMs = 4_000L,
                nowElapsedMs = 2_500L
            )
        )
        assertEquals(
            0L,
            remainingPoTokenWaitBudget(
                deadlineElapsedMs = deadline,
                fallbackBudgetMs = 4_000L,
                nowElapsedMs = 5_500L
            )
        )
    }

    @Test
    fun sessionsWithoutAPlaybackDeadlineUseTheFallbackBudget() {
        assertEquals(
            35_000L,
            remainingPoTokenWaitBudget(
                deadlineElapsedMs = Long.MAX_VALUE,
                fallbackBudgetMs = 35_000L,
                nowElapsedMs = 10_000L
            )
        )
    }

    @Test
    fun elapsedDeadlineSaturatesInsteadOfOverflowing() {
        assertEquals(
            Long.MAX_VALUE,
            safeElapsedDeadline(nowElapsedMs = Long.MAX_VALUE - 5L, budgetMs = 10L)
        )
    }

    @Test
    fun invalidationRetiresOnlyOlderSessions() {
        assertTrue(PoTokenInvalidationPolicy.shouldRetire(sessionVersion = 4L, invalidatedVersion = 5L))
        assertFalse(PoTokenInvalidationPolicy.shouldRetire(sessionVersion = 5L, invalidatedVersion = 5L))
        assertFalse(PoTokenInvalidationPolicy.shouldRetire(sessionVersion = 6L, invalidatedVersion = 5L))
    }

    @Test
    fun replacementIsJoinedWhenTheActiveSessionCannotServe() {
        assertTrue(
            PoTokenReplacementPolicy.shouldJoin(
                hasReplacement = true,
                replacementMatches = true,
                replacementUsable = true,
                hasActive = true,
                activeDiscarded = true,
                activeMatches = true,
                activeUsable = true
            )
        )
        assertTrue(
            PoTokenReplacementPolicy.shouldJoin(
                hasReplacement = true,
                replacementMatches = true,
                replacementUsable = true,
                hasActive = true,
                activeDiscarded = false,
                activeMatches = false,
                activeUsable = true
            )
        )
        assertTrue(
            PoTokenReplacementPolicy.shouldJoin(
                hasReplacement = true,
                replacementMatches = true,
                replacementUsable = true,
                hasActive = true,
                activeDiscarded = false,
                activeMatches = true,
                activeUsable = false
            )
        )
    }

    @Test
    fun healthyActiveSessionWinsOverAReplacementBuild() {
        assertFalse(
            PoTokenReplacementPolicy.shouldJoin(
                hasReplacement = true,
                replacementMatches = true,
                replacementUsable = true,
                hasActive = true,
                activeDiscarded = false,
                activeMatches = true,
                activeUsable = true
            )
        )
    }

    @Test
    fun unusableOrMismatchedReplacementIsNeverJoined() {
        assertFalse(
            PoTokenReplacementPolicy.shouldJoin(
                hasReplacement = true,
                replacementMatches = false,
                replacementUsable = true,
                hasActive = false,
                activeDiscarded = false,
                activeMatches = false,
                activeUsable = false
            )
        )
        assertFalse(
            PoTokenReplacementPolicy.shouldJoin(
                hasReplacement = true,
                replacementMatches = true,
                replacementUsable = false,
                hasActive = false,
                activeDiscarded = false,
                activeMatches = false,
                activeUsable = false
            )
        )
    }

    @Test
    fun visitorIdentitySurvivesARefreshedTimestamp() {
        val first = "Cgs1NDVWSzdIYWx6ZyjarutaaMgoKAklUEgQaAgAe"
        val refreshed = "Cgs1NDVWSzdIYWx6ZyjbrutaaMgoKAklUEgQaAgAe%3D%3D"
        val other = "Cgs3NnRPNUZMUDVjUSjarutaaMgoKAklUEgQaAgAe"

        assertEquals(visitorIdentity(first), visitorIdentity(refreshed))
        assertFalse(visitorIdentity(first) == visitorIdentity(other))
    }

    @Test
    fun blockedVisitorIsReplacedOnceWhileParallelSongsWait() {
        val policy = BlockedVisitorPolicy()

        assertEquals(BlockedVisitorAction.REPLACE, policy.onBlocked("blocked", "blocked"))
        assertEquals(BlockedVisitorAction.WAIT, policy.onBlocked("blocked", "blocked"))
        policy.onReplacementFinished()
        assertEquals(BlockedVisitorAction.WAIT, policy.onBlocked("fresh", "blocked"))
        assertEquals(BlockedVisitorAction.REPLACE, policy.onBlocked("fresh", "fresh"))
    }

    @Test
    fun replacementsStopWhenEveryVisitorIsBlockedAndResumeAfterAConfirmedStream() {
        val policy = BlockedVisitorPolicy()
        repeat(3) { attempt ->
            assertEquals(BlockedVisitorAction.REPLACE, policy.onBlocked("visitor$attempt", "visitor$attempt"))
            policy.onReplacementFinished()
        }

        assertEquals(BlockedVisitorAction.BLAME_CLIENT, policy.onBlocked("visitor3", "visitor3"))
        policy.onConfirmed()
        assertEquals(BlockedVisitorAction.REPLACE, policy.onBlocked("visitor3", "visitor3"))
    }

    @Test
    fun missingVisitorIsNeverBlamedForABlockedStream() {
        assertEquals(BlockedVisitorAction.BLAME_CLIENT, BlockedVisitorPolicy().onBlocked("", ""))
    }

    @Test
    fun ownedCancellationArmsBackoffButScopeShutdownDoesNot() {
        assertTrue(
            PoTokenBuildFailurePolicy.shouldArmBackoff(
                cancellation = true,
                ownerActive = true
            )
        )
        assertFalse(
            PoTokenBuildFailurePolicy.shouldArmBackoff(
                cancellation = true,
                ownerActive = false
            )
        )
        assertTrue(
            PoTokenBuildFailurePolicy.shouldArmBackoff(
                cancellation = false,
                ownerActive = false
            )
        )
    }
}
