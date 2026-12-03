package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialMetadataBatchPatchTest {
    @Test
    fun unchangedListKeepsItsIdentity() {
        val tracks = listOf(track("a"), track("b"))

        assertSame(tracks, tracks.mapPreservingIdentity { it })
    }

    @Test
    fun changedItemProducesNewListWithOthersUntouched() {
        val first = track("a")
        val second = track("b")
        val tracks = listOf(first, second)

        val patched = tracks.mapPreservingIdentity { if (it.id == "b") it.copy(album = "Official") else it }

        assertTrue(patched !== tracks)
        assertSame(first, patched[0])
        assertEquals("Official", patched[1].album)
        assertEquals("Album", tracks[1].album)
    }

    @Test
    fun onlyChangedPlaylistTracksAreReportedForPersistence() {
        val untouched = playlist("untouched", listOf(track("x")))
        val changedTrack = track("b").copy(album = "Official")
        val before = listOf(untouched, playlist("edited", listOf(track("a"), track("b"))))
        val after = listOf(untouched, before[1].copy(tracks = listOf(before[1].tracks[0], changedTrack)))

        val updates = changedPlaylistTracks(before, after)

        assertEquals(mapOf("edited" to listOf(changedTrack)), updates)
    }

    private fun playlist(id: String, tracks: List<Track>) = Playlist(
        id = id,
        name = id,
        coverUrl = "",
        tracks = tracks,
        createdAt = 0L,
        updatedAt = 0L
    )

    private fun track(id: String) = Track(
        id = id,
        title = "Title $id",
        artist = "Artist",
        album = "Album",
        durationMs = 200_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "YouTube Music",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 80,
        cacheScore = 80,
        accentStart = 0,
        accentEnd = 0
    )
}
