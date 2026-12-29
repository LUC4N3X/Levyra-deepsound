package com.luc4n3x.levyra.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import timber.log.Timber

private const val CHALLENGE_SWITCH_PAUSE_MS = 10L * 60L * 1000L

internal enum class PoTokenChallengeSource { PAGE, SERVICE }

internal class PoTokenChallengeOrder(
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    @Volatile
    private var preferred = PoTokenChallengeSource.PAGE
    private var switchedAtMs: Long? = null

    @Synchronized
    fun switchAwayFrom(refused: PoTokenChallengeSource): Boolean {
        val now = nowMs()
        if (switchedAtMs?.let { now - it < CHALLENGE_SWITCH_PAUSE_MS } == true) return false
        switchedAtMs = now
        preferred = otherThan(refused)
        return true
    }

    suspend fun <T> firstWorking(build: suspend (PoTokenChallengeSource) -> T): T {
        val first = preferred
        return try {
            build(first)
        } catch (error: Exception) {
            if (error is CancellationException && error !is TimeoutCancellationException) throw error
            Timber.w(error, "BotGuard challenge from %s failed, trying the other source", first)
            build(otherThan(first))
        }
    }

    private fun otherThan(source: PoTokenChallengeSource) = when (source) {
        PoTokenChallengeSource.SERVICE -> PoTokenChallengeSource.PAGE
        PoTokenChallengeSource.PAGE -> PoTokenChallengeSource.SERVICE
    }
}
