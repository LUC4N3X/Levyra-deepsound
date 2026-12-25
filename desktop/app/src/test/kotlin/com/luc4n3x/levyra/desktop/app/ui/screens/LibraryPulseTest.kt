package com.luc4n3x.levyra.desktop.app.ui.screens

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.HistoryEntry
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.desktop.core.storage.ListeningEventRecord
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryPulseTest {
    private val zone = ZoneId.of("Europe/Rome")

    private fun epoch(day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, 10, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun pulseComputesSessionsAndGenresFromListeningEvents() {
        val now = epoch(10, 20, 0)
        val minute = 60_000L
        val trackA = Track("a", "Song A", "Artist A", videoUrl = "https://youtube.com/watch?v=a", durationMs = 4 * minute, genre = "Rock")
        val trackB = Track("b", "Song B", "Artist B", videoUrl = "https://youtube.com/watch?v=b", durationMs = 3 * minute, genre = "Jazz")
        val history = listOf(
            HistoryEntry(trackA, playedAt = epoch(10, 18, 0), playCount = 2),
            HistoryEntry(trackB, playedAt = epoch(10, 12, 0), playCount = 1)
        )
        val events = listOf(
            ListeningEventRecord("a", epoch(10, 12, 0), 4 * minute, "Rock"),
            ListeningEventRecord("b", epoch(10, 12, 5), 3 * minute, "Jazz"),
            ListeningEventRecord("a", epoch(10, 18, 0), 4 * minute, "Rock")
        )

        val pulse = libraryPulse(history, events, now = now, zone = zone)

        assertEquals(2, pulse.sessions.sessionCount)
        assertEquals(7 * minute, pulse.sessions.longestSessionMs)
        assertTrue(pulse.genres.hasSignal)
        assertEquals("Rock", pulse.genres.genres.first().name)
        assertEquals(100, pulse.genres.coveragePercent)
    }

    @Test
    fun firstPlayAfterTheUpdateKeepsTheOlderHistoryOfTheWeek() {
        val minute = 60_000L
        fun track(id: String) = Track(id, "Song $id", "Artist $id", videoUrl = "https://youtube.com/watch?v=$id", durationMs = 4 * minute)
        val legacy = (1..5).map { HistoryEntry(track("old$it"), playedAt = epoch(9, 10 + it, 0)) }
        val playedNow = HistoryEntry(track("new"), playedAt = epoch(10, 19, 0))
        val event = ListeningEventRecord("new", epoch(10, 19, 0), 3 * minute)

        val pulse = libraryPulse(legacy + playedNow, listOf(event), now = epoch(10, 20, 0), zone = zone)

        assertEquals(6, pulse.plays)
        assertEquals(23 * minute, pulse.listenedMs)
    }

    @Test
    fun skippedTracksAreNotCountedAsListening() {
        val minute = 60_000L
        val skipped = Track("s", "Skipped", "Artist S", videoUrl = "https://youtube.com/watch?v=s", durationMs = 4 * minute)
        val history = listOf(HistoryEntry(skipped, playedAt = epoch(10, 19, 0)))
        val events = listOf(ListeningEventRecord("s", epoch(10, 19, 0), 3_000L))

        val pulse = libraryPulse(history, events, now = epoch(10, 20, 0), zone = zone)

        assertEquals(0, pulse.plays)
        assertEquals(0L, pulse.listenedMs)
        assertTrue(pulse.topArtists.isEmpty())
    }

    @Test
    fun aSkippedTrackStaysUncountedAfterItsEventLeavesTheFullList() {
        val minute = 60_000L
        fun track(id: String) = Track(id, "Song $id", "Artist $id", videoUrl = "https://youtube.com/watch?v=$id", durationMs = 4 * minute)
        val history = listOf(
            HistoryEntry(track("b"), playedAt = epoch(10, 19, 0)),
            HistoryEntry(track("skipped"), playedAt = epoch(9, 10, 0))
        )
        val events = List(LibraryStore.MAX_LISTENING_EVENTS) { ListeningEventRecord("b", epoch(10, 19, 0) - it * 10_000L, 6_000L) }

        val pulse = libraryPulse(history, events, now = epoch(10, 20, 0), zone = zone)

        assertEquals(LibraryStore.MAX_LISTENING_EVENTS, pulse.plays)
        assertEquals(listOf("Artist b"), pulse.topArtists)
    }

    @Test
    fun pulseFallsBackToLegacyHistoryWhenListeningEventsAreEmpty() {
        val now = epoch(10, 20, 0)
        val minute = 60_000L
        val track = Track("a", "Song A", "Artist A", videoUrl = "https://youtube.com/watch?v=a", durationMs = 5 * minute, genre = "Electronic")
        val history = listOf(HistoryEntry(track, playedAt = epoch(10, 15, 0), playCount = 1))

        val pulse = libraryPulse(history, emptyList(), now = now, zone = zone)

        assertEquals(1, pulse.sessions.sessionCount)
        assertEquals(5 * minute, pulse.sessions.longestSessionMs)
        assertEquals("Electronic", pulse.genres.genres.single().name)
    }
}
