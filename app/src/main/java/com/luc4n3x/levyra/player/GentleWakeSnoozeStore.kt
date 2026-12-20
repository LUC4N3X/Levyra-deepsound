package com.luc4n3x.levyra.player

import android.content.SharedPreferences

internal class GentleWakeSnoozeStore(private val preferences: SharedPreferences) {
    var untilEpochMs: Long
        get() = preferences.getLong(KEY_UNTIL, 0L)
        set(value) {
            preferences.edit().putLong(KEY_UNTIL, value).apply()
        }

    companion object {
        const val PREFERENCES = "levyra_gentle_wake_snooze"
        private const val KEY_UNTIL = "snooze_until_epoch_ms"
    }
}
