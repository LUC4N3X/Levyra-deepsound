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
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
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
        val savedGenres = genresSavedAfterAListen(genreCheck = {}) {
            try {
                LocalModePolicy.resetForTest(true)
                awaitCancellation()
            } finally {
                lookupStopped.complete(Unit)
            }
        }

        assertTrue(lookupStopped.isCompleted)
        assertEquals(mapOf(song.id to ""), savedGenres)
    }

    @Test
    fun aLookupNeverStartsWhenLocalModeTurnsOnDuringTheGenreCheck() = runBlocking {
        var lookedUp = false
        val savedGenres = genresSavedAfterAListen(genreCheck = { LocalModePolicy.resetForTest(true) }) {
            lookedUp = true
            "Jazz"
        }

        assertFalse(lookedUp)
        assertEquals(mapOf(song.id to ""), savedGenres)
    }

    @Test
    fun aGenreFoundOnlineIsSavedForTheSong() = runBlocking {
        val savedGenres = genresSavedAfterAListen(genreCheck = {}) { track -> "Jazz".takeIf { track.id == song.id }.orEmpty() }

        assertEquals(mapOf(song.id to "Jazz"), savedGenres)
    }

    private suspend fun genresSavedAfterAListen(genreCheck: () -> Unit, lookupGenre: suspend (Track) -> String): Map<String, String> {
        LocalModePolicy.resetForTest()
        val savedGenres = ConcurrentHashMap<String, String>()
        val store = mock(ListeningPulseStore::class.java) { call ->
            when (call.method.name) {
                "record" -> call.getArgument<Track>(0).let { savedGenres[it.id] = it.genre }
                "fillMissingGenre" -> savedGenres[call.getArgument(0)] = call.getArgument(1)
                "hasGenre" -> {
                    genreCheck()
                    return@mock savedGenres[call.getArgument<String>(0)].orEmpty().isNotBlank()
                }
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
            return savedGenres
        } finally {
            job.cancel()
            LocalModePolicy.resetForTest()
        }
    }
}
