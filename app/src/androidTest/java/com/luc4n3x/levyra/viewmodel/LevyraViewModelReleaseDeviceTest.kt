package com.luc4n3x.levyra.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.data.FavoritesStore
import com.luc4n3x.levyra.data.LevyraStartupCatalog
import com.luc4n3x.levyra.data.PlaylistStore
import com.luc4n3x.levyra.data.SpeedDialStore
import com.luc4n3x.levyra.domain.SpeedDial
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraViewModelReleaseDeviceTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val favoritesStore = FavoritesStore(application)
    private val playlistStore = PlaylistStore(application)
    private val speedDialStore = SpeedDialStore(application)
    private val track = LevyraStartupCatalog.chartTracks("en").first().copy(id = "release-test", title = "Release test")
    private val pin = requireNotNull(SpeedDial.song(track, now = 1L))
    private val previousPins = runBlocking { speedDialStore.load() }
    private val viewModels = ViewModelStore()
    private lateinit var playlistId: String

    @Before
    fun saveLibrary() = runBlocking {
        favoritesStore.setFavorite(track, favorite = true)
        playlistId = playlistStore.create("Release test", track).id
        speedDialStore.save { listOf(pin) }
    }

    @After
    fun restoreLibrary() = runBlocking {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { viewModels.clear() }
        favoritesStore.setFavorite(track, favorite = false)
        playlistStore.delete(playlistId)
        speedDialStore.save { previousPins }
    }

    @Test
    fun clearedViewModelDropsTheLibraryButKeepsLateSavesIntact() = runBlocking {
        lateinit var viewModel: LevyraViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            viewModel = LevyraViewModel(application)
            viewModels.put("root", viewModel)
        }
        withTimeout(30_000L) {
            viewModel.state.first { state ->
                state.favorites.any { it.id == track.id } &&
                    state.playlists.any { it.id == playlistId } &&
                    state.speedDialPins.any { it.key == pin.key }
            }
        }

        InstrumentationRegistry.getInstrumentation().runOnMainSync { viewModels.clear() }
        Thread.sleep(3_000L)

        val released = viewModel.state.value
        assertEquals(0, with(released) { tracks.size + homeSections.size + favorites.size + playlists.size + queue.size })
        speedDialStore.save { viewModel.state.value.speedDialPins }
        assertEquals(listOf(pin.key), speedDialStore.load().map { it.key })
    }
}
