package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.domain.MAX_PLAYLIST_TRACK_SORTS
import com.luc4n3x.levyra.domain.withPlaylistTrackSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTrackSortsTest {

    @Test
    fun sortsRoundTripInOrder() {
        val sorts = emptyMap<String, String>()
            .withPlaylistTrackSort("a", "TitleAscending")
            .withPlaylistTrackSort("b", "NewestFirst")

        val decoded = decodePlaylistTrackSorts(encodePlaylistTrackSorts(sorts))

        assertEquals(listOf("a" to "TitleAscending", "b" to "NewestFirst"), decoded.toList())
    }

    @Test
    fun decodeKeepsOnlyNewestEntriesWithinCap() {
        var sorts = emptyMap<String, String>()
        repeat(MAX_PLAYLIST_TRACK_SORTS) { sorts = sorts.withPlaylistTrackSort("p$it", "TitleAscending") }
        val oversized = encodePlaylistTrackSorts(sorts).dropLast(1) + """,{"id":"extra","sort":"LongestFirst"}]"""

        val decoded = decodePlaylistTrackSorts(oversized)

        assertEquals(MAX_PLAYLIST_TRACK_SORTS, decoded.size)
        assertTrue("p0" !in decoded)
        assertEquals("LongestFirst", decoded["extra"])
    }

    @Test
    fun malformedStorageDecodesEmpty() {
        assertTrue(decodePlaylistTrackSorts("").isEmpty())
        assertTrue(decodePlaylistTrackSorts("{not json").isEmpty())
        assertEquals(mapOf("a" to "TitleAscending"), decodePlaylistTrackSorts("""[{"id":"a","sort":"TitleAscending"},{"id":"","sort":"x"},5]"""))
    }
}
