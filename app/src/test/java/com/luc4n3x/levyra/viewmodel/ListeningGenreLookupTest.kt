package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.ArtistRepository
import com.luc4n3x.levyra.data.ListeningPulseStore
import com.luc4n3x.levyra.data.YOUTUBE_PODCAST_SOURCE
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.recap.ListeningRecapRepository
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.scrobbling.ScrobblingCoordinator
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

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

    @Test
    fun enteringLocalModeStopsAPendingLookupAndKeepsTheListen() = runBlocking {
        LocalModePolicy.resetForTest()
        val storeCalls = CopyOnWriteArrayList<String>()
        val store = mock(ListeningPulseStore::class.java) { call ->
            storeCalls += call.method.name
            if (call.method.name.startsWith("hasGenre")) false else Unit
        }
        val lookupStarted = CompletableDeferred<Unit>()
        val lookupStopped = CompletableDeferred<Unit>()
        val scope = CoroutineScope(SupervisorJob())
        val controller = ListeningSessionController(
            scope = scope,
            uiState = MutableStateFlow(LevyraUiState()),
            scrobbling = mock(ScrobblingCoordinator::class.java) { },
            listeningPulseStore = store,
            listeningRecapRepository = mock(ListeningRecapRepository::class.java),
            artistRepository = mock(ArtistRepository::class.java),
            repository = mock(YoutubeMusicRepository::class.java),
            database = mock(LevyraDatabase::class.java),
            lookupGenre = {
                lookupStarted.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    lookupStopped.complete(Unit)
                }
            },
            refreshListeningPulse = {},
            playFrom = { _, _ -> },
            playDownloaded = {}
        )
        try {
            controller.listenSessionTrack = song
            controller.listenSessionAccumulatedMs = 60_000L
            controller.flushListenSession()
            withTimeout(5_000L) { lookupStarted.await() }

            controller.cancelGenreLookups()

            withTimeout(5_000L) { lookupStopped.await() }
            assertTrue(storeCalls.any { it.startsWith("record") })
            assertFalse(storeCalls.any { it.startsWith("fillMissingGenres") })
        } finally {
            scope.cancel()
        }
    }
}
