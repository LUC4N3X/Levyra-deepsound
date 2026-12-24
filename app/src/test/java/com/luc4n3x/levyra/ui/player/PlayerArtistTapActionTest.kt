package com.luc4n3x.levyra.ui.player

import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerArtistTapActionTest {

    @Test
    fun `tapping artist opens picker when multiple artist hits are resolved`() {
        val track = track(artist = "Luis Fonsi, Daddy Yankee", browseIds = listOf("UCfonsi", "UCyankee"))
        val hits = listOf(artistHit("Luis Fonsi", "UCfonsi"), artistHit("Daddy Yankee", "UCyankee"))

        assertEquals(
            PlayerArtistTapAction.OpenPicker,
            resolvePlayerArtistTapAction(track = track, resolvedHits = hits, hitsResolved = true, localModeEnabled = false)
        )
    }

    @Test
    fun `artist text stays tappable when only the first credit is too short to open`() {
        val track = track(artist = "V, Jimin, RM", browseIds = listOf("UCv", "UCjimin", "UCrm"))

        assertTrue(isPlayerArtistNavigable(track))
    }

    @Test
    fun `tapping multi artist track before resolution completes opens picker`() {
        val track = track(artist = "Anirudh Ravichander, Dhanush, Jonita Gandhi")

        assertEquals(
            PlayerArtistTapAction.OpenPicker,
            resolvePlayerArtistTapAction(track = track, resolvedHits = emptyList(), hitsResolved = false, localModeEnabled = false)
        )
    }

    @Test
    fun `tapping single artist opens artist page directly`() {
        val track = track(artist = "Queen", browseIds = listOf("UCqueen"))

        assertEquals(
            PlayerArtistTapAction.OpenSingle,
            resolvePlayerArtistTapAction(track = track, resolvedHits = emptyList(), hitsResolved = false, localModeEnabled = false)
        )
    }

    @Test
    fun `tapping combined single artist after resolution opens artist page directly`() {
        val track = track(artist = "Tyler, The Creator")
        val hits = listOf(artistHit("Tyler, The Creator", "UCtyler"))

        assertEquals(
            PlayerArtistTapAction.OpenSingle,
            resolvePlayerArtistTapAction(track = track, resolvedHits = hits, hitsResolved = true, localModeEnabled = false)
        )
    }

    @Test
    fun `local mode, live radio, and non-navigable names do nothing on tap`() {
        val multi = track(artist = "Luis Fonsi, Daddy Yankee", browseIds = listOf("UCfonsi", "UCyankee"))
        val hits = listOf(artistHit("Luis Fonsi", "UCfonsi"), artistHit("Daddy Yankee", "UCyankee"))
        assertEquals(
            PlayerArtistTapAction.None,
            resolvePlayerArtistTapAction(track = multi, resolvedHits = hits, hitsResolved = true, localModeEnabled = true)
        )

        val radio = track(id = "live-radio:7a1c", artist = "Germany", source = "Live Radio")
        assertEquals(
            PlayerArtistTapAction.None,
            resolvePlayerArtistTapAction(track = radio, resolvedHits = emptyList(), hitsResolved = true, localModeEnabled = false)
        )

        val platform = track(artist = "YouTube Music")
        assertEquals(
            PlayerArtistTapAction.None,
            resolvePlayerArtistTapAction(track = platform, resolvedHits = emptyList(), hitsResolved = true, localModeEnabled = false)
        )
    }

    private fun artistHit(name: String, browseId: String) = ArtistHit(
        name = name,
        subscribers = "",
        thumbnailUrl = "",
        accentStart = 0,
        accentEnd = 0,
        browseId = browseId
    )

    private fun track(
        id: String = "track-1",
        artist: String,
        browseIds: List<String> = emptyList(),
        source: String = "YouTube Music"
    ) = Track(
        id = id,
        title = "Title",
        artist = artist,
        album = "Album",
        durationMs = 1_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = source,
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0,
        artistBrowseIds = browseIds
    )
}
