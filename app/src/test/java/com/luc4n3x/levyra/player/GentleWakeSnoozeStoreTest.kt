package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GentleWakeSnoozeStoreTest {
    @Test
    fun stopForTodaySilencesAnEarlierSnoozeButNotALaterOne() {
        val today = "2026-01-02"
        val stopped = GentleWakeSettings(enabled = true, dismissedDateIso = today)

        assertTrue(isGentleWakeAlarmSuppressed(stopped, true, "", today))
        assertFalse(isGentleWakeAlarmSuppressed(stopped, true, today, today))
        assertTrue(isGentleWakeAlarmSuppressed(stopped, false, today, today))
        assertFalse(isGentleWakeAlarmSuppressed(stopped, true, "", "2026-01-03"))
        assertFalse(isGentleWakeAlarmSuppressed(GentleWakeSettings(), true, "", today))
        assertTrue(isGentleWakeAlarmSuppressed(GentleWakeSettings(), false, "", today))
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
