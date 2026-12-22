package com.luc4n3x.levyra.player.offline.work

import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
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
}
