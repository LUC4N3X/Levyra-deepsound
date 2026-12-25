package com.luc4n3x.levyra.domain

import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningBreakdownStatsTest {
    private val zone = ZoneId.of("Europe/Rome")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun shareBelowOnePercentIsNotShownAsZero() {
        val english = NumberFormat.getPercentInstance(Locale.ENGLISH)
        val turkish = NumberFormat.getPercentInstance(Locale.forLanguageTag("tr"))

        assertEquals("<1%", formatListeningShare(0, 540_000L, english))
        assertEquals("0%", formatListeningShare(0, 0L, english))
        assertEquals("1%", formatListeningShare(1, 540_000L, english))
        assertEquals("29%", formatListeningShare(29, 540_000L, english))
        assertEquals("%25", formatListeningShare(25, 540_000L, turkish))
        assertEquals("<%1", formatListeningShare(0, 540_000L, turkish))
    }

    @Test
    fun sessionsSplitOnlyWhenGapExceedsThirtyMinutes() {
        val minute = 60_000L
        val firstStart = epoch(2026, 10, 1, 9, 0)
        val events = listOf(
            ListeningSessionSpan(firstStart, 3 * minute),
            ListeningSessionSpan(firstStart + 33 * minute, 4 * minute),
            ListeningSessionSpan(firstStart + 68 * minute, 5 * minute)
        )

        val summary = ListeningSessionStats.summarize(events, previousSessionCount = 1, zone = zone)

        assertTrue(summary.hasSignal)
        assertEquals(2, summary.sessionCount)
        assertEquals(7 * minute, summary.longestSessionMs)
        assertEquals(epoch(2026, 10, 1, 0, 0), summary.longestSessionDayEpochMs)
        assertEquals(6 * minute, summary.averageSessionMs)
        assertEquals(100, summary.trendPercent)
    }

    @Test
    fun sessionsMergeUnsortedAndOverlappingEventsAndTrackLongestDay() {
        val minute = 60_000L
        val day1 = epoch(2026, 10, 2, 10, 0)
        val day2 = epoch(2026, 10, 5, 21, 15)
        val events = listOf(
            ListeningSessionSpan(day2 + 2 * minute, 12 * minute),
            ListeningSessionSpan(day1, 5 * minute),
            ListeningSessionSpan(day2, 10 * minute),
            ListeningSessionSpan(0L, 4 * minute),
            ListeningSessionSpan(day1 + minute, 0L)
        )

        val summary = ListeningSessionStats.summarize(events, zone = zone)

        assertEquals(2, summary.sessionCount)
        assertEquals(22 * minute, summary.longestSessionMs)
        assertEquals(epoch(2026, 10, 5, 0, 0), summary.longestSessionDayEpochMs)
        assertNull(summary.trendPercent)
    }

    @Test
    fun emptySessionEventsReturnEmptySummary() {
        val summary = ListeningSessionStats.summarize(emptyList(), previousSessionCount = 4, zone = zone)

        assertFalse(summary.hasSignal)
        assertEquals(0, summary.sessionCount)
        assertEquals(0L, summary.longestSessionMs)
        assertNull(summary.trendPercent)
    }

    @Test
    fun genresMergeCaseInsensitivelyDropPlaceholdersAndComputeHonestCoverage() {
        val samples = listOf(
            ListeningGenreSample("  hip-hop/rap  ", listenedMs = 120_000L, plays = 2),
            ListeningGenreSample("Hip-Hop/Rap", listenedMs = 180_000L, plays = 3),
            ListeningGenreSample("Rock", listenedMs = 100_000L, plays = 2),
            ListeningGenreSample("Unknown", listenedMs = 90_000L, plays = 1),
            ListeningGenreSample("   ", listenedMs = 50_000L, plays = 1),
            ListeningGenreSample("Music", listenedMs = 60_000L, plays = 1)
        )

        val breakdown = ListeningGenreStats.build(
            samples = samples,
            totalListenedMs = 800_000L,
            totalPlays = 12
        )

        assertTrue(breakdown.hasSignal)
        assertEquals(2, breakdown.genres.size)
        assertEquals("Hip-Hop/Rap", breakdown.genres[0].name)
        assertEquals(300_000L, breakdown.genres[0].listenedMs)
        assertEquals(5, breakdown.genres[0].plays)
        assertEquals(75, breakdown.genres[0].sharePercent)
        assertEquals("Rock", breakdown.genres[1].name)
        assertEquals(25, breakdown.genres[1].sharePercent)
        assertEquals(400_000L, breakdown.coveredMs)
        assertEquals(50, breakdown.coveragePercent)
    }

    @Test
    fun genresRespectLimitAndFallbackWhenNoneValid() {
        val many = (1..12).map { index ->
            ListeningGenreSample("Genre $index", listenedMs = index * 10_000L, plays = index)
        }
        val limited = ListeningGenreStats.build(many, totalListenedMs = 1_000_000L, totalPlays = 100, limit = 5)
        assertEquals(5, limited.genres.size)
        assertEquals("Genre 12", limited.genres.first().name)

        val none = ListeningGenreStats.build(
            listOf(ListeningGenreSample("unknown", 10_000L, 1)),
            totalListenedMs = 100_000L,
            totalPlays = 3
        )
        assertFalse(none.hasSignal)
        assertEquals(0, none.coveragePercent)
    }

    @Test
    fun normalizeListeningGenreCollapsesWhitespaceAndFiltersPlaceholders() {
        assertEquals("Alternative Rock", normalizeListeningGenre("  Alternative   Rock  "))
        assertEquals("", normalizeListeningGenre("Unknown"))
        assertEquals("", normalizeListeningGenre("other"))
        assertEquals("", normalizeListeningGenre("  "))
    }
}
