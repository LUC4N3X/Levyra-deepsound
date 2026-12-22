package com.luc4n3x.levyra.player.offline.work

import android.content.SharedPreferences

internal class OfflineExportRetryBudget(private val preferences: SharedPreferences) {
    fun take(workId: String): Boolean {
        val used = preferences.getInt(workId, 0)
        if (used >= MAX_RETRIES) return false
        preferences.edit().putInt(workId, used + 1).apply()
        return true
    }

    fun clear(workId: String) {
        preferences.edit().remove(workId).apply()
    }

    companion object {
        const val PREFERENCES = "levyra_offline_export_retries"
        private const val MAX_RETRIES = 2
    }
}
