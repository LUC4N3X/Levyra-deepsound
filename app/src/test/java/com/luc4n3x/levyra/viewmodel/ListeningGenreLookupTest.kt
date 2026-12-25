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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.joinAll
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
        val lookupStopped = CompletableDeferred<Unit>()
        val storeCalls = storeCallsAfterAListen(genreCheck = {}) {
            try {
                LocalModePolicy.resetForTest(true)
                awaitCancellation()
            } finally {
                lookupStopped.complete(Unit)
            }
        }

        assertTrue(lookupStopped.isCompleted)
        assertTrue(storeCalls.any { it.startsWith("record") })
        assertFalse(storeCalls.any { it.startsWith("fillMissingGenre") })
    }

    @Test
    fun aLookupNeverStartsWhenLocalModeTurnsOnDuringTheGenreCheck() = runBlocking {
        var lookedUp = false
        val storeCalls = storeCallsAfterAListen(genreCheck = { LocalModePolicy.resetForTest(true) }) {
            lookedUp = true
            "Jazz"
        }

        assertTrue(storeCalls.any { it.startsWith("hasGenre") })
        assertFalse(lookedUp)
    }

    @Test
    fun aGenreFoundOnlineIsSavedForTheSong() = runBlocking {
        val storeCalls = storeCallsAfterAListen(genreCheck = {}) { "Jazz" }

        assertTrue(storeCalls.any { it.startsWith("fillMissingGenre") })
    }

    private suspend fun storeCallsAfterAListen(genreCheck: () -> Unit, lookupGenre: suspend (Track) -> String): List<String> {
        LocalModePolicy.resetForTest()
        val storeCalls = CopyOnWriteArrayList<String>()
        val store = mock(ListeningPulseStore::class.java) { call ->
            storeCalls += call.method.name
            if (call.method.name.startsWith("hasGenre")) {
                genreCheck()
                false
            } else {
                Unit
            }
        }
        val job = SupervisorJob()
        val controller = ListeningSessionController(
            scope = CoroutineScope(job),
            uiState = MutableStateFlow(LevyraUiState()),
            scrobbling = mock(ScrobblingCoordinator::class.java) { },
            listeningPulseStore = store,
            listeningRecapRepository = mock(ListeningRecapRepository::class.java),
            artistRepository = mock(ArtistRepository::class.java),
            repository = mock(YoutubeMusicRepository::class.java),
            database = mock(LevyraDatabase::class.java),
            lookupGenre = lookupGenre,
            refreshListeningPulse = {},
            playFrom = { _, _ -> },
            playDownloaded = {}
        )
        try {
            controller.listenSessionTrack = song
            controller.listenSessionAccumulatedMs = 60_000L
            controller.flushListenSession()
            withTimeout(5_000L) { job.children.toList().joinAll() }
            return storeCalls
        } finally {
            job.cancel()
            LocalModePolicy.resetForTest()
        }
    }
}
