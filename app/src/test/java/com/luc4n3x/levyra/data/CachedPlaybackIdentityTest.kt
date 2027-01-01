package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CachedPlaybackIdentityTest {
    @Test
    fun cachedStreamFromAnotherEntryKeepsTheRequestedTrackIdentity() {
        val requested = track(id = "editorial-0123456789abcdef", source = "Editorial Picks", streamUrl = "")
        val stored = track(
            id = "7MAs5b7EJyc",
            source = "JioSaavn",
            streamUrl = "https://rr1---sn-test.googlevideo.com/videoplayback?id=stored",
            durationMs = 241_000L
        )

        val playable = checkNotNull(cachedPlaybackFor(requested, stored))

        assertEquals(requested.id, playable.id)
        assertEquals(requested.title, playable.title)
        assertEquals(requested.artist, playable.artist)
        assertEquals(stored.streamUrl, playable.streamUrl)
        assertEquals(stored.source, playable.source)
        assertEquals(stored.durationMs, playable.durationMs)
    }

    @Test
    fun cachedStreamForTheSameTrackIsReturnedUntouched() {
        val stored = track(id = "7MAs5b7EJyc", source = "YouTube", streamUrl = "https://rr1---sn-test.googlevideo.com/videoplayback")

        assertSame(stored, cachedPlaybackFor(stored.copy(streamUrl = ""), stored))
    }

    private fun track(id: String, source: String, streamUrl: String, durationMs: Long = 240_000L) = Track(
        id = id,
        title = "Go Easy",
        artist = "Artist",
        album = "Album",
        durationMs = durationMs,
        streamUrl = streamUrl,
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = source,
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 50,
        cacheScore = 50,
        accentStart = 0,
        accentEnd = 0
    )
}
