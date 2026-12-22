package com.luc4n3x.levyra.player.offline.work

import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineExportRetryBudgetTest {
    @Test
    fun allowsTwoExportRetriesPerWorkUntilCleared() {
        val budget = OfflineExportRetryBudget(MemoryRadioPreferences())

        assertTrue(budget.take("a", emptySet()))
        assertTrue(budget.take("a", emptySet()))
        assertFalse(budget.take("a", emptySet()))
        assertTrue(budget.take("b", emptySet()))

        budget.clear("a")
        assertTrue(budget.take("a", emptySet()))
    }

    @Test
    fun onlyCountersSeenBeforeTheActiveSnapshotAreDropped() {
        val preferences = MemoryRadioPreferences()
        val budget = OfflineExportRetryBudget(preferences)
        budget.take("old", emptySet())
        repeat(2) { budget.take("live", emptySet()) }
        val candidates = budget.trackedWorkIds()
        budget.take("late", emptySet())

        budget.take("a", candidates - setOf("live"))

        assertEquals(setOf("live", "late", "a"), preferences.all.keys)
        assertFalse(budget.take("live", emptySet()))
        assertEquals(1, preferences.getInt("late", 0))
    }
}
