package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class GentleWakeSnoozeStoreTest {
    @Test
    fun snoozeIsReadBackFromStoredPreferencesAndClears() {
        val preferences = MemoryRadioPreferences()
        GentleWakeSnoozeStore(preferences).untilEpochMs = 1_800_000L

        assertEquals(1_800_000L, GentleWakeSnoozeStore(preferences).untilEpochMs)

        GentleWakeSnoozeStore(preferences).untilEpochMs = 0L
        assertEquals(0L, GentleWakeSnoozeStore(preferences).untilEpochMs)
    }
}
