package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.storage.ListeningEventRecord
import java.util.concurrent.ConcurrentHashMap

internal class ListenTracker(private val elapsedMillis: () -> Long) {
    private var event: ListeningEventRecord? = null
    private var active = false
    private var listenedMs = 0L
    private var savedMs = 0L
    private var lastTickMs: Long? = null

    @Synchronized
    fun begin(started: ListeningEventRecord) {
        event = started
        active = true
        listenedMs = 0L
        savedMs = 0L
        lastTickMs = null
    }

    @Synchronized
    fun isTracking(trackId: String): Boolean = active && event?.trackId == trackId

    @Synchronized
    fun tick() {
        if (!active) return
        val now = elapsedMillis()
        val delta = now - (lastTickMs ?: now)
        if (delta in 1L..MAX_TICK_MS) listenedMs += delta
        lastTickMs = now
    }

    @Synchronized
    fun pause(): ListeningEventRecord? {
        stopClock()
        return takeUnsaved(1L)
    }

    @Synchronized
    fun takeUnsaved(minimumMs: Long): ListeningEventRecord? {
        if (listenedMs - savedMs < minimumMs) return null
        savedMs = listenedMs
        return event?.copy(durationMs = listenedMs)
    }

    @Synchronized
    fun finish(): ListeningEventRecord? {
        stopClock()
        active = false
        return event?.takeIf { listenedMs > 0L }?.copy(durationMs = listenedMs)
    }

    private fun stopClock() {
        if (lastTickMs != null) tick()
        lastTickMs = null
    }

    private companion object {
        const val MAX_TICK_MS = 2_000L
    }
}

internal class UnsavedListens(private val save: (ListeningEventRecord) -> Unit) {
    private val longestByPlay = ConcurrentHashMap<Pair<String, Long>, ListeningEventRecord>()

    fun add(event: ListeningEventRecord) {
        longestByPlay.merge(event.trackId to event.startedAt, event) { kept, added ->
            if (added.durationMs > kept.durationMs) added else kept
        }
    }

    @Synchronized
    fun write() {
        longestByPlay.values.removeIf { event ->
            runCatching { save(event) }.onFailure { error ->
                System.getLogger("Levyra.Desktop").log(System.Logger.Level.WARNING, "Listening time not saved", error)
            }.isSuccess
        }
    }
}
