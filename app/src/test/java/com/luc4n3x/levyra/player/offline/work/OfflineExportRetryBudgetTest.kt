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
        val live = setOf("a", "b")

        assertTrue(budget.take("a", live))
        assertTrue(budget.take("a", live))
        assertFalse(budget.take("a", live))
        assertTrue(budget.take("b", live))

        budget.clear("a")
        assertTrue(budget.take("a", live))
    }

    @Test
    fun abandonedCountersAreDroppedWhileLiveOnesStayExhausted() {
        val preferences = MemoryRadioPreferences()
        val budget = OfflineExportRetryBudget(preferences)
        repeat(2) { budget.take("live", setOf("live")) }
        repeat(50) { budget.take("old-$it", setOf("live", "old-$it")) }

        budget.take("new", setOf("live", "new"))

        assertEquals(setOf("live", "new"), preferences.all.keys)
        assertFalse(budget.take("live", setOf("live", "new")))
    }
}
