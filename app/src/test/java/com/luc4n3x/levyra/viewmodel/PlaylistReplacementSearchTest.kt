package com.luc4n3x.levyra.viewmodel

import android.content.Context
import com.luc4n3x.levyra.data.PlaylistStore
import com.luc4n3x.levyra.data.SavedPlaylistsStore
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportCatalog
import com.luc4n3x.levyra.domain.SearchPage
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.providers.LevyraProviderRouter
import com.luc4n3x.levyra.nexus.playlistimport.CandidateOrigin
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class PlaylistReplacementSearchTest {
    private val outcome = CompletableDeferred<Any?>()
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Unconfined +
            CoroutineExceptionHandler { _, error -> outcome.completeExceptionally(error) }
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `an unavailable search reaches the sheet as a failure`() = runBlocking {
        val offline = object : YoutubeMusicRepository(null) {
            override suspend fun searchSongsPage(query: String, languageCode: String, continuation: String): SearchPage<Track> =
                SearchPage(failed = true)

            override suspend fun searchForImport(query: String, limit: Int, languageCode: String): List<Track> =
                throw IOException("Network down")
        }

        controller(offline).searchPlaylistReplacements(track("original"), "Song Artist", CandidateOrigin.ONLINE) { outcome.complete(it) }

        val searchOutcome = withTimeout(10_000) { outcome.await() } as Result<*>
        assertTrue(searchOutcome.exceptionOrNull() is IOException)
    }

    @Test
    fun `a working search leaves out the track being replaced`() = runBlocking {
        val online = object : YoutubeMusicRepository(null) {
            override suspend fun searchSongsPage(query: String, languageCode: String, continuation: String): SearchPage<Track> =
                SearchPage(items = listOf(track("original"), track("other")))

            override suspend fun searchForImport(query: String, limit: Int, languageCode: String): List<Track> = emptyList()
        }

        controller(online).searchPlaylistReplacements(track("original"), "Song Artist", CandidateOrigin.ONLINE) { found ->
            outcome.complete(found.getOrThrow().map { it.second.id })
        }

        assertEquals(listOf("other"), withTimeout(10_000) { outcome.await() })
    }

    @Test
    fun `a cancelled search stops without reaching the sheet`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val slow = object : YoutubeMusicRepository(null) {
            override suspend fun searchSongsPage(query: String, languageCode: String, continuation: String): SearchPage<Track> {
                started.complete(Unit)
                awaitCancellation()
            }

            override suspend fun searchForImport(query: String, limit: Int, languageCode: String): List<Track> = emptyList()
        }
        val library = controller(slow)

        library.searchPlaylistReplacements(track("original"), "Song Artist", CandidateOrigin.ONLINE) { outcome.complete(it) }
        withTimeout(10_000) { started.await() }
        library.cancelReplacementSearch()

        withTimeout(10_000) { scope.coroutineContext.job.children.toList().joinAll() }
        assertFalse(outcome.isCompleted)
    }

    private fun controller(repository: YoutubeMusicRepository): PlaylistLibraryController {
        val engine = mock(PlaylistImportEngine::class.java)
        `when`(engine.catalog).thenReturn(PlaylistImportCatalog(repository, { emptyList() }, { "en" }))
        return PlaylistLibraryController(
            scope = scope,
            context = mock(Context::class.java),
            uiState = MutableStateFlow(LevyraUiState()),
            playlistStore = mock(PlaylistStore::class.java),
            savedPlaylistsStore = mock(SavedPlaylistsStore::class.java),
            savedPlaylists = MutableStateFlow(emptyList()),
            providerRouter = mock(LevyraProviderRouter::class.java),
            importEngine = lazyOf(engine),
            playlistSyncProvider = { error("Playlist sync is not used by the replacement search") },
            carryFavorite = { _, _ -> },
            removeSpeedDialPin = {},
            mutateSpeedDial = {},
            clearPlayerReturnDetail = {}
        )
    }

    private fun track(id: String) = Track(
        id = id,
        title = "Song",
        artist = "Artist",
        album = "",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "test",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )
}
