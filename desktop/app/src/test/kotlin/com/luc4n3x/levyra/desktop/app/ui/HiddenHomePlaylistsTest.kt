package com.luc4n3x.levyra.desktop.app.ui

import com.luc4n3x.levyra.desktop.app.state.DiscoverUiState
import com.luc4n3x.levyra.desktop.app.ui.screens.HomeExclusions
import com.luc4n3x.levyra.desktop.core.charts.EditorialShelf
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.moods.MoodPlaylist
import com.luc4n3x.levyra.desktop.core.moods.MoodShelf
import com.luc4n3x.levyra.desktop.core.storage.desktopContentTrackKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenHomePlaylistsTest {
    private fun shelf(title: String, vararg ids: String) = MoodShelf(title, ids.map { MoodPlaylist(it, it, "", "") })

    @Test
    fun hiddenPlaylistsLeaveTheirShelfAndEmptyShelvesDisappear() {
        val shelves = listOf(shelf("a", "one", "two"), shelf("b", "one"))

        assertEquals(listOf(shelf("a", "two")), shelves.withoutPlaylists(setOf("one")))
        assertSame(shelves, shelves.withoutPlaylists(emptySet()))
    }

    @Test
    fun homeDropsBlockedSongsAndExcludedArtists() {
        fun track(id: String, artist: String) = Track(id = id, title = id, artist = artist, videoUrl = "https://www.youtube.com/watch?v=$id")
        val blocked = track("dQw4w9WgXcQ", "First")
        val exclusions = HomeExclusions(artists = setOf("Second"), blockedTracks = desktopContentTrackKeys(blocked).toSet())

        assertTrue(exclusions.blocks(blocked))
        assertTrue(exclusions.excludes(track("bbbbbbbbbbb", "Second")))
        assertFalse(exclusions.blocks(track("bbbbbbbbbbb", "Second")))
        assertFalse(exclusions.excludes(track("ccccccccccc", "First")))

        val excluded = track("bbbbbbbbbbb", "Second")
        val shown = exclusions.visible(
            DiscoverUiState(
                tracks = listOf(blocked, excluded),
                freshCurrents = listOf(blocked, excluded),
                genres = listOf(EditorialShelf("pop", "Pop", listOf(blocked, excluded)), EditorialShelf("rock", "Rock", listOf(blocked)))
            )
        )
        assertEquals(listOf(excluded), shown.tracks)
        assertTrue(shown.freshCurrents.isEmpty())
        assertEquals(listOf(EditorialShelf("pop", "Pop", listOf(excluded))), shown.genres)
    }
}
