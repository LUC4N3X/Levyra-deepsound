package com.luc4n3x.levyra.player.offline.work

import android.content.SharedPreferences

internal class OfflineExportRetryBudget(private val preferences: SharedPreferences) {
    fun trackedWorkIds(): Set<String> = preferences.all.keys.toSet()

    fun take(workId: String, abandonedWorkIds: Set<String>): Boolean {
        val editor = preferences.edit()
        abandonedWorkIds.filter { it != workId }.forEach { editor.remove(it) }
        val used = preferences.getInt(workId, 0)
        val allowed = used < MAX_RETRIES
        if (allowed) editor.putInt(workId, used + 1)
        editor.apply()
        return allowed
    }

    fun clear(workId: String) {
        preferences.edit().remove(workId).apply()
    }

    companion object {
        const val PREFERENCES = "levyra_offline_export_retries"
        private const val MAX_RETRIES = 2
    }
}
