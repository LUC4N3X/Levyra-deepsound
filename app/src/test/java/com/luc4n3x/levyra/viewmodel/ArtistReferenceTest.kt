package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.isNavigableArtistName
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistReferenceTest {

    @Test
    fun `track with artist browse id resolves to that exact artist`() {
        val reference = artistReferenceOf(track(artist = "Queen", browseIds = listOf(" UCiMhD4jzUqG-IgPzUmmytRQ ")))

        assertEquals(ArtistReference(name = "Queen", browseId = "UCiMhD4jzUqG-IgPzUmmytRQ"), reference)
    }

    @Test
    fun `track without browse id falls back to the artist name lookup`() {
        val reference = artistReferenceOf(track(artist = "Queen"))

        assertEquals(ArtistReference(name = "Queen", browseId = ""), reference)
    }

    @Test
    fun `multiple artists resolve to the primary credited artist and its browse id`() {
        val reference = artistReferenceOf(
            track(artist = "Luis Fonsi, Daddy Yankee", browseIds = listOf("UCfonsi", "UCyankee"))
        )

        assertEquals(ArtistReference(name = "Luis Fonsi", browseId = "UCfonsi"), reference)
    }

    @Test
    fun `secondary credited artist resolves by index`() {
        val track = track(
            artist = "Luis Fonsi, Daddy Yankee",
            browseIds = listOf("UCfonsi", "UCyankee")
        )

        assertEquals(
            ArtistReference(name = "Daddy Yankee", browseId = "UCyankee"),
            artistReferenceOf(track, 1)
        )
        assertNull(artistReferenceOf(track, 2))
    }


    @Test
    fun `invalid earlier credit does not shift later artist index`() {
        val track = track(
            artist = "X, Queen",
            browseIds = listOf("UCinvalid", "UCqueen")
        )

        assertNull(artistReferenceOf(track, 0))
        assertEquals(
            ArtistReference(name = "Queen", browseId = "UCqueen"),
            artistReferenceOf(track, 1)
        )
    }

    @Test
    fun `featuring credit resolves to the main artist`() {
        assertEquals("Dua Lipa", artistReferenceOf(track(artist = "Dua Lipa feat. DaBaby"))?.name)
    }

    @Test
    fun `missing or placeholder artist metadata never produces a destination`() {
        assertNull(artistReferenceOf(track(artist = "")))
        assertNull(artistReferenceOf(track(artist = "   ")))
        assertNull(artistReferenceOf(track(artist = "X")))
        assertNull(artistReferenceOf(track(artist = "YouTube")))
        assertNull(artistReferenceOf(track(artist = "YouTube Music", browseIds = listOf("UCyoutube"))))
    }

    @Test
    fun `live radio station metadata is never treated as an artist`() {
        val station = track(id = "live-radio:7a1c", artist = "Germany", source = "Live Radio")

        assertNull(artistReferenceOf(station))
    }

    @Test
    fun `local track keeps its tagged artist for name lookup`() {
        val local = track(artist = "Local Band", source = "Offline", streamUrl = "content://media/external/audio/media/7")

        assertEquals(ArtistReference(name = "Local Band", browseId = ""), artistReferenceOf(local))
    }

    @Test
    fun `navigable artist name rejects blanks, single characters and platform names`() {
        assertEquals(false, isNavigableArtistName(" "))
        assertEquals(false, isNavigableArtistName("a"))
        assertEquals(false, isNavigableArtistName("youtube music"))
        assertEquals(true, isNavigableArtistName("U2"))
    }

    @Test
    fun `resolvePlayerArtistHits returns structured credits immediately before artwork resolves`() = runBlocking {
        val track = track(
            artist = "Luis Fonsi, Daddy Yankee",
            browseIds = listOf("UCfonsi", "UCyankee")
        )

        val immediate = resolvePlayerArtistHits(
            track = track,
            resolveArtwork = false,
            findByBrowseId = { _, _ -> error("must not fetch artwork") },
            findByName = { error("must not fetch by name") }
        )

        assertEquals(listOf("Luis Fonsi", "Daddy Yankee"), immediate.map(ArtistHit::name))
        assertEquals(listOf("UCfonsi", "UCyankee"), immediate.map(ArtistHit::browseId))
    }

    @Test
    fun `resolvePlayerArtistHits keeps all explicit artists when one lookup misses`() = runBlocking {
        val track = track(artist = "Anirudh Ravichander, Dhanush, Jonita Gandhi")

        val resolved = resolvePlayerArtistHits(
            track = track,
            resolveArtwork = true,
            findByBrowseId = { _, _ -> null },
            findByName = { name ->
                when (name) {
                    "Anirudh Ravichander" -> artistHit("Anirudh Ravichander", "UCanirudh")
                    "Dhanush" -> artistHit("Dhanush", "UCdhanush")
                    else -> null
                }
            }
        )

        assertEquals(
            listOf("Anirudh Ravichander", "Dhanush", "Jonita Gandhi"),
            resolved.map(ArtistHit::name)
        )
        assertEquals(listOf("UCanirudh", "UCdhanush", ""), resolved.map(ArtistHit::browseId))
    }

    @Test
    fun `resolvePlayerArtistHits returns the exact combined artist instead of splitting it`() = runBlocking {
        val track = track(artist = "Tyler, The Creator")

        val resolved = resolvePlayerArtistHits(
            track = track,
            resolveArtwork = true,
            findByBrowseId = { _, _ -> null },
            findByName = { name ->
                if (name == "Tyler, The Creator") artistHit("Tyler, The Creator", "UCtyler") else null
            }
        )

        assertEquals(listOf("UCtyler"), resolved.map(ArtistHit::browseId))
    }

    @Test
    fun `resolvePlayerArtistHits resolves verified ampersand collaboration and protects bands`() = runBlocking {
        val collab = resolvePlayerArtistHits(
            track = track(artist = "Lady Gaga & Bruno Mars"),
            resolveArtwork = true,
            findByBrowseId = { _, _ -> null },
            findByName = { name ->
                when (name) {
                    "Lady Gaga" -> artistHit("Lady Gaga", "UCgaga")
                    "Bruno Mars" -> artistHit("Bruno Mars", "UCbruno")
                    else -> null
                }
            }
        )
        assertEquals(listOf("Lady Gaga", "Bruno Mars"), collab.map(ArtistHit::name))

        val offlineBand = resolvePlayerArtistHits(
            track = track(artist = "Simon & Garfunkel"),
            resolveArtwork = true,
            findByBrowseId = { _, _ -> null },
            findByName = { null }
        )
        assertTrue(offlineBand.isEmpty())
    }

    @Test
    fun `resolvePlayerArtistHits splits a pair inside a list only when it is not a group`() = runBlocking {
        suspend fun names(credit: String, vararg known: String) = resolvePlayerArtistHits(
            track = track(artist = credit, browseIds = listOf("UCfirst", "UCsecond")),
            resolveArtwork = true,
            findByBrowseId = { _, _ -> null },
            findByName = { name -> artistHit(name, "UC$name").takeIf { name in known } }
        ).map(ArtistHit::name)

        assertEquals(
            listOf("Simon & Garfunkel", "Guest"),
            names("Simon & Garfunkel, Guest", "Simon & Garfunkel", "Simon", "Garfunkel", "Guest")
        )
        assertEquals(
            listOf("Anirudh Ravichander", "Dhanush", "Jonita Gandhi"),
            names("Anirudh Ravichander, Dhanush & Jonita Gandhi", "Anirudh Ravichander", "Dhanush", "Jonita Gandhi")
        )
        assertEquals(listOf("Dhanush", "Jonita Gandhi"), names("Dhanush, Jonita Gandhi & Dhanush", "Dhanush", "Jonita Gandhi"))
    }

    @Test
    fun `listed artists cover explicit credits and never split a pair`() {
        assertEquals(
            listOf("Lady Gaga", "Bruno Mars"),
            listedArtistHits(track(artist = "Lady Gaga, Bruno Mars")).map(ArtistHit::name)
        )
        assertTrue(listedArtistHits(track(artist = "Simon & Garfunkel")).isEmpty())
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
        source: String = "YouTube Music",
        streamUrl: String = ""
    ) = Track(
        id = id,
        title = "Title",
        artist = artist,
        album = "Album",
        durationMs = 1_000L,
        streamUrl = streamUrl,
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
