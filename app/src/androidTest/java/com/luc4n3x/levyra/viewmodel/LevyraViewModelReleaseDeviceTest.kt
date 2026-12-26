package com.luc4n3x.levyra.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevyraViewModelReleaseDeviceTest {

    @Test
    fun clearedViewModelDropsTheLibraryItLoaded() {
        val store = ViewModelStore()
        lateinit var viewModel: LevyraViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            viewModel = LevyraViewModel(ApplicationProvider.getApplicationContext<Application>())
            store.put("root", viewModel)
        }
        assertTrue(viewModel.state.value.tracks.isNotEmpty())

        InstrumentationRegistry.getInstrumentation().runOnMainSync { store.clear() }
        Thread.sleep(3_000L)

        val released = viewModel.state.value
        assertEquals(0, with(released) { tracks.size + homeSections.size + favorites.size + playlists.size + queue.size })
    }
}
