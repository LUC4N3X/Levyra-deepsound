package com.luc4n3x.levyra.data

import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

internal const val KEY_DIRECT_VISITOR_DATA = "direct_visitor_data"
private const val VISITOR_IDENTITY_CHARS = 17
private const val MAX_VISITOR_REPLACEMENTS = 3
private const val REPLACEMENT_PAUSE_MS = 5L * 60L * 1000L

internal fun visitorIdentity(visitorData: String): String = visitorData.take(VISITOR_IDENTITY_CHARS)

internal fun acceptsObservedVisitor(current: String, sent: String): Boolean =
    sent.isBlank() || visitorIdentity(sent) == visitorIdentity(current)

internal class YoutubeDirectVisitor(
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val fetchVisitor: suspend () -> String
) {
    private var replacement: Job? = null
    private var replacements = 0
    private var lastReplacementAtMs = 0L

    fun current(sharedVisitor: String): String =
        prefs.getString(KEY_DIRECT_VISITOR_DATA, "").orEmpty().ifBlank { sharedVisitor }

    @Synchronized
    fun replaceBlocked(sharedVisitor: String, blocked: String): Boolean {
        if (blocked.isBlank()) return false
        if (replacement?.isActive == true || wasReplaced(sharedVisitor, blocked)) return true
        if (replacements >= MAX_VISITOR_REPLACEMENTS) {
            if (nowMs() - lastReplacementAtMs < REPLACEMENT_PAUSE_MS) return false
            replacements = 0
        }
        replacement = scope.launch { fetchReplacement() }
        return true
    }

    suspend fun awaitReplacement(sharedVisitor: String, blocked: String): Boolean {
        synchronized(this) { replacement }?.join()
        return wasReplaced(sharedVisitor, blocked)
    }

    @Synchronized
    fun confirm(sharedVisitor: String, confirmed: String) {
        if (!wasReplaced(sharedVisitor, confirmed)) replacements = 0
    }

    private fun wasReplaced(sharedVisitor: String, blocked: String): Boolean =
        visitorIdentity(current(sharedVisitor)) != visitorIdentity(blocked)

    private suspend fun fetchReplacement() {
        try {
            val fresh = fetchVisitor()
            synchronized(this) {
                prefs.edit().putString(KEY_DIRECT_VISITOR_DATA, fresh).apply()
                replacements++
                lastReplacementAtMs = nowMs()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.w(error, "Blocked guest visitor could not be replaced")
        }
    }
}
