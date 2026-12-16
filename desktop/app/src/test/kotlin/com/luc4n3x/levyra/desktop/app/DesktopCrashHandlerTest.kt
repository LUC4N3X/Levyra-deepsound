package com.luc4n3x.levyra.desktop.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopCrashHandlerTest {
    private val memorySuffix = Regex(""" \[java \d+ MB]$""")

    @Test
    fun recentActivityKeepsTheNewestScreensWithRelativeAgesAndMemory() {
        repeat(30) { DesktopCrashHandler.record("screen step $it") }
        val lines = DesktopCrashHandler.recentActivity(System.nanoTime() + 90_000_000_000).lines()

        assertEquals(24, lines.size)
        assertTrue(lines.first().replace(memorySuffix, "").endsWith("screen step 6"))
        assertTrue(lines.last().replace(memorySuffix, "").endsWith("screen step 29"))
        assertTrue(lines.all { memorySuffix.containsMatchIn(it) })
        assertTrue(lines.all { it.startsWith("-1m30s ") || it.startsWith("-1m29s ") })
    }

    @Test
    fun recentActivityCollapsesRepeatedEvents() {
        repeat(5) { DesktopCrashHandler.record("screen repeated") }
        val last = DesktopCrashHandler.recentActivity().lines().last()

        assertTrue(last.replace(memorySuffix, "").endsWith("screen repeated (x5)"))
    }
}
