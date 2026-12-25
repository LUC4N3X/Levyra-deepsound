package com.luc4n3x.levyra.data

import android.os.SystemClock

internal class ConfirmedStreamClients(
    private val ttlMs: Long,
    private val clock: () -> Long = SystemClock::elapsedRealtime
) {
    private class Entry(val scope: String, val videoId: String, val trusted: Boolean, val at: Long)

    private val entries = HashMap<String, Entry>()

    @Synchronized
    fun isTrusted(clientName: String, scope: String): Boolean = current(clientName, scope)?.trusted == true

    @Synchronized
    fun confirm(clientName: String, scope: String, videoId: String): Boolean {
        val previous = current(clientName, scope)
        val trusted = previous != null && (previous.trusted || previous.videoId != videoId)
        entries[clientName] = Entry(scope, videoId, trusted, clock())
        return trusted
    }

    @Synchronized
    fun forget(clientName: String) {
        entries.remove(clientName)
    }

    private fun current(clientName: String, scope: String): Entry? =
        entries[clientName]?.takeIf { it.scope == scope && clock() - it.at in 0..ttlMs }
}
