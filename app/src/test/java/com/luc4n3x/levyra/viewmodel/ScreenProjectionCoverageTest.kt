package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.BatchDownload
import com.luc4n3x.levyra.domain.BatchDownloadKind
import com.luc4n3x.levyra.domain.BatchDownloadState
import com.luc4n3x.levyra.domain.PlaylistHit
import com.luc4n3x.levyra.domain.SearchFilter
import com.luc4n3x.levyra.domain.SearchResults
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.recognition.RecognitionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ScreenProjectionCoverageTest {
    private val base = LevyraUiState()

    @Test
    fun spotifySearchRefreshesWhenDiscoveryOrProfileArrives() {
        assertNotEquals(searchProjection(base), searchProjection(base.copy(exploreSamples = listOf(similarTrack()))))
        assertNotEquals(searchProjection(base), searchProjection(base.copy(userName = "Luca")))
        assertNotEquals(searchProjection(base), searchProjection(base.copy(exploreCategoryArtwork = mapOf("gospel" to "artwork"))))
        assertNotEquals(
            searchProjection(base),
            searchProjection(base.copy(exploreCategories = listOf(com.luc4n3x.levyra.domain.ExploreCategory("Workout", "workout"))))
        )
    }

    @Test
    fun `search projection reacts to section loading state`() {
        assertNotEquals(
            searchProjection(base),
            searchProjection(base.copy(searchSectionLoading = setOf(SearchFilter.Albums)))
        )
    }

    @Test
    fun `search projection reacts to section continuations`() {
        assertNotEquals(
            searchProjection(base),
            searchProjection(base.copy(searchSectionContinuations = mapOf(SearchFilter.Albums to "TOKEN")))
        )
    }

    @Test
    fun `search projection reacts to the new result categories`() {
        val withPlaylists = base.copy(
            searchData = SearchResults(
                playlists = listOf(PlaylistHit(title = "Chill", author = "YT", thumbnailUrl = "", playlistId = "PL1"))
            )
        )

        assertNotEquals(searchProjection(base), searchProjection(withPlaylists))
    }

    @Test
    fun `search projection reacts to failed sections`() {
        assertNotEquals(
            searchProjection(base),
            searchProjection(base.copy(searchData = SearchResults(failedSections = setOf(SearchFilter.Artists))))
        )
    }

    @Test
    fun `search projection reacts to recognition availability`() {
        assertNotEquals(
            searchProjection(base),
            searchProjection(base.copy(recognitionAvailable = false))
        )
    }

    @Test
    fun `search projection reacts to recognition state`() {
        assertNotEquals(
            searchProjection(base),
            searchProjection(base.copy(recognitionState = RecognitionState.Listening))
        )
    }

    @Test
    fun `library projection reacts to batch downloads`() {
        val withBatch = base.copy(downloadBatches = listOf(batch(completed = 1, progress = 25)))

        assertNotEquals(libraryProjection(base), libraryProjection(withBatch))
    }

    @Test
    fun `library projection reacts to batch progress advancing`() {
        val early = base.copy(downloadBatches = listOf(batch(completed = 1, progress = 25)))
        val later = base.copy(downloadBatches = listOf(batch(completed = 2, progress = 50)))

        assertNotEquals(libraryProjection(early), libraryProjection(later))
    }

    @Test
    fun `player projection reacts to similar songs`() {
        val withSimilar = base.copy(similarSongs = listOf(similarTrack()))

        assertNotEquals(playerProjection(base), playerProjection(withSimilar))
    }

    @Test
    fun `player projection reacts to similar songs loading`() {
        assertNotEquals(
            playerProjection(base),
            playerProjection(base.copy(similarSongsLoading = true))
        )
    }

    @Test
    fun `player projection reacts to continuous radio state`() {
        assertNotEquals(
            playerProjection(base),
            playerProjection(base.copy(radioEnabled = !base.radioEnabled))
        )
    }

    @Test
    fun `player projection ignores playback position ticks`() {
        assertEquals(
            playerProjection(base),
            playerProjection(base.copy(positionMs = 12_345L, bufferedPositionMs = 20_000L))
        )
    }

    @Test
    fun `player projection reacts to every new playlist while paused`() {
        val playlists = (1..40).map { index ->
            com.luc4n3x.levyra.domain.Playlist("p$index", "Mix $index", "", emptyList(), index.toLong(), index.toLong())
        }
        val paused = base.copy(isPlaying = false, playlists = playlists.take(3))

        assertNotEquals(playerProjection(paused), playerProjection(paused.copy(playlists = playlists)))
        assertEquals(40, playerProjection(paused.copy(playlists = playlists)).playlists.size)
    }

    @Test
    fun `library projection reacts to most played and favorite timestamps`() {
        assertNotEquals(libraryProjection(base), libraryProjection(base.copy(mostPlayedTracks = listOf(similarTrack()))))
        assertNotEquals(libraryProjection(base), libraryProjection(base.copy(favoriteTimestamps = mapOf("a" to 1L))))
    }

    private fun similarTrack() = Track(
        id = "abcdefghijk",
        title = "Similar",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = "https://www.youtube.com/watch?v=abcdefghijk",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "YouTube Music Radio",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 70,
        cacheScore = 70,
        accentStart = 0,
        accentEnd = 0
    )

    private fun batch(completed: Int, progress: Int) = BatchDownload(
        key = "album:test",
        kind = BatchDownloadKind.Album,
        title = "Test",
        artworkUrl = "",
        total = 4,
        completed = completed,
        failed = 0,
        active = 4 - completed,
        progress = progress,
        state = BatchDownloadState.Downloading
    )
}
