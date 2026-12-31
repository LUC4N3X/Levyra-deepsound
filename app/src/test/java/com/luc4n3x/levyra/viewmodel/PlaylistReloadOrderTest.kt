package com.luc4n3x.levyra.viewmodel

import android.content.Context
import com.luc4n3x.levyra.data.PlaylistStore
import com.luc4n3x.levyra.data.SavedPlaylistsStore
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.PlaylistTag
import com.luc4n3x.levyra.feature.providers.LevyraProviderRouter
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.invocation.Invocation

class PlaylistReloadOrderTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `a slow reload started before an add does not replace the newer list`() {
        val beforeAdd = CompletableDeferred<List<Playlist>>()
        val afterAdd = CompletableDeferred<List<Playlist>>()
        val uiState = MutableStateFlow(LevyraUiState())
        val library = controller(uiState, storeReturning(beforeAdd, afterAdd))

        library.loadPlaylists()
        library.loadPlaylists()
        afterAdd.complete(listOf(playlist("With the song")))
        beforeAdd.complete(listOf(playlist("Without the song")))

        assertEquals(listOf("With the song"), uiState.value.playlists.map { it.name })
    }

    @Suppress("UNCHECKED_CAST")
    private fun storeReturning(vararg reloads: CompletableDeferred<List<Playlist>>): PlaylistStore {
        val pending = ArrayDeque(reloads.toList())
        return mock(PlaylistStore::class.java) { call ->
            when (call.method.name) {
                "loadAll" -> {
                    val reload = pending.removeFirst()
                    val caller = (call as Invocation).rawArguments.last() as Continuation<List<Playlist>>
                    suspend { reload.await() }.startCoroutineUninterceptedOrReturn(caller)
                }
                "allTags" -> emptyList<PlaylistTag>()
                else -> null
            }
        }
    }

    private fun controller(uiState: MutableStateFlow<LevyraUiState>, store: PlaylistStore) = PlaylistLibraryController(
        scope = scope,
        context = mock(Context::class.java),
        uiState = uiState,
        playlistStore = store,
        savedPlaylistsStore = mock(SavedPlaylistsStore::class.java),
        savedPlaylists = MutableStateFlow(emptyList()),
        providerRouter = mock(LevyraProviderRouter::class.java),
        importEngine = lazyOf(mock(PlaylistImportEngine::class.java)),
        playlistSyncProvider = { mock(PlaylistSyncController::class.java) },
        carryFavorite = { _, _ -> },
        removeSpeedDialPin = {},
        mutateSpeedDial = {},
        clearPlayerReturnDetail = {}
    )

    private fun playlist(name: String) = Playlist(id = "p", name = name, coverUrl = "", tracks = emptyList(), createdAt = 1L, updatedAt = 1L)
}
