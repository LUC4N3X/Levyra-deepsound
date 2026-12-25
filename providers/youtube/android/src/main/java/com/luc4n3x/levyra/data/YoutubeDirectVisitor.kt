package com.luc4n3x.levyra.data

import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

internal const val KEY_DIRECT_VISITOR_DATA = "direct_visitor_data"
private const val VISITOR_IDENTITY_CHARS = 17
private const val MAX_VISITOR_REPLACEMENTS = 3

internal fun visitorIdentity(visitorData: String): String = visitorData.take(VISITOR_IDENTITY_CHARS)

internal fun acceptsObservedVisitor(current: String, sent: String): Boolean =
    sent.isBlank() || visitorIdentity(sent) == visitorIdentity(current)

internal class YoutubeDirectVisitor(
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val fetchVisitor: suspend () -> String
) {
    private var replacing = false
    private var replacements = 0

    fun current(sharedVisitor: String): String =
        prefs.getString(KEY_DIRECT_VISITOR_DATA, "").orEmpty().ifBlank { sharedVisitor }

    @Synchronized
    fun replaceBlocked(sharedVisitor: String, blocked: String): Boolean {
        if (blocked.isBlank()) return false
        if (replacing || visitorIdentity(current(sharedVisitor)) != visitorIdentity(blocked)) return true
        if (replacements >= MAX_VISITOR_REPLACEMENTS) return false
        replacing = true
        scope.launch { fetchReplacement() }
        return true
    }

    @Synchronized
    fun confirm(sharedVisitor: String, confirmed: String) {
        if (visitorIdentity(current(sharedVisitor)) == visitorIdentity(confirmed)) replacements = 0
    }

    private suspend fun fetchReplacement() {
        try {
            val fresh = fetchVisitor()
            synchronized(this) {
                prefs.edit().putString(KEY_DIRECT_VISITOR_DATA, fresh).apply()
                replacements++
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.w(error, "Blocked guest visitor could not be replaced")
        } finally {
            synchronized(this) { replacing = false }
        }
    }
}
