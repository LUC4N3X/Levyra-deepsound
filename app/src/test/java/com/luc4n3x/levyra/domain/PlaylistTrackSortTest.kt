package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTrackSortTest {

    private class Entry(val id: String, val title: String, val artist: String, val addedAt: Long, val durationMs: Long)

    private val entries = listOf(
        Entry("a", "Zeta", "One", 10L, 200L),
        Entry("b", "Àlpha", "Two", 40L, 0L),
        Entry("c", "beta", "Three", 20L, 100L),
        Entry("d", "", "Four", 30L, 300L)
    )

    private fun sorted(sort: PlaylistTrackSort): List<String> =
        sortPlaylistEntries(entries, sort) { PlaylistSortFields(it.title, it.artist, it.addedAt, it.durationMs) }.map { it.id }

    @Test
    fun sortsByTitleDateAndDurationWithStableFallbacks() {
        assertSame(entries, sortPlaylistEntries(entries, PlaylistTrackSort.Custom) { error("unused") })
        assertEquals(listOf("b", "c", "a", "d"), sorted(PlaylistTrackSort.TitleAscending))
        assertEquals(listOf("a", "c", "b", "d"), sorted(PlaylistTrackSort.TitleDescending))
        assertEquals(listOf("b", "d", "c", "a"), sorted(PlaylistTrackSort.NewestFirst))
        assertEquals(listOf("a", "c", "d", "b"), sorted(PlaylistTrackSort.OldestFirst))
        assertEquals(listOf("c", "a", "d", "b"), sorted(PlaylistTrackSort.ShortestFirst))
        assertEquals(listOf("d", "a", "c", "b"), sorted(PlaylistTrackSort.LongestFirst))
    }

    @Test
    fun dateSortsFallBackToListPositionWhenAddedAtIsUnknown() {
        val undated = listOf("first", "second", "third")
        val fields = { title: String -> PlaylistSortFields(title, "", 0L, 0L) }

        assertEquals(undated.reversed(), sortPlaylistEntries(undated, PlaylistTrackSort.NewestFirst, fields))
        assertEquals(undated, sortPlaylistEntries(undated, PlaylistTrackSort.OldestFirst, fields))
    }

    @Test
    fun storageValueRoundTripsAndUnknownFallsBackToCustom() {
        PlaylistTrackSort.entries.forEach { assertEquals(it, PlaylistTrackSort.fromStorage(it.storageValue)) }
        assertNull(PlaylistTrackSort.Custom.storageValue)
        assertEquals(PlaylistTrackSort.Custom, PlaylistTrackSort.fromStorage("Removed"))
    }

    @Test
    fun updatesMoveToNewestEvictOldestAndClearCustom() {
        var sorts = emptyMap<String, String>()
        repeat(MAX_PLAYLIST_TRACK_SORTS) { sorts = sorts.withPlaylistTrackSort("p$it", "TitleAscending") }

        sorts = sorts.withPlaylistTrackSort("p0", "LongestFirst").withPlaylistTrackSort("new", "OldestFirst")

        assertEquals(MAX_PLAYLIST_TRACK_SORTS, sorts.size)
        assertTrue("p1" !in sorts)
        assertEquals("LongestFirst", sorts["p0"])
        assertEquals("new", sorts.keys.last())
        assertTrue("new" !in sorts.withPlaylistTrackSort("new", null))
        assertSame(sorts, sorts.withPlaylistTrackSort(" ", "TitleDescending"))
    }

    @Test
    fun boundedSortsDropBlankEntriesAndKeepNewest() {
        val valid = mapOf("a" to "TitleAscending")
        assertSame(valid, valid.boundedPlaylistTrackSorts())
        assertEquals(valid, mapOf("" to "x", "a" to "TitleAscending", "b" to "").boundedPlaylistTrackSorts())

        val oversized = (0..MAX_PLAYLIST_TRACK_SORTS).associate { "p$it" to "TitleAscending" }
        val bounded = oversized.boundedPlaylistTrackSorts()
        assertEquals(MAX_PLAYLIST_TRACK_SORTS, bounded.size)
        assertTrue("p0" !in bounded)
        assertEquals("p$MAX_PLAYLIST_TRACK_SORTS", bounded.keys.last())
    }
}
