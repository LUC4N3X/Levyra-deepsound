package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.playlistimport.CatalogCandidate
import com.luc4n3x.levyra.data.playlistimport.PlaylistCandidateProvider
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportInput
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportPhase
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportSessionStore
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportSourceAdapter
import com.luc4n3x.levyra.data.playlistimport.PlaylistReadProgress
import com.luc4n3x.levyra.data.playlistimport.PlaylistSourceResult
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.PlaylistImportFailureKind
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.nexus.playlistimport.CandidateKind
import com.luc4n3x.levyra.nexus.playlistimport.CandidateOrigin
import com.luc4n3x.levyra.nexus.playlistimport.DetectedPlaylistInput
import com.luc4n3x.levyra.nexus.playlistimport.ImportedPlaylistDescriptor
import com.luc4n3x.levyra.nexus.playlistimport.ImportedTrackIdentity
import com.luc4n3x.levyra.nexus.playlistimport.MatchCandidate
import com.luc4n3x.levyra.nexus.playlistimport.ParsedPlaylist
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistImportCompleteness
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistImportSource
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlaylistImportControllerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val executor = Executors.newSingleThreadExecutor()
    private val main = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val gateway = FakeGateway()
    private val store by lazy { PlaylistImportSessionStore(folder.newFolder("sessions")) }
    private val controller by lazy {
        PlaylistImportController(scope, listOf(FakeSpotifyAdapter()), FakeCatalog(), store, gateway, Dispatchers.IO)
    }

    @After
    fun tearDown() {
        scope.cancel()
        executor.shutdownNow()
    }

    @Test
    fun `large imports preserve every position and separate retriable errors`() = runBlocking {
        for (size in listOf(10, 50, 100, 500, 1083)) {
            val calls = java.util.concurrent.atomic.AtomicInteger()
            val active = java.util.concurrent.atomic.AtomicInteger()
            val peak = java.util.concurrent.atomic.AtomicInteger()
            var offline = true
            val adapter = object : PlaylistImportSourceAdapter {
                override val sources = setOf(PlaylistImportSource.SPOTIFY)
                override suspend fun read(input: PlaylistImportInput, detected: DetectedPlaylistInput, progress: PlaylistReadProgress): PlaylistSourceResult {
                    val rows = List(size) { ImportedTrackIdentity(it, "Song $it", listOf("Artist"), durationMs = 200_000) }
                    return PlaylistSourceResult(ParsedPlaylist(ImportedPlaylistDescriptor(PlaylistImportSource.SPOTIFY, title = "Load $size"), rows, PlaylistImportCompleteness.Complete))
                }
            }
            val catalog = object : PlaylistCandidateProvider {
                override suspend fun candidates(identity: ImportedTrackIdentity, broad: Boolean): List<CatalogCandidate> {
                    calls.incrementAndGet()
                    val current = active.incrementAndGet()
                    peak.updateAndGet { maxOf(it, current) }
                    try {
                        kotlinx.coroutines.delay(1)
                        if (offline && identity.position % 10 == 0) throw java.io.IOException("Offline")
                        val id = "track-${identity.position}"
                        return listOf(CatalogCandidate(MatchCandidate(id, identity.title, identity.artists, durationMs = 200_000, kind = CandidateKind.SONG), track(id, identity.title)))
                    } finally {
                        active.decrementAndGet()
                    }
                }
                override suspend fun search(query: String, origin: CandidateOrigin) = emptyList<CatalogCandidate>()
            }
            val subject = PlaylistImportController(scope, listOf(adapter), catalog, PlaylistImportSessionStore(folder.newFolder("load-$size")), gateway)
            val started = System.nanoTime()
            withContext(main) { subject.open(); subject.updateInput(PLAYLIST_A); subject.start() }
            val review = withTimeout(30_000) { subject.state.first { it.step == PlaylistImportStep.REVIEW } }
            assertEquals(size, review.entries.size)
            assertEquals((0 until size).toList(), review.entries.map { it.identity.position })
            assertEquals((size + 9) / 10, review.counts.errors)
            assertEquals(0, review.counts.missing)
            assertEquals(size + review.counts.errors, calls.get())
            assertTrue(peak.get() <= PlaylistImportController.RESOLUTION_WORKERS)
            offline = false
            withContext(main) { subject.retryUnresolved() }
            val recovered = withTimeout(30_000) { subject.state.first { it.step == PlaylistImportStep.REVIEW } }
            assertEquals(size, recovered.counts.matched)
            assertEquals(0, recovered.counts.errors)
            assertEquals(size + 2 * review.counts.errors, calls.get())
            println("IMPORT_LOAD size=$size calls=${calls.get()} peak=${peak.get()} elapsedMs=${(System.nanoTime() - started) / 1_000_000}")
            withContext(main) { subject.finish() }
        }
    }

    @Test
    fun `transient lookup failures are retried once before review without losing or duplicating tracks`() = runBlocking {
        val size = 40
        val attempts = java.util.concurrent.ConcurrentHashMap<Int, java.util.concurrent.atomic.AtomicInteger>()
        val adapter = object : PlaylistImportSourceAdapter {
            override val sources = setOf(PlaylistImportSource.SPOTIFY)
            override suspend fun read(input: PlaylistImportInput, detected: DetectedPlaylistInput, progress: PlaylistReadProgress): PlaylistSourceResult {
                val rows = List(size) { ImportedTrackIdentity(it, "Song $it", listOf("Artist"), durationMs = 200_000) }
                return PlaylistSourceResult(ParsedPlaylist(ImportedPlaylistDescriptor(PlaylistImportSource.SPOTIFY, title = "Transient"), rows, PlaylistImportCompleteness.Complete))
            }
        }
        val catalog = object : PlaylistCandidateProvider {
            override suspend fun candidates(identity: ImportedTrackIdentity, broad: Boolean): List<CatalogCandidate> {
                val attempt = attempts.getOrPut(identity.position) { java.util.concurrent.atomic.AtomicInteger() }.incrementAndGet()
                if (identity.position % 3 == 0 && attempt == 1) throw java.io.IOException("Throttled")
                val id = "track-${identity.position}"
                return listOf(CatalogCandidate(MatchCandidate(id, identity.title, identity.artists, durationMs = 200_000, kind = CandidateKind.SONG), track(id, identity.title)))
            }
            override suspend fun search(query: String, origin: CandidateOrigin) = emptyList<CatalogCandidate>()
        }
        val subject = PlaylistImportController(scope, listOf(adapter), catalog, PlaylistImportSessionStore(folder.newFolder("transient")), gateway)
        withContext(main) { subject.open(); subject.updateInput(PLAYLIST_A); subject.start() }
        val review = withTimeout(30_000) { subject.state.first { it.step == PlaylistImportStep.REVIEW } }
        assertEquals((0 until size).toList(), review.entries.map { it.identity.position })
        assertEquals(size, review.counts.matched)
        assertEquals(0, review.counts.errors)
        assertEquals((0 until size).map { "track-$it" }, review.entries.map { it.selected?.candidate?.id })
        assertTrue(attempts.values.all { it.get() <= 2 })
    }

    @Test
    fun `a failed create keeps the target controls available after resume`() {
        gateway.commitFailure = java.io.IOException("disk")
        act { open() }
        val review = importToReview(PLAYLIST_A)
        val sessionId = requireNotNull(review.sessionId)
        act { confirm() }
        await { it.step == PlaylistImportStep.REVIEW && it.failure != null }
        act { cancel() }
        await { it.step == PlaylistImportStep.INPUT }
        act { resume(sessionId) }
        val resumed = await { it.step == PlaylistImportStep.REVIEW }
        assertNull(resumed.committedPlaylistId)
        assertFalse(resumed.targetLocked)
        act { loadTargetOptions() }
        await { it.targetOptions.isNotEmpty() }
        act { close() }
        act { open() }
        assertEquals(PlaylistImportStep.REVIEW, controller.state.value.step)
        act { finish() }
    }

    @Test
    fun `a failed append does not let a later create overwrite the old target`() {
        gateway.appendFailure = java.io.IOException("disk")
        act { open() }
        importToReview(PLAYLIST_A)
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        act { confirm() }
        await { it.step == PlaylistImportStep.REVIEW && it.failure != null }
        gateway.appendFailure = null
        act { clearTarget() }
        await { it.targetPlaylistId == null }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        val created = requireNotNull(gateway.commits.singleOrNull())
        assertFalse(created.first == "existing-1")
        act { finish() }
    }

    @Test
    fun `the new playlist id is saved before the playlist is written`() {
        var savedId: String? = null
        gateway.beforeCommit = { savedId = store.load(store.resumable().single().id)?.committedPlaylistId }
        act { open() }
        importToReview(PLAYLIST_A)
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(gateway.commits.single().first, savedId)
        act { finish() }
    }

    @Test
    fun `a session that cannot be saved does not create a playlist`() {
        act { open() }
        val sessionId = requireNotNull(importToReview(PLAYLIST_A).sessionId)
        runBlocking {
            withTimeout(TIMEOUT_MS) {
                while (store.load(sessionId)?.phase != PlaylistImportPhase.REVIEW) delay(10)
            }
        }
        val blocked = File(folder.root, "sessions/$sessionId.tmp")
        assertTrue(blocked.mkdirs())
        act { confirm() }
        val failed = await { it.step == PlaylistImportStep.REVIEW && it.failure != null }
        assertEquals(PlaylistImportFailureKind.STORAGE, failed.failure)
        assertTrue(gateway.commits.isEmpty())
        assertTrue(blocked.delete())
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(1, gateway.commits.size)
        act { finish() }
    }

    @Test
    fun `confirming with a selected target appends to it instead of creating a playlist`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { loadTargetOptions() }
        val options = await { it.targetOptions.isNotEmpty() }
        assertEquals(listOf("Weekly"), options.targetOptions.map { it.name })
        act { selectTarget(options.targetOptions.first()) }
        val targeted = await { it.targetPlaylistId == "existing-1" }
        assertEquals("Weekly", targeted.targetPlaylistName)
        assertFalse(targeted.importDuplicates)
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals("existing-1", summary.committedPlaylistId)
        assertTrue(requireNotNull(summary.summary).appended)
        assertTrue(gateway.commits.isEmpty())
        val append = requireNotNull(gateway.appends.singleOrNull())
        assertEquals("existing-1", append.first)
        assertTrue(append.third)
        assertEquals(0, requireNotNull(summary.summary).existingDuplicates)
        act { finish() }
    }

    @Test
    fun `add-duplicates toggle flips the append policy and the summary reports skipped repeats`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { loadTargetOptions() }
        await { it.targetOptions.isNotEmpty() }
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")); setImportDuplicates(true) }
        await { it.importDuplicates }
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        val append = requireNotNull(gateway.appends.singleOrNull())
        assertFalse(append.third)
        val report = requireNotNull(summary.summary)
        assertTrue(report.appended)
        assertEquals(0, report.existingDuplicates)
        act { finish() }
    }

    @Test
    fun `reconfirming after fixMissing does not write already imported entries again`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { loadTargetOptions() }
        await { it.targetOptions.isNotEmpty() }
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")); setImportDuplicates(true) }
        await { it.importDuplicates }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(2, gateway.appends.size)
        assertTrue(requireNotNull(summary.summary).appended)
        assertTrue(gateway.appends.last().second.isEmpty())
        assertFalse(gateway.appends.last().third)
        assertEquals(listOf("a1"), gateway.playlists["existing-1"])
        assertEquals(0, requireNotNull(summary.summary).imported)
        act { finish() }
    }

    @Test
    fun `the duplicates policy cannot change after the first write`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { setImportDuplicates(true) }
        assertFalse(controller.state.value.importDuplicates)
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        assertTrue(gateway.appends.last().third)
        act { finish() }
    }

    @Test
    fun `entries resolved after the first import are appended with the duplicates policy`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")); setImportDuplicates(true) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { chooseManual(1, candidate("a1", "Song A1")) }
        await { it.counts.matched == 2 }
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(listOf("a1"), gateway.appends.last().second)
        assertFalse(gateway.appends.last().third)
        assertEquals(listOf("a1", "a1"), gateway.playlists["existing-1"])
        assertEquals(1, requireNotNull(summary.summary).imported)
        act { finish() }
    }

    @Test
    fun `repeats inside the source are not reported as already in the target`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { chooseManual(1, candidate("a1", "Song A1")); selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(listOf("a1", "a1"), gateway.appends.single().second)
        assertTrue(gateway.appends.single().third)
        val report = requireNotNull(summary.summary)
        assertEquals(1, report.imported)
        assertEquals(0, report.existingDuplicates)
        act { finish() }
    }

    @Test
    fun `entries already in the target are reported as skipped duplicates`() {
        gateway.playlists["existing-1"] = mutableListOf("a1")
        act { open() }
        importToReview(PLAYLIST_A)
        act { chooseManual(1, candidate("a1", "Song A1")); selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        val report = requireNotNull(summary.summary)
        assertEquals(0, report.imported)
        assertEquals(1, report.existingDuplicates)
        act { finish() }
    }

    @Test
    fun `the target is locked once the import has been written`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { selectTarget(PlaylistTargetOption("existing-2", "Focus")); clearTarget(); loadTargetOptions() }
        val locked = controller.state.value
        assertEquals("existing-1", locked.targetPlaylistId)
        assertEquals("Weekly", locked.targetPlaylistName)
        assertTrue(locked.targetOptions.isEmpty())
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(listOf("existing-1", "existing-1"), gateway.appends.map { it.first })
        assertEquals("Weekly", requireNotNull(summary.summary).playlistName)
        act { finish() }
    }

    @Test
    fun `a picker load that finishes after the picker closed does not reopen it`() {
        val gate = CompletableDeferred<Unit>()
        gateway.optionsGate = gate
        act { open() }
        importToReview(PLAYLIST_A)
        act { loadTargetOptions() }
        act { clearTargetOptions() }
        gate.complete(Unit)
        act { }
        assertTrue(controller.state.value.targetOptions.isEmpty())
        act { finish() }
    }

    @Test
    fun `the target cannot change while the import is being written`() {
        val gate = CompletableDeferred<Unit>()
        gateway.appendGate = gate
        act { open() }
        importToReview(PLAYLIST_A)
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SAVING }
        act { clearTarget(); selectTarget(PlaylistTargetOption("existing-2", "Focus")); setImportDuplicates(true); loadTargetOptions(); retryUnresolved() }
        val saving = controller.state.value
        assertEquals(PlaylistImportStep.SAVING, saving.step)
        assertEquals("existing-1", saving.targetPlaylistId)
        assertFalse(saving.importDuplicates)
        assertTrue(saving.targetOptions.isEmpty())
        gate.complete(Unit)
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        assertEquals("existing-1", controller.state.value.targetPlaylistId)
        act { finish() }
    }

    @Test
    fun `an entry switched back to a candidate already written is not written again`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")); setImportDuplicates(true) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { chooseManual(0, candidate("b1", "Song B1")) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { chooseManual(0, candidate("a1", "Song A1")) }
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals(listOf("a1", "b1"), gateway.playlists["existing-1"])
        act { finish() }
    }

    @Test
    fun `appending reports the target playlist name in the summary`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { loadTargetOptions() }
        await { it.targetOptions.isNotEmpty() }
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        await { it.targetPlaylistId == "existing-1" }
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertEquals("Weekly", requireNotNull(summary.summary).playlistName)
        act { finish() }
    }

    @Test
    fun `clearing the target returns to create mode`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { loadTargetOptions() }
        await { it.targetOptions.isNotEmpty() }
        act { selectTarget(PlaylistTargetOption("existing-1", "Weekly")) }
        await { it.targetPlaylistId == "existing-1" }
        act { clearTarget() }
        val cleared = await { it.targetPlaylistId == null }
        assertNull(cleared.targetPlaylistName)
        act { confirm() }
        val summary = await { it.step == PlaylistImportStep.SUMMARY }
        assertFalse(requireNotNull(summary.summary).appended)
        assertEquals(1, gateway.commits.size)
        act { finish() }
    }

    @Test
    fun `reopening after a completed import shows a clean input and the next import is independent`() {
        act { open() }
        val reviewA = importToReview(PLAYLIST_A)
        act { confirm() }
        val summaryA = await { it.step == PlaylistImportStep.SUMMARY }
        val committedA = requireNotNull(summaryA.committedPlaylistId)
        act { fixMissing() }
        await { it.step == PlaylistImportStep.REVIEW }
        act { close() }
        val hidden = await { !it.visible }
        assertEquals(PlaylistImportStep.REVIEW, hidden.step)
        assertEquals(committedA, hidden.committedPlaylistId)

        act { open() }
        assertCleanInput(controller.state.value)

        val reviewB = importToReview(PLAYLIST_B)
        assertEquals(PLAYLIST_B_ID, reviewB.descriptor?.sourceId)
        assertNotEquals(reviewA.sessionId, reviewB.sessionId)
        assertNull(reviewB.committedPlaylistId)
        assertEquals(listOf("Song B1"), reviewB.entries.map { it.identity.title })

        act { confirm() }
        val summaryB = await { it.step == PlaylistImportStep.SUMMARY }
        val committedB = requireNotNull(summaryB.committedPlaylistId)
        assertNotEquals(committedA, committedB)
        assertFalse(requireNotNull(summaryB.summary).appended)
        assertEquals(listOf(committedA, committedB), gateway.commits.map { it.first })
        assertEquals(listOf(listOf("a1"), listOf("b1")), gateway.commits.map { it.second })
        assertTrue(gateway.appends.isEmpty())
    }

    @Test
    fun `summary reached while hidden during saving is cleared on reopen`() {
        val gate = CompletableDeferred<Unit>()
        gateway.commitGate = gate
        act { open() }
        importToReview(PLAYLIST_A)
        act { confirm() }
        await { it.step == PlaylistImportStep.SAVING }
        act { close() }
        await { !it.visible && it.busy }
        gate.complete(Unit)
        val hidden = await { it.step == PlaylistImportStep.SUMMARY }
        assertFalse(hidden.visible)

        act { open() }
        assertCleanInput(controller.state.value)
    }

    @Test
    fun `import another playlist resets the summary to a fresh input`() {
        act { open() }
        importToReview(PLAYLIST_A)
        act { confirm() }
        await { it.step == PlaylistImportStep.SUMMARY }

        act { importAnother() }
        assertCleanInput(controller.state.value)

        val reviewB = importToReview(PLAYLIST_B)
        assertEquals(PLAYLIST_B_ID, reviewB.descriptor?.sourceId)
        assertNull(reviewB.committedPlaylistId)
    }

    @Test
    fun `unfinished review survives close and reopen and stays resumable`() {
        act { open() }
        val review = importToReview(PLAYLIST_A)
        val sessionId = requireNotNull(review.sessionId)
        act { close() }
        await { !it.visible }

        act { open() }
        val reopened = controller.state.value
        assertTrue(reopened.visible)
        assertEquals(PlaylistImportStep.REVIEW, reopened.step)
        assertEquals(sessionId, reopened.sessionId)
        assertEquals(review.entries, reopened.entries)

        act { cancel() }
        val input = await { it.step == PlaylistImportStep.INPUT && it.resumable.any { session -> session.id == sessionId } }
        assertNull(input.sessionId)
        assertTrue(runBlocking { store.resumable() }.any { it.id == sessionId })

        act { resume(sessionId) }
        val resumed = await { it.step == PlaylistImportStep.REVIEW }
        assertEquals(sessionId, resumed.sessionId)
        assertEquals(PLAYLIST_A_ID, resumed.descriptor?.sourceId)
        assertTrue(gateway.commits.isEmpty())
    }

    private fun importToReview(url: String): PlaylistImportUiState {
        act {
            updateInput(url)
            start()
        }
        return await { it.step == PlaylistImportStep.REVIEW && it.descriptor?.sourceId == url.substringAfterLast('/') }
    }

    private fun assertCleanInput(state: PlaylistImportUiState) {
        assertTrue(state.visible)
        assertEquals(PlaylistImportStep.INPUT, state.step)
        assertEquals("", state.input)
        assertNull(state.descriptor)
        assertTrue(state.entries.isEmpty())
        assertNull(state.summary)
        assertNull(state.sessionId)
        assertNull(state.committedPlaylistId)
        assertNull(state.failure)
        assertEquals("", state.playlistName)
    }

    private fun act(block: PlaylistImportController.() -> Unit) = runBlocking {
        withContext(main) { controller.block() }
    }

    private fun await(predicate: (PlaylistImportUiState) -> Boolean): PlaylistImportUiState = runBlocking {
        withTimeout(TIMEOUT_MS) { controller.state.first(predicate) }
    }

    private class FakeSpotifyAdapter : PlaylistImportSourceAdapter {
        override val sources = setOf(PlaylistImportSource.SPOTIFY)

        override suspend fun read(input: PlaylistImportInput, detected: DetectedPlaylistInput, progress: PlaylistReadProgress): PlaylistSourceResult {
            val id = input.text.trim().substringAfterLast('/')
            val titles = if (id == PLAYLIST_A_ID) listOf("Song A1", "Missing A2") else listOf("Song B1")
            val tracks = titles.mapIndexed { index, title -> ImportedTrackIdentity(index, title, listOf("Artist"), durationMs = 200_000L) }
            val descriptor = ImportedPlaylistDescriptor(PlaylistImportSource.SPOTIFY, id, "Playlist $id", declaredTrackCount = tracks.size)
            return PlaylistSourceResult(ParsedPlaylist(descriptor, tracks, PlaylistImportCompleteness.Complete))
        }
    }

    private class FakeCatalog : PlaylistCandidateProvider {
        private val known = mapOf("Song A1" to "a1", "Song B1" to "b1")

        override suspend fun candidates(identity: ImportedTrackIdentity, broad: Boolean): List<CatalogCandidate> {
            val id = known[identity.title] ?: return emptyList()
            val candidate = MatchCandidate(id, identity.title, identity.artists, durationMs = identity.durationMs, kind = CandidateKind.SONG)
            return listOf(CatalogCandidate(candidate, track(id, identity.title)))
        }

        override suspend fun search(query: String, origin: CandidateOrigin): List<CatalogCandidate> = emptyList()
    }

    private class FakeGateway : PlaylistImportGateway {
        val commits = mutableListOf<Pair<String, List<String>>>()
        val appends = mutableListOf<Triple<String, List<String>, Boolean>>()
        val playlists = mutableMapOf<String, MutableList<String>>()
        var commitGate: CompletableDeferred<Unit>? = null
        var optionsGate: CompletableDeferred<Unit>? = null
        var appendGate: CompletableDeferred<Unit>? = null
        var appendFailure: Exception? = null
        var commitFailure: Exception? = null
        var beforeCommit: suspend () -> Unit = {}

        override fun languageCode(): String = "en"

        override suspend fun commit(name: String, tracks: List<Track>, playlistId: String): Playlist {
            beforeCommit()
            commitGate?.await()
            commitFailure?.let { throw it }
            commits += playlistId to tracks.map { it.id }
            return Playlist(playlistId, name, "", tracks, 0L, 0L)
        }

        override suspend fun append(playlistId: String, tracks: List<Track>, skipDuplicates: Boolean): Int {
            appendGate?.await()
            appendFailure?.let { throw it }
            val ids = tracks.map { it.id }
            appends += Triple(playlistId, ids, skipDuplicates)
            val contents = playlists.getOrPut(playlistId) { mutableListOf() }
            val additions = if (skipDuplicates) ids.distinct().filterNot { it in contents } else ids
            contents += additions
            return additions.size
        }

        override suspend fun existingPlaylists(): List<PlaylistTargetOption> {
            optionsGate?.await()
            return listOf(PlaylistTargetOption("existing-1", "Weekly"))
        }

        override fun playlistsChanged() = Unit

        override fun openPlaylist(playlistId: String) = Unit
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val PLAYLIST_A_ID = "37i9dQZF1DXcBWIGoYBM5M"
        const val PLAYLIST_B_ID = "37i9dQZF1DX0XUsuxWHRQd"
        const val PLAYLIST_A = "https://open.spotify.com/playlist/$PLAYLIST_A_ID"
        const val PLAYLIST_B = "https://open.spotify.com/playlist/$PLAYLIST_B_ID"

        fun candidate(id: String, title: String) =
            MatchCandidate(id, title, listOf("Artist"), durationMs = 200_000L, kind = CandidateKind.SONG)

        fun track(id: String, title: String) = Track(
            id = id,
            title = title,
            artist = "Artist",
            album = "",
            durationMs = 200_000L,
            streamUrl = "",
            videoUrl = "",
            thumbnailUrl = "",
            largeThumbnailUrl = "",
            source = "test",
            moodTags = emptySet(),
            energy = 50,
            vocal = 50,
            replayScore = 50,
            cacheScore = 50,
            accentStart = 0,
            accentEnd = 0
        )
    }
}
