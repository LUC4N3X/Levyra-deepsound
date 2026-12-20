package com.luc4n3x.levyra.desktop.app.state

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.use
import com.luc4n3x.levyra.ui.playlistimport.SpotifyLibraryContent
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.data.playlistimport.*
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.nexus.playlistimport.*
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SpotifyLibraryBatchTest {
    @get:Rule val folder = TemporaryFolder()
    private val source = """{"tracks":[{"track":"First","artist":"Band"},{"track":"First","artist":"Band"}],
        "playlists":[{"name":"Road","items":[{"track":{"trackName":"Second","artistName":"Band"}},
        {"track":{"trackName":"Third","artistName":"Band"}}]}]}"""

    private var collide = false
    private val calls = ConcurrentHashMap<String, Int>()
    private val writes = mutableListOf<Pair<Boolean, List<String>>>()
    private fun CoroutineScope.batch(before: suspend (String) -> Unit) = PlaylistImportBatch(
        this, object : PlaylistCandidateProvider {
            override suspend fun candidates(identity: ImportedTrackIdentity, broad: Boolean): List<CatalogCandidate> {
                val title = identity.title
                calls.merge(title, 1, Int::plus)
                before(title)
                val id = if (collide && title == "Third") "Second" else title
                val track = Track(id, title, "Band", videoUrl = "https://example.test/track").toDiscoveryTrack()
                return listOf(track.copy(videoType = "ATV").toMatchCandidate())
            }
            override suspend fun search(query: String, origin: CandidateOrigin) = emptyList<CatalogCandidate>()
        }, PlaylistImportSessionStore(folder.root)
    ) { _, _, favorites, tracks ->
        writes += favorites to tracks.map { it.title }
        tracks.size
    }

    private suspend fun PlaylistImportBatch.idle() = withTimeout(10000) { state.first { !it.busy } }
    private suspend fun PlaylistImportBatch.begin() {
        load { source.byteInputStream() }
        val choices = idle().choices
        assertEquals(2, choices.size)
        start(choices.map { it.key }.toSet(), true, "Liked")
    }

    @Test fun partialRetryResolvesOnlyMissingAndDoesNotRepeatFavorites() = runBlocking {
        val batch = batch { if (it == "Third" && calls[it] == 1) throw IOException() }
        batch.begin()
        val partial = batch.idle()
        assertNull(partial.failure)
        assertEquals(1, partial.errors)
        assertEquals(1, partial.missing.size)
        assertEquals(listOf(true to listOf("First"), false to listOf("Second")), writes)
        batch.retry()
        assertTrue(batch.idle().missing.isEmpty())
        assertEquals(mapOf("First" to 1, "Second" to 1, "Third" to 2), calls)
        assertEquals(false to listOf("Second", "Third"), writes.last())
    }

    @Test fun lookupTimeoutKeepsOtherWorkersRunning() = runBlocking {
        val batch = batch { if (it == "Third") withTimeout(1) { awaitCancellation() } }
        batch.begin()
        val partial = batch.idle()
        assertEquals(1, partial.errors)
        assertEquals(1, partial.missing.size)
        assertEquals(false to listOf("Second"), writes.last())
    }

    @Test fun collisionIsResolvedAgainAfterReview() = runBlocking {
        collide = true
        val batch = batch { if (it == "Third") delay(30) }
        batch.begin()
        assertEquals(1, batch.idle().missing.size)
        collide = false
        batch.retry()
        assertTrue(batch.idle().missing.isEmpty())
        assertEquals(3, calls.getValue("Second") + calls.getValue("Third"))
        assertEquals(false to listOf("Second", "Third"), writes.last())
    }

    @Test fun cancelAndReopenRestoresPartialSessionInSourceOrder() = runBlocking {
        val batch = batch { if (it == "Second") awaitCancellation() }
        batch.begin()
        withTimeout(10000) { batch.state.first { it.done == 3 } }
        batch.cancel()
        assertTrue(batch.idle().paused)
        assertEquals(1, writes.size)
        val restored = batch { }
        restored.begin()
        assertNull(restored.idle().failure)
        assertEquals(1, calls["Third"])
        assertEquals(false to listOf("Second", "Third"), writes.last())
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test fun compactPickerSelectsEveryCollectionAndKeepsTheActionVisible() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val batch = scope.batch { }
            batch.load { source.byteInputStream() }
            runBlocking { batch.idle() }
            val pack = LevyraL10n.app("it")
            fun find(node: SemanticsNode, text: String): SemanticsNode? {
                if (node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(text) } == true) return node
                return node.children.firstNotNullOfOrNull { find(it, text) }
            }
            ImageComposeScene(340, 620) {
                androidx.compose.material3.MaterialTheme { SpotifyLibraryContent("it", batch, {}, {}) }
            }.use { scene ->
                scene.render().close()
                fun action(text: String): SemanticsNode {
                    val node = scene.semanticsOwners.firstNotNullOf { find(it.rootSemanticsNode, text) }
                    return generateSequence(node) { it.parent }.first { it.config.contains(SemanticsActions.OnClick) }
                }
                assertTrue(action(pack["core_select_all"]).config[SemanticsActions.OnClick].action!!.invoke())
                scene.render().close()
                val button = action(pack["playlist_import_hub_import_action"].replace("{count}", "4"))
                assertFalse(button.config.contains(SemanticsProperties.Disabled))
                val bounds = button.boundsInRoot
                assertTrue(bounds.height > 0 && bounds.bottom <= 620 && bounds.left >= 0 && bounds.right <= 340)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test fun cancelBeforeReadCompletesReleasesBusyState() = runBlocking {
        val batch = batch { }
        batch.load { source.byteInputStream() }
        batch.cancel()
        assertFalse(batch.idle().busy)
        assertTrue(writes.isEmpty())
    }

    @Test fun inferredIsrcPreservesAmbiguityForMultipleCorroboratedCandidates() {
        val isrc = "USQX91300809"
        val reference = ImportedTrackIdentity(0, "Song", listOf("Main"), durationMs = 200_000L, isrc = isrc)
        val first = Track("a", "Song", "Main", durationMs = 198_000L, videoUrl = "https://example.test/a")
            .toDiscoveryTrack().toMatchCandidate()
        val second = Track("b", "Song", "Main", durationMs = 202_000L, videoUrl = "https://example.test/b")
            .toDiscoveryTrack().toMatchCandidate()

        val ambiguous = inferredIsrcCandidates(reference, isrc, listOf(first, second))
        assertTrue(ambiguous.all { it.candidate.isrc.isEmpty() })
        val ambiguousOutcome = PlaylistMatchEngine.select(reference, ambiguous.map { it.candidate }, ResolutionPreference.SMART)
        assertFalse(ambiguousOutcome.confidence.autoAccepted)

        val unique = inferredIsrcCandidates(reference, isrc, listOf(first))
        assertEquals(isrc, unique.single().candidate.isrc)
        assertTrue(PlaylistMatchEngine.select(reference, unique.map { it.candidate }, ResolutionPreference.SMART).confidence.autoAccepted)
    }
}
