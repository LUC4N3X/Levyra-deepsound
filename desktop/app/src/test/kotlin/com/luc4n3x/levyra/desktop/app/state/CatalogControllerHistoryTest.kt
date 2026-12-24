package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.catalog.unresolvedArtist
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogControllerHistoryTest {
    private class SuspendedLoads : CoroutineDispatcher() {
        var started = 0
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            started++
        }
    }

    @Test fun backRestartsALoadThatWasInterrupted() {
        val album = CollectionRef("album", "Album", url = "https://example.test/album", kind = CollectionKind.PLAYLIST)
        assertRestarted(album) { openCollection(album) }
        assertRestarted(unresolvedArtist("Artist")) { openArtist("Artist") }
    }

    @Test fun theCollectionBehindNowPlayingSurvivesAnArtistVisit() = withController { controller, _ ->
        val album = CollectionRef("album", "Album", url = "https://example.test/album", kind = CollectionKind.PLAYLIST)
        controller.openCollection(album)
        controller.parkCollection()
        controller.openArtist("Other")

        controller.unparkCollection()

        assertEquals(album, controller.collection.value.ref)
    }

    private fun assertRestarted(ref: CollectionRef, open: CatalogController.() -> Unit) = withController { controller, loads ->
        controller.open()
        controller.pushCollectionHistory()
        controller.openArtist("Other")
        val startedBeforeBack = loads.started

        assertTrue(controller.back())

        assertEquals(ref, controller.collection.value.ref)
        assertTrue(controller.collection.value.loading)
        assertEquals(startedBeforeBack + 1, loads.started)
    }

    private fun withController(block: (CatalogController, SuspendedLoads) -> Unit) {
        val directory = Files.createTempDirectory("levyra-history-test")
        try {
            val loads = SuspendedLoads()
            val controller = CatalogController(
                CoroutineScope(Job() + Dispatchers.Unconfined),
                CatalogRepository(dispatcher = loads),
                LibraryStore(JsonFileStore(directory.resolve("library.json"), LibraryData.serializer(), ::LibraryData))
            )
            block(controller, loads)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
