package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AudioVersionControllerTest {
    @get:Rule val temporary = TemporaryFolder()
    private val restarted = mutableListOf<Pair<Track, Boolean>>()
    private val song = Track("official001", "Road", "North Wind", videoUrl = Track.watchUrlOf("official001"))

    @Test
    fun theOfficialUploadCanBePickedWhileTheOtherOneIsMissing() = runTest {
        val store = store()
        store.choose(song, "olderCopy01")
        store.markUnavailable("olderCopy01")
        pick(store, "official001")

        assertEquals("official001", store().savedVideoId(song))
        assertEquals(listOf(song to false), restarted)
    }

    @Test
    fun aNewVersionIsSavedBeforeTheSongRestarts() = runTest {
        pick(store(), "olderCopy01")

        assertEquals("olderCopy01", store().savedVideoId(song))
        assertEquals(listOf(song to true), restarted)
    }

    @Test
    fun theLastOfTwoQuickPicksIsSavedEvenWhenTheScopeRunsThemBackwards() = runTest {
        val store = store()
        val held = mutableListOf<Runnable>()
        val backwards = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                held += block
            }
        }
        val job = Job()
        val controller = AudioVersionController(CoroutineScope(job + backwards), { emptyList() }, store, { track, changed -> restarted += track to changed })
        controller.load(song)
        val search = job.children.toSet()
        controller.choose(song, "olderCopy01")
        controller.choose(song, "official001")
        val picks = job.children.toSet() - search
        held.toList().asReversed().forEach(Runnable::run)
        picks.forEach { it.join() }
        job.cancel()

        assertEquals("official001", store.savedVideoId(song))
        assertEquals(listOf(song to true, song to true), restarted)
    }

    @Test
    fun aChoiceThatCannotBeSavedIsReported() = runTest {
        val store = AudioVersionStore.create(AppPaths(temporary.root.toPath()).prepare())
        Files.createDirectories(AppPaths(temporary.root.toPath()).audioVersionsFile.resolve("blocked"))
        val controller = AudioVersionController(this, { emptyList() }, store, { track, changed -> restarted += track to changed })
        val reported = async(start = CoroutineStart.UNDISPATCHED) { controller.saveFailures.first() }
        controller.load(song)
        controller.choose(song, "olderCopy01")
        reported.await()

        assertEquals("official001", store.savedVideoId(song))
        assertEquals(emptyList<Pair<Track, Boolean>>(), restarted)
    }

    private suspend fun TestScope.pick(store: AudioVersionStore, videoId: String) {
        val before = coroutineContext.job.children.toSet()
        val controller = AudioVersionController(this, { emptyList() }, store, { track, changed ->
            assertEquals(videoId, store.savedVideoId(track))
            restarted += track to changed
        })
        controller.choose(song, videoId)
        assertEquals(before, coroutineContext.job.children.toSet())
        controller.load(song)
        controller.choose(song, videoId)
        (coroutineContext.job.children.toSet() - before).forEach { it.join() }
    }

    private fun store() = AudioVersionStore.create(AppPaths(temporary.root.toPath()).prepare())
}
