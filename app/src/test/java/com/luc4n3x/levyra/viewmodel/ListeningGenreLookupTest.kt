package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.YOUTUBE_PODCAST_SOURCE
import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningGenreLookupTest {
    private val song = Track(
        id = "abcdefghijk",
        title = "Title",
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

    @Test
    fun onlySongsWithoutGenreAreLookedUpAndNeverInLocalMode() {
        assertTrue(needsGenreLookup(song, localMode = false))
        assertFalse(needsGenreLookup(song, localMode = true))
        assertFalse(needsGenreLookup(song.copy(genre = "Jazz"), localMode = false))
        assertFalse(needsGenreLookup(song.copy(source = YOUTUBE_PODCAST_SOURCE), localMode = false))
    }
}
