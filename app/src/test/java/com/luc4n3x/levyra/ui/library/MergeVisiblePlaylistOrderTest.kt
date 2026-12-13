package com.luc4n3x.levyra.ui.library

import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.PlaylistAlbumEntry
import com.luc4n3x.levyra.domain.PlaylistItem
import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class MergeVisiblePlaylistOrderTest {

    @Test
    fun hiddenItemsKeepTheirSlotsWhileVisibleItemsTakeTheNewOrder() {
        val a = song("a")
        val b = song("b")
        val c = song("c")
        val album = album("x")
        val original = listOf(a, album, b, c)

        val merged = mergeVisiblePlaylistOrder(original, listOf(c, a, b))

        assertEquals(listOf(c, album, a, b), merged)
    }

    @Test
    fun noHiddenItemsReturnsTheReorderedList() {
        val a = song("a")
        val b = song("b")

        assertEquals(listOf(b, a), mergeVisiblePlaylistOrder(listOf(a, b), listOf(b, a)))
    }

    @Test
    fun emptyVisibleListLeavesThePlaylistUntouched() {
        val original = listOf(song("a"), album("x"))

        assertEquals(original, mergeVisiblePlaylistOrder(original, emptyList()))
    }

    @Test
    fun filteredAlbumEntriesAreSavedWithTheirOriginalTracks() {
        val a = song("a")
        val fullAlbum = PlaylistItem.Album(
            PlaylistAlbumEntry(
                entryId = "x",
                album = AlbumHit(title = "Album x", artist = "Artist", year = "", thumbnailUrl = "", query = "", browseId = "x"),
                tracks = listOf(track("x1"), track("x2")),
                trackOffset = 1,
                addedAt = 0L
            )
        )
        val visibleAlbum = PlaylistItem.Album(fullAlbum.entry.copy(tracks = listOf(track("x1"))))

        val merged = mergeVisiblePlaylistOrder(listOf(a, fullAlbum), listOf(visibleAlbum, a))

        assertEquals(listOf(fullAlbum, a), merged)
    }

    private fun song(id: String) = PlaylistItem.Song(track(id))

    private fun album(id: String) = PlaylistItem.Album(
        PlaylistAlbumEntry(
            entryId = id,
            album = AlbumHit(title = "Album $id", artist = "Artist", year = "", thumbnailUrl = "", query = "", browseId = id),
            tracks = emptyList(),
            trackOffset = 0,
            addedAt = 0L
        )
    )

    private fun track(id: String) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "test",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )
}
