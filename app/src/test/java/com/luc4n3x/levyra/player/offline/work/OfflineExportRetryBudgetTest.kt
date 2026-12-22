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

        assertTrue(budget.take("a"))
        assertTrue(budget.take("a"))
        assertFalse(budget.take("a"))
        assertTrue(budget.take("b"))

        budget.clear("a")
        assertTrue(budget.take("a"))
    }

    @Test
    fun abandonedCountersStayBounded() {
        val preferences = MemoryRadioPreferences()
        val budget = OfflineExportRetryBudget(preferences)

        repeat(OfflineExportRetryBudget.MAX_TRACKED_WORK * 3) { budget.take("work-$it") }

        assertTrue(preferences.all.size <= OfflineExportRetryBudget.MAX_TRACKED_WORK)
        assertEquals(1, preferences.getInt("work-${OfflineExportRetryBudget.MAX_TRACKED_WORK * 3 - 1}", 0))
    }
}
