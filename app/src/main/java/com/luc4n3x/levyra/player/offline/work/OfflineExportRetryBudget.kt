package com.luc4n3x.levyra.player.offline.work

import android.content.SharedPreferences

internal class OfflineExportRetryBudget(private val preferences: SharedPreferences) {
    fun take(workId: String, liveWorkIds: Set<String>): Boolean {
        val editor = preferences.edit()
        preferences.all.keys.filter { it != workId && it !in liveWorkIds }.forEach { editor.remove(it) }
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
