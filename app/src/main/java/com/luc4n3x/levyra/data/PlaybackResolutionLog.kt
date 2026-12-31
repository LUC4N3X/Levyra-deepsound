package com.luc4n3x.levyra.data

import java.util.UUID
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val MAX_RESOLUTIONS = 24
private const val RESOLUTION_ID_CHARS = 8
private const val UNFINISHED = "unfinished"

internal const val RESOLUTION_MODE_AUDIO = "audio"
internal const val RESOLUTION_MODE_VIDEO = "video"
internal const val NO_SAVED_SOURCE = "no_usable_saved_source"
internal const val ATTEMPT_SUCCESS = "success"

internal class PlaybackAttribution(
    val resolutionId: String,
    val strategy: String
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<PlaybackAttribution>
}

internal data class PlaybackStrategyPlan<T : Enum<T>>(
    val configured: List<T>,
    val order: List<T>,
    val demotions: Map<T, String>
)

internal data class PlaybackStrategyAttempt(
    val outcome: String,
    val latencyMs: Long = 0L,
    val client: String = ""
)

internal data class PlaybackResolution(
    val id: String,
    val mode: String,
    val configured: List<String>,
    val order: List<String>,
    val demotions: Map<String, String>,
    val attempts: Map<String, PlaybackStrategyAttempt> = emptyMap(),
    val clients: List<PlaybackTraceEvent> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("mode", mode)
        .put("configuredOrder", JSONArray(configured))
        .put("effectiveOrder", JSONArray(order))
        .put("demotions", JSONObject(demotions))
        .put(
            "attempts",
            JSONArray(
                attempts.map { (strategy, attempt) ->
                    JSONObject()
                        .put("strategy", strategy)
                        .put("outcome", attempt.outcome)
                        .put("latencyMs", attempt.latencyMs)
                        .put("client", attempt.client)
                }
            )
        )
}

internal fun <T> demotedStrategies(before: List<T>, after: List<T>): List<T> =
    before.filterIndexed { index, strategy ->
        val position = after.indexOf(strategy)
        before.drop(index + 1).any { after.indexOf(it) in 0 until position }
    }

internal fun lastErrorSince(errors: MutableList<String>, index: Int): String? =
    synchronized(errors) { errors.toList() }.drop(index).lastOrNull()

internal fun interruptionOutcome(error: CancellationException): String =
    if (error is TimeoutCancellationException) PlaybackFailureKind.Timeout.name else "cancelled"

internal fun clientAttempts(events: List<PlaybackTraceEvent>, resolutionId: String): List<PlaybackTraceEvent> {
    val (started, finished) = events.filter { it.resolutionId == resolutionId }.partition { it.outcome == TRACE_ATTEMPT }
    val answered = finished.mapTo(mutableSetOf()) { it.strategy to it.profile }
    val silent = started.filterNot { answered.contains(it.strategy to it.profile) }
    return finished + silent.map { it.copy(outcome = UNFINISHED) }
}

internal class PlaybackResolutionLog {
    private val resolutions = ArrayDeque<PlaybackResolution>()

    @Synchronized
    fun <T : Enum<T>> begin(mode: String, plan: PlaybackStrategyPlan<T>): String {
        val id = UUID.randomUUID().toString().take(RESOLUTION_ID_CHARS)
        if (resolutions.size >= MAX_RESOLUTIONS) resolutions.removeLast()
        resolutions.addFirst(
            PlaybackResolution(
                id = id,
                mode = mode,
                configured = plan.configured.map { it.name },
                order = plan.order.map { it.name },
                demotions = plan.demotions.mapKeys { (strategy, _) -> strategy.name }
            )
        )
        return id
    }

    @Synchronized
    fun record(id: String, strategy: String, attempt: PlaybackStrategyAttempt) {
        val index = resolutions.indexOfFirst { it.id == id }
        if (index < 0) return
        val resolution = resolutions[index]
        resolutions[index] = resolution.copy(attempts = resolution.attempts + (strategy to attempt))
    }

    @Synchronized
    fun rejectLastSuccess(id: String, reason: String) {
        val attempts = resolutions.firstOrNull { it.id == id }?.attempts ?: return
        val (strategy, attempt) = attempts.entries.lastOrNull { it.value.outcome == ATTEMPT_SUCCESS } ?: return
        record(id, strategy, attempt.copy(outcome = reason))
    }

    suspend fun <T> attempt(id: String, label: String, block: suspend () -> T): T {
        val startedAt = System.nanoTime()
        record(id, label, PlaybackStrategyAttempt(UNFINISHED))
        try {
            return withContext(PlaybackAttribution(id, label)) { block() }
        } catch (error: CancellationException) {
            record(id, label, PlaybackStrategyAttempt(interruptionOutcome(error), (System.nanoTime() - startedAt) / 1_000_000L))
            throw error
        }
    }

    suspend fun <T : Any> resolveSearchResult(
        resultNumber: Int,
        strategies: List<PlaybackAudioStrategy>,
        errors: MutableList<String>,
        clientOf: (T) -> String,
        resolve: suspend (PlaybackAudioStrategy) -> T?
    ): T? {
        val resolutionId = currentCoroutineContext()[PlaybackAttribution]?.resolutionId.orEmpty()
        for (strategy in strategies) {
            currentCoroutineContext().ensureActive()
            val label = "${PlaybackAudioStrategy.SEARCH.name}#$resultNumber:${strategy.name}"
            val startedAt = System.nanoTime()
            val errorsBefore = errors.size
            val resolved = attempt(resolutionId, label) { resolve(strategy) }
            val latencyMs = (System.nanoTime() - startedAt) / 1_000_000L
            if (resolved != null) {
                record(resolutionId, label, PlaybackStrategyAttempt(ATTEMPT_SUCCESS, latencyMs, clientOf(resolved)))
                return resolved
            }
            val failureKind = playbackStrategyFailureKind(strategy.name, lastErrorSince(errors, errorsBefore))
            record(resolutionId, label, PlaybackStrategyAttempt(failureKind?.name ?: NO_SAVED_SOURCE, latencyMs))
        }
        return null
    }

    @Synchronized
    fun recent(): List<PlaybackResolution> = resolutions.toList()
}
