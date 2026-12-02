package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSoundtrackHeroTest {
    @Test
    fun `portrait lead track starts the soundtrack queue`() {
        val mix = listOf(track("a", "883"), track("b", "Lazza"))
        val lead = track("lead", "Tananai")
        assertEquals(listOf("lead", "a", "b"), homeSoundtrackQueue(mix, lead).map(Track::id))
    }

    @Test
    fun `lead already in the mix keeps the mix order`() {
        val mix = listOf(track("a", "883"), track("b", "Tananai"))
        assertEquals(mix, homeSoundtrackQueue(mix, mix[1]))
    }

    @Test
    fun `lead search matches the primary artist of a duo portrait`() {
        val primary = homeSoundtrackPrimaryArtist("Miyagi & Andy Panda")
        assertTrue(homeSoundtrackMatchesArtist(track("m", "Miyagi & Andy Panda"), primary, ""))
        assertFalse(homeSoundtrackMatchesArtist(track("x", "Macan"), primary, ""))
    }

    @Test
    fun `artist keys agree with the pairwise matcher`() {
        val tracks = listOf(
            track("a", "Miyagi & Andy Panda"),
            track("b", "Lazza feat. Sfera"),
            track("c", "Unknown", browseIds = listOf("UCbrowse")),
            track("d", "")
        )
        val pool = listOf(
            Triple("Miyagi", "", "https://example.com/m.jpg"),
            Triple("lazza", "", "https://example.com/l.jpg"),
            Triple("Someone", "ucBROWSE", "https://example.com/s.jpg"),
            Triple("Macan", "", "https://example.com/x.jpg"),
            Triple("", "", "https://example.com/blank.jpg"),
            Triple("Andy Panda", "", "http://example.com/insecure.jpg")
        )
        val trackKeys = HomeSoundtrackArtistKeys.fromTracks(tracks)
        pool.forEach { (name, browseId, _) ->
            assertEquals(
                tracks.any { homeSoundtrackMatchesArtist(it, name, browseId) },
                trackKeys.containsArtist(name, browseId)
            )
        }
        val portraitKeys = HomeSoundtrackArtistKeys.fromPortraitPool(pool)
        tracks.forEach { track ->
            assertEquals(
                pool.any { (name, browseId, url) ->
                    homeSoundtrackMatchesArtist(track, name, browseId) && homeArtistPortraitUrlEligible(url)
                },
                portraitKeys.containsTrackArtist(track)
            )
        }
    }

    @Test
    fun `companions skip the hero and keep the portrait order`() {
        val tracks = listOf(track("a", "Tananai"), track("b", "Lazza"), track("c", "883"))
        val pool = listOf(
            Triple("Tananai", "", "https://example.com/t.jpg"),
            Triple("Lazza", "", "https://example.com/l.jpg"),
            Triple("883", "", "https://example.com/8.jpg"),
            Triple("Macan", "", "https://example.com/m.jpg")
        )
        assertEquals(
            listOf("https://example.com/l.jpg", "https://example.com/8.jpg"),
            homeSoundtrackCompanions(tracks, pool, "Tananai")
        )
    }

    private fun track(id: String, artist: String, browseIds: List<String> = emptyList()): Track = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        album = "",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "test",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 50,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0,
        artistBrowseIds = browseIds
    )
}
