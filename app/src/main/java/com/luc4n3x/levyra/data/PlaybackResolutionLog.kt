package com.luc4n3x.levyra.data

import java.util.UUID
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import org.json.JSONArray
import org.json.JSONObject

private const val MAX_RESOLUTIONS = 24
private const val RESOLUTION_ID_CHARS = 8

internal const val RESOLUTION_MODE_AUDIO = "audio"
internal const val RESOLUTION_MODE_VIDEO = "video"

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
    val attempts: Map<String, PlaybackStrategyAttempt> = emptyMap()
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
    fun recent(): List<PlaybackResolution> = resolutions.toList()
}
