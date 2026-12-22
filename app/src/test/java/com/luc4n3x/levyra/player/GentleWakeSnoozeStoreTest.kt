package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GentleWakeSnoozeStoreTest {
    @Test
    fun stopForTodaySilencesEvenASnoozedAlarm() {
        val stopped = GentleWakeSettings(enabled = true, dismissedDateIso = "2026-01-02")

        assertTrue(isGentleWakeAlarmSuppressed(stopped, wasSnoozed = true, todayIso = "2026-01-02"))
        assertFalse(isGentleWakeAlarmSuppressed(stopped, wasSnoozed = true, todayIso = "2026-01-03"))
        assertFalse(isGentleWakeAlarmSuppressed(GentleWakeSettings(), wasSnoozed = true, todayIso = "2026-01-02"))
        assertTrue(isGentleWakeAlarmSuppressed(GentleWakeSettings(), wasSnoozed = false, todayIso = "2026-01-02"))
    }

    @Test
    fun snoozeIsReadBackFromStoredPreferencesAndClears() {
        val preferences = MemoryRadioPreferences()
        GentleWakeSnoozeStore(preferences).untilEpochMs = 1_800_000L

        assertEquals(1_800_000L, GentleWakeSnoozeStore(preferences).untilEpochMs)

        GentleWakeSnoozeStore(preferences).untilEpochMs = 0L
        assertEquals(0L, GentleWakeSnoozeStore(preferences).untilEpochMs)
    }
}
