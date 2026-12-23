package com.luc4n3x.levyra.data

internal data class ClientHealth(
    val successes: Int = 0,
    val failures: Int = 0,
    val consecutiveFailures: Int = 0,
    val averageLatencyMs: Long = Long.MAX_VALUE,
    val blockedUntilMs: Long = 0L,
    val canRecoverAtLowQuality: Boolean = false,
    val updatedAtMs: Long = 0L
) {
    val score: Double
        get() {
            val total = successes + failures
            val reliability = if (total <= 0) 0.5 else successes.toDouble() / total.toDouble()
            val latencyBonus = if (averageLatencyMs == Long.MAX_VALUE) 0.0 else 1_500.0 / averageLatencyMs.coerceAtLeast(50L).toDouble()
            return reliability * 100.0 + latencyBonus - consecutiveFailures * 12.0
        }
}

private const val CLIENT_HEALTH_WINDOW = 40

private val hardBlockMarkers = listOf("http 403", "http 410", "http 429", "sign in", "login")

internal fun clientHealthAfterResolvedStream(
    current: ClientHealth?,
    nowMs: Long,
    latencyMs: Long
): ClientHealth {
    val previous = current ?: ClientHealth()
    val average = if (previous.successes <= 0 || previous.averageLatencyMs == Long.MAX_VALUE) {
        latencyMs
    } else {
        ((previous.averageLatencyMs * 7L) + latencyMs) / 8L
    }
    return previous.copy(
        successes = (previous.successes + 1).coerceAtMost(10_000),
        consecutiveFailures = 0,
        averageLatencyMs = average.coerceAtLeast(1L),
        blockedUntilMs = 0L,
        canRecoverAtLowQuality = false,
        updatedAtMs = nowMs
    )
}

internal fun clientHealthAfterAcceptedStream(health: ClientHealth): ClientHealth =
    if (health.successes + health.failures <= CLIENT_HEALTH_WINDOW) {
        health
    } else {
        health.copy(
            successes = (health.successes / 2).coerceAtLeast(1),
            failures = health.failures / 2
        )
    }

internal fun clientHealthAfterFailure(
    current: ClientHealth?,
    nowMs: Long,
    latencyMs: Long?,
    scope: YoutubeClientFailureScope,
    reason: String,
    allowLowQualityRecovery: Boolean
): ClientHealth {
    val previous = current ?: ClientHealth()
    val failures = (previous.failures + 1).coerceAtMost(10_000)
    if (scope == YoutubeClientFailureScope.TRANSIENT) {
        return previous.copy(failures = failures, updatedAtMs = nowMs)
    }
    val consecutive = (previous.consecutiveFailures + 1).coerceAtMost(100)
    val message = reason.lowercase()
    val hardBlock = hardBlockMarkers.any(message::contains)
    val invalidStream = message.contains("scaduto") || message.contains("stream non valido")
    val averageLatencyMs = when {
        latencyMs == null -> previous.averageLatencyMs
        previous.averageLatencyMs <= 0L || previous.averageLatencyMs == Long.MAX_VALUE -> latencyMs
        else -> ((previous.averageLatencyMs * 3L) + latencyMs) / 4L
    }
    return previous.copy(
        failures = failures,
        consecutiveFailures = consecutive,
        averageLatencyMs = averageLatencyMs,
        blockedUntilMs = nowMs + clientBlockDurationMs(hardBlock, invalidStream, consecutive),
        canRecoverAtLowQuality = allowLowQualityRecovery && invalidStream && !hardBlock,
        updatedAtMs = nowMs
    )
}

private fun clientBlockDurationMs(hardBlock: Boolean, invalidStream: Boolean, consecutiveFailures: Int): Long = when {
    hardBlock -> 10L * 60L * 1000L
    invalidStream || consecutiveFailures >= 4 -> 2L * 60L * 1000L
    consecutiveFailures >= 2 -> 25_000L
    else -> 0L
}
