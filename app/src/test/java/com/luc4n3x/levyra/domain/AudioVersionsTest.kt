package com.luc4n3x.levyra.domain

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioVersionsTest {
    private val now = Instant.parse("2027-01-01T00:00:00Z")

    @Test
    fun uncensoredUploadsComeFirstThenTheOldest() {
        val found = versions(
            upload("recent", "Северный Ветер - Дорога", age = "2 years ago"),
            upload("unknown", "Северный Ветер - Дорога", age = ""),
            upload("oldest", "Северный Ветер - Дорога", age = "9 years ago"),
            upload("marked", "Северный Ветер - Дорога (без цензуры)", age = "3 months ago")
        )

        assertEquals(listOf("marked", "oldest", "recent", "unknown"), found.map { it.videoId })
        assertEquals(listOf(true, false, false, false), found.map { it.uncensored })
        assertEquals(listOf(2026, 2017, 2024, null), found.map { it.year })
    }

    @Test
    fun alteredRecordingsAreLeftOut() {
        val altered = listOf(
            "Live", "Remix", "Cover", "Karaoke", "Sped Up", "Slowed + Reverb", "Clean", "Type Beat", "8D",
            "Bass Boosted", "ремикс", "кавер", "минус", "без мата", "пародия", "концерт"
        )
        val uploads = altered.mapIndexed { index, marker -> upload("altered$index", "Северный Ветер - Дорога ($marker)") }

        assertTrue(versions(*uploads.toTypedArray()).isEmpty())
    }

    @Test
    fun aMarkerTheSongAlreadyHasDoesNotExcludeUploads() {
        val found = audioVersionsOf(
            "Дорога (Remix)", "Северный Ветер", 200_000L,
            listOf(
                upload("same", "Северный Ветер - Дорога (Remix)"),
                upload("other", "Северный Ветер - Дорога (Remix) Live"),
                upload("studio", "Северный Ветер - Дорога")
            ),
            now
        )

        assertEquals(listOf("same"), found.map { it.videoId })
    }

    @Test
    fun aCensoredSongStillFindsItsFullUploads() {
        val found = audioVersionsOf(
            "Дорога (Clean)", "Северный Ветер", 200_000L,
            listOf(upload("full", "Северный Ветер - Дорога"), upload("clean", "Северный Ветер - Дорога (Clean)")), now
        )

        assertEquals(setOf("full", "clean"), found.map { it.videoId }.toSet())
    }

    @Test
    fun otherEditsAreLeftOutButTheArtistNameIsNoMarker() {
        val uploads = listOf("Radio Edit", "Unplugged", "Demo", "Extended").map { upload(it, "Северный Ветер - Дорога ($it)") }
        assertTrue(versions(*uploads.toTypedArray()).isEmpty())

        val found = audioVersionsOf(
            "Road", "Live", 200_000L,
            listOf(
                upload("studio", "Live - Road"),
                upload("topic", "Road", channel = "Live"),
                upload("concert", "Live - Road (Live)"),
                upload("label", "Road (Live)", channel = "Live"),
                upload("arena", "Live at Wembley - Road", channel = "Live")
            ), now
        )
        assertEquals(setOf("studio", "topic"), found.map { it.videoId }.toSet())
    }

    @Test
    fun otherSongsArtistsAndLengthsAreLeftOut() {
        val found = versions(
            upload("channel", "Дорога", channel = "Северный Ветер"),
            upload("song", "Северный Ветер - Берег"),
            upload("artist", "Южный Дом - Дорога"),
            upload("longer", "Северный Ветер - Дорога", durationMs = 206_000L),
            upload("close", "Северный Ветер - Дорога", durationMs = 204_000L)
        )

        assertEquals(setOf("channel", "close"), found.map { it.videoId }.toSet())
    }

    @Test
    fun anyCreditedArtistIsEnough() {
        val found = audioVersionsOf("Road", "First Name, Second Name", 200_000L, listOf(upload("guest", "Second Name - Road")), now)

        assertEquals(listOf("guest"), found.map { it.videoId })
        assertEquals("First Name Road", audioVersionQuery("Road", "First Name, Second Name"))
    }

    @Test
    fun songsWithoutWordsToCompareFindNothing() {
        assertTrue(audioVersionsOf("", "Artist", 200_000L, listOf(upload("any", "Artist")), now).isEmpty())
        assertTrue(audioVersionsOf("Road", "", 200_000L, listOf(upload("any", "Road")), now).isEmpty())
    }

    @Test
    fun englishAgesBecomeDays() {
        assertEquals(1L, publishedAgeDays("1 day ago"))
        assertEquals(21L, publishedAgeDays("3 weeks ago"))
        assertEquals(0L, publishedAgeDays("Streamed 5 hours ago"))
        assertEquals(8L * 365 + 182, publishedAgeDays("8 years ago"))
        assertNull(publishedAgeDays("8 лет назад"))
        assertNull(publishedAgeDays(""))
    }

    private fun versions(vararg uploads: AudioVersionUpload) =
        audioVersionsOf("Дорога", "Северный Ветер", 200_000L, uploads.toList(), now)

    private fun upload(
        videoId: String,
        title: String,
        channel: String = "Archive",
        durationMs: Long = 200_000L,
        age: String = "1 year ago"
    ) = AudioVersionUpload(videoId, title, channel, durationMs, age)
}
