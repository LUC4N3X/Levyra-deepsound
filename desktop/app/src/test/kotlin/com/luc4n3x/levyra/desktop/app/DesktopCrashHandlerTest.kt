package com.luc4n3x.levyra.desktop.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopCrashHandlerTest {
    @Test
    fun recentActivityKeepsTheNewestScreensWithRelativeAges() {
        repeat(20) { DesktopCrashHandler.record("screen step $it") }
        val lines = DesktopCrashHandler.recentActivity(System.nanoTime() + 90_000_000_000).lines()

        assertEquals(16, lines.size)
        assertTrue(lines.first().endsWith("screen step 4"))
        assertTrue(lines.last().endsWith("screen step 19"))
        assertTrue(lines.all { it.startsWith("-1m30s ") || it.startsWith("-1m29s ") })
    }
}
