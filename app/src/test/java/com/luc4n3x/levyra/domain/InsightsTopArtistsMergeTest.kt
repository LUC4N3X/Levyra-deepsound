package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InsightsTopArtistsMergeTest {

    @Test
    fun lifetimeRowsForTheSameArtistNameBecomeOneUniqueEntry() {
        val rows = listOf(
            ListeningInsightsArtist(name = "Werenoi", listenedMs = 600_000L, plays = 4),
            ListeningInsightsArtist(name = "Other", listenedMs = 500_000L, plays = 3),
            ListeningInsightsArtist(name = "werenoi ", listenedMs = 300_000L, plays = 2, trackCount = 1)
        )
        val duplicateKeys = rows.groupingBy { "artist-${it.identityKey}" }.eachCount().filterValues { it > 1 }
        assertEquals(setOf("artist-werenoi"), duplicateKeys.keys)

        val merged = mergeInsightsTopArtists(rows)

        assertEquals(merged.size, merged.map { "artist-${it.identityKey}" }.toSet().size)
        assertEquals(listOf("Werenoi", "Other"), merged.map { it.name })
        assertEquals(900_000L, merged.first().listenedMs)
        assertEquals(6, merged.first().plays)
        assertEquals(1, merged.first().trackCount)
    }

    @Test
    fun mergedTotalsReorderTheRanking() {
        val merged = mergeInsightsTopArtists(
            listOf(
                ListeningInsightsArtist(name = "Lead", listenedMs = 500_000L, plays = 5),
                ListeningInsightsArtist(name = "Ébène", listenedMs = 400_000L, plays = 2),
                ListeningInsightsArtist(name = "ébène", listenedMs = 300_000L, plays = 2),
                ListeningInsightsArtist(name = "  ", listenedMs = 900_000L, plays = 9)
            )
        )

        assertEquals(listOf("Ébène", "Lead"), merged.map { it.name })
        assertEquals(700_000L, merged.first().listenedMs)
    }

    @Test
    fun mergingBeforeTheLimitFillsEveryPlaceAndKeepsRowsBelowTheCutoff() {
        val rows = (1..11).map { rank -> ListeningInsightsArtist(name = "Artist $rank", listenedMs = 1_000_000L - rank * 10_000L, plays = 1) } +
            ListeningInsightsArtist(name = "artist 1", listenedMs = 5_000L, plays = 1)

        val top = mergeInsightsTopArtists(rows).take(10)

        assertEquals(10, top.map { it.identityKey }.toSet().size)
        assertEquals(995_000L, top.first().listenedMs)
        assertEquals("Artist 10", top.last().name)
    }
}
