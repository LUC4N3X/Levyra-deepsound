package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistResumedImportTest {

    @Test
    fun `a repeated song missing from the stored playlist is added once`() {
        assertEquals(listOf("a"), missing(stored = listOf("a", "b"), imported = listOf("a", "b", "a")))
    }

    @Test
    fun `importing the same songs again adds nothing`() {
        assertEquals(emptyList<String>(), missing(stored = listOf("a", "a", "b"), imported = listOf("a", "b", "a")))
    }

    @Test
    fun `songs added by the user do not hide missing imports`() {
        assertEquals(listOf("b", "c"), missing(stored = listOf("mine", "a"), imported = listOf("a", "b", "c")))
    }

    private fun missing(stored: List<String>, imported: List<String>) =
        tracksMissingFrom(stored, imported.map(::track)).map { it.id }

    private fun track(id: String) = Track(
        id = id,
        title = "Song $id",
        artist = "Artist",
        album = "",
        durationMs = 200_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "test",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 50,
        cacheScore = 50,
        accentStart = 0,
        accentEnd = 0
    )
}
