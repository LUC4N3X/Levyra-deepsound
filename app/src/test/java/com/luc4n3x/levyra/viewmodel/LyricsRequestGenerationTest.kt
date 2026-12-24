package com.luc4n3x.levyra.viewmodel

import android.content.Context
import com.luc4n3x.levyra.data.LyricsBatchTranslation
import com.luc4n3x.levyra.data.LyricsRepository
import com.luc4n3x.levyra.data.LyricsTranslationBackend
import com.luc4n3x.levyra.data.OnlineLyricsTextService
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.local.LyricsSelectionDao
import com.luc4n3x.levyra.data.local.LyricsSelectionEntity
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.lyricsSelectionKey
import com.luc4n3x.levyra.domain.LevyraIntelligenceSummary
import com.luc4n3x.levyra.domain.LevyraLocalIntelligence
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.LyricsTranslationState
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.AdaptivePlaybackPolicy
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.stubbing.Answer

class LyricsRequestGenerationTest {
    @After
    fun tearDown() {
        LocalModePolicy.resetForTest(false)
    }

    @Test
    fun translatedResultAppliesOnlyToTheCurrentGenerationAndTrack() {
        assertTrue(isCurrentLyricsRequest(7L, 7L, "track-a", "track-a"))
        assertFalse(isCurrentLyricsRequest(6L, 7L, "track-a", "track-a"))
        assertFalse(isCurrentLyricsRequest(7L, 7L, "track-a", "track-b"))
        assertFalse(isCurrentLyricsRequest(7L, 7L, "track-a", null))
    }

    @Test
    fun automaticCancelsPausedEnrichmentBeforeClearingSelection() = runBlocking {
        LocalModePolicy.resetForTest(false)
        val track = sampleTrack()
        val enrichmentStarted = CompletableDeferred<Unit>()
        val releaseEnrichment = CompletableDeferred<Unit>()
        val selectionDao = TestSelectionDao()
        val repository = LyricsRepository.forTests(
            selectionDao = selectionDao,
            translationBackend = object : LyricsTranslationBackend {
                override val version = "paused"
                override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation {
                    enrichmentStarted.complete(Unit)
                    withContext(NonCancellable) { releaseEnrichment.await() }
                    return LyricsBatchTranslation.Success(texts.map { "Translated $it" })
                }
            }
        )
        val initial = LyricsRepository.LyricsResult(
            synced = true,
            lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "Buenos dias")),
            provider = "LRCLIB",
            confidence = 90,
            cached = true,
            translationState = LyricsTranslationState.DISABLED
        )
        val offKey = lyricsSelectionKey(track.title, track.artist, track.durationMs / 1_000L, track.id, "en", translate = false)
        selectionDao.upsert(selectionEntity(offKey, repository.serializeResult(initial)))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val uiState = MutableStateFlow(LevyraUiState(currentTrack = track, languageCode = "en", lyricsTranslationEnabled = true))
        val controller = newController(scope, uiState, repository)
        try {
            controller.fetch(track)
            withTimeout(5_000L) { enrichmentStarted.await() }
            withTimeout(5_000L) { uiState.first { it.lyricsManualSelection } }

            selectionDao.onDelete = { LocalModePolicy.resetForTest(true) }
            controller.useAutomatic()
            assertFalse(selectionDao.isEmpty())
            releaseEnrichment.complete(Unit)

            withTimeout(5_000L) { uiState.first { !it.lyricsManualSelection } }
            assertTrue(selectionDao.isEmpty())
        } finally {
            releaseEnrichment.complete(Unit)
            scope.cancel()
        }
    }

    @Test
    fun cancelledFetchResolvesPendingTranslationState() = runBlocking {
        assertPendingResolvesOnCancel(switchToLocalMode = true, expected = LyricsTranslationState.UNAVAILABLE)
        assertPendingResolvesOnCancel(switchToLocalMode = false, expected = LyricsTranslationState.FAILED)
    }

    @Test
    fun closingDuringVersionSelectionClearsPendingTranslationAndLoading() = runBlocking {
        LocalModePolicy.resetForTest(false)
        val track = sampleTrack()
        val enrichmentStarted = CompletableDeferred<Unit>()
        val releaseEnrichment = CompletableDeferred<Unit>()
        val selectionDao = TestSelectionDao()
        val repository = LyricsRepository.forTests(
            selectionDao = selectionDao,
            translationBackend = object : LyricsTranslationBackend {
                override val version = "paused"
                override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation {
                    enrichmentStarted.complete(Unit)
                    releaseEnrichment.await()
                    return LyricsBatchTranslation.Success(texts.map { "Translated $it" })
                }
            }
        )
        val pending = LyricsRepository.LyricsResult(
            synced = true,
            lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "Buenos dias")),
            provider = "LRCLIB",
            confidence = 90,
            cached = true,
            translationState = LyricsTranslationState.PENDING
        )
        val onKey = lyricsSelectionKey(track.title, track.artist, track.durationMs / 1_000L, track.id, "en", translate = true)
        selectionDao.upsert(selectionEntity(onKey, repository.serializeResult(pending)))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val uiState = MutableStateFlow(LevyraUiState(currentTrack = track, languageCode = "en", lyricsTranslationEnabled = true))
        val controller = newController(scope, uiState, repository)
        try {
            controller.fetch(track)
            withTimeout(5_000L) { enrichmentStarted.await() }
            withTimeout(5_000L) { uiState.first { it.lyricsTranslationState == LyricsTranslationState.PENDING } }

            controller.selectVersion(
                LyricsRepository.LyricsVersion(
                    id = "cand-2",
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSec = track.durationMs / 1_000L,
                    result = pending.copy(lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "Hola mundo"))),
                    selected = false
                )
            )
            controller.close()

            assertFalse(uiState.value.lyricsLoading)
            assertEquals(LyricsTranslationState.FAILED, uiState.value.lyricsTranslationState)
        } finally {
            releaseEnrichment.complete(Unit)
            scope.cancel()
        }
    }

    @Test
    fun closingBeforeTheFirstLyricsClearsLoading() = runBlocking {
        withPausedSelection { controller, uiState, selectionDao, track ->
            val restoreStarted = CompletableDeferred<Unit>()
            selectionDao.onGet = {
                restoreStarted.complete(Unit)
                awaitCancellation()
            }
            controller.fetch(track)
            withTimeout(5_000L) { restoreStarted.await() }

            startSelection(controller)
            assertTrue(uiState.value.lyricsLoading)
            controller.close()

            assertFalse(uiState.value.lyricsLoading)

            val reopenedFetch = CompletableDeferred<Unit>()
            selectionDao.onGet = {
                reopenedFetch.complete(Unit)
                awaitCancellation()
            }
            controller.open()
            withTimeout(5_000L) { reopenedFetch.await() }
        }
    }

    @Test
    fun reopeningTheVersionListDuringSelectionResolvesPendingTranslation() = runBlocking {
        withPausedSelection { controller, uiState, selectionDao, _ ->
            startSelection(controller)
            uiState.update { it.copy(lyricsTranslationState = LyricsTranslationState.PENDING) }
            selectionDao.onGet = { awaitCancellation() }

            controller.loadVersions()

            assertEquals(LyricsTranslationState.FAILED, uiState.value.lyricsTranslationState)
        }
    }

    @Test
    fun togglingTranslationDuringSelectionKeepsTheChosenVersion() = runBlocking {
        withPausedSelection { controller, uiState, selectionDao, track ->
            startSelection(controller)
            uiState.update { it.copy(lyricsTranslationEnabled = false, lyricsTranslationState = LyricsTranslationState.DISABLED) }

            controller.applyTranslationSetting(track)

            val chosen = withTimeout(5_000L) { uiState.first { it.lyricsManualSelection } }
            assertEquals("Hola mundo", chosen.lyrics.single().text)
            assertEquals("cand-2", selectionDao.get(selectionKey(track, translate = false))?.candidateId)
            assertNull(selectionDao.get(selectionKey(track, translate = true)))
        }
    }

    @Test
    fun enteringLocalModeDuringSelectionKeepsTheChosenVersionOffline() = runBlocking {
        LocalModePolicy.resetForTest(false)
        val track = sampleTrack()
        val localModeRequests = AtomicInteger()
        val selectionDao = TestSelectionDao()
        val onlineText = OnlineLyricsTextService(
            OkHttpClient.Builder()
                .addInterceptor {
                    if (LocalModePolicy.isEnabled()) localModeRequests.incrementAndGet()
                    throw IOException("offline")
                }
                .build()
        )
        val repository = LyricsRepository.forTests(
            selectionDao = selectionDao,
            onlineLyricsText = onlineText,
            translationBackend = pausedBackend
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val uiState = MutableStateFlow(LevyraUiState(currentTrack = track, languageCode = "en", lyricsTranslationEnabled = true))
        val controller = newController(scope, uiState, repository)
        try {
            controller.selectVersion(
                LyricsRepository.LyricsVersion(
                    id = "cand-2",
                    title = track.title,
                    artist = track.artist,
                    album = "",
                    durationSec = track.durationMs / 1_000L,
                    result = LyricsRepository.LyricsResult(
                        synced = true,
                        lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "また会う日まで")),
                        provider = "LRCLIB",
                        confidence = 90,
                        cached = false,
                        translationState = LyricsTranslationState.PENDING
                    ),
                    selected = false
                )
            )
            withTimeout(5_000L) { pausedBackend.started.await() }
            LocalModePolicy.resetForTest(true)

            controller.enterLocalMode(track)

            val chosen = withTimeout(5_000L) { uiState.first { it.lyricsManualSelection } }
            assertEquals("また会う日まで", chosen.lyrics.single().text)
            assertEquals(LyricsTranslationState.UNAVAILABLE, chosen.lyricsTranslationState)
            assertEquals("cand-2", selectionDao.get(selectionKey(track, translate = true))?.candidateId)
            assertEquals(0, localModeRequests.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun enteringLocalModeWhileAnalyzingKeepsTheAppliedTranslation() = runBlocking {
        LocalModePolicy.resetForTest(false)
        val track = sampleTrack()
        val selectionDao = TestSelectionDao()
        val repository = LyricsRepository.forTests(
            selectionDao = selectionDao,
            translationBackend = object : LyricsTranslationBackend {
                override val version = "prefixing"
                override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation =
                    LyricsBatchTranslation.Success(texts.map { "t:$it" })
            }
        )
        val analysisStarted = CountDownLatch(1)
        val releaseAnalysis = CountDownLatch(1)
        val releasedByTest = AtomicBoolean(false)
        val intelligence = mock(
            LevyraLocalIntelligence::class.java,
            Answer<Any?> {
                analysisStarted.countDown()
                releasedByTest.set(releaseAnalysis.await(5L, TimeUnit.SECONDS))
                LevyraIntelligenceSummary()
            }
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val uiState = MutableStateFlow(LevyraUiState(currentTrack = track, languageCode = "en", lyricsTranslationEnabled = true))
        val controller = newController(scope, uiState, repository, intelligence)
        try {
            controller.selectVersion(chosenVersion())
            assertTrue(analysisStarted.await(5L, TimeUnit.SECONDS))

            LocalModePolicy.resetForTest(true)
            controller.enterLocalMode(track)
            releaseAnalysis.countDown()
            withTimeout(5_000L) { scope.coroutineContext.job.children.toList().joinAll() }

            assertTrue(releasedByTest.get())
            assertEquals("t:Hola mundo", uiState.value.lyrics.single().translated)
            assertTrue(selectionDao.get(selectionKey(track, translate = true))?.payload.orEmpty().contains("t:Hola mundo"))
            assertEquals(1, selectionDao.upserts)
        } finally {
            releaseAnalysis.countDown()
            scope.cancel()
        }
    }

    private class PausedBackend : LyricsTranslationBackend {
        val started = CompletableDeferred<Unit>()
        override val version = "paused"
        override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation {
            started.complete(Unit)
            awaitCancellation()
        }
    }

    private val pausedBackend = PausedBackend()

    private suspend fun withPausedSelection(
        block: suspend (LyricsController, MutableStateFlow<LevyraUiState>, TestSelectionDao, Track) -> Unit
    ) {
        LocalModePolicy.resetForTest(false)
        val track = sampleTrack()
        val selectionDao = TestSelectionDao()
        val repository = LyricsRepository.forTests(selectionDao = selectionDao, translationBackend = pausedBackend)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val uiState = MutableStateFlow(LevyraUiState(currentTrack = track, languageCode = "en", lyricsTranslationEnabled = true))
        try {
            block(newController(scope, uiState, repository), uiState, selectionDao, track)
        } finally {
            scope.cancel()
        }
    }

    private suspend fun startSelection(controller: LyricsController) {
        controller.selectVersion(chosenVersion())
        withTimeout(5_000L) { pausedBackend.started.await() }
    }

    private fun chosenVersion() = LyricsRepository.LyricsVersion(
        id = "cand-2",
        title = "Song",
        artist = "Artist",
        album = "",
        durationSec = 180L,
        result = LyricsRepository.LyricsResult(
            synced = true,
            lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "Hola mundo")),
            provider = "LRCLIB",
            confidence = 90,
            cached = false
        ),
        selected = false
    )

    private fun selectionKey(track: Track, translate: Boolean) =
        lyricsSelectionKey(track.title, track.artist, track.durationMs / 1_000L, track.id, "en", translate)

    private suspend fun assertPendingResolvesOnCancel(
        switchToLocalMode: Boolean,
        expected: LyricsTranslationState
    ) {
        LocalModePolicy.resetForTest(false)
        val track = sampleTrack()
        val enrichmentStarted = CompletableDeferred<Unit>()
        val releaseEnrichment = CompletableDeferred<Unit>()
        val selectionDao = TestSelectionDao()
        val repository = LyricsRepository.forTests(
            selectionDao = selectionDao,
            translationBackend = object : LyricsTranslationBackend {
                override val version = "paused"
                override suspend fun translate(texts: List<String>, targetLanguageTag: String): LyricsBatchTranslation {
                    enrichmentStarted.complete(Unit)
                    releaseEnrichment.await()
                    return LyricsBatchTranslation.Success(texts.map { "Translated $it" })
                }
            }
        )
        val pending = LyricsRepository.LyricsResult(
            synced = true,
            lines = listOf(LyricLine(startMs = 0L, endMs = 1_000L, text = "Buenos dias")),
            provider = "LRCLIB",
            confidence = 90,
            cached = true,
            translationState = LyricsTranslationState.PENDING
        )
        val onKey = lyricsSelectionKey(track.title, track.artist, track.durationMs / 1_000L, track.id, "en", translate = true)
        selectionDao.upsert(selectionEntity(onKey, repository.serializeResult(pending)))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val uiState = MutableStateFlow(LevyraUiState(currentTrack = track, languageCode = "en", lyricsTranslationEnabled = true))
        val controller = newController(scope, uiState, repository)
        try {
            controller.fetch(track)
            withTimeout(5_000L) { enrichmentStarted.await() }
            withTimeout(5_000L) { uiState.first { it.lyricsTranslationState == LyricsTranslationState.PENDING } }

            if (switchToLocalMode) LocalModePolicy.resetForTest(true)
            controller.cancelRequests()

            val resolved = withTimeout(5_000L) { uiState.first { it.lyricsTranslationState != LyricsTranslationState.PENDING } }
            assertEquals(expected, resolved.lyricsTranslationState)
        } finally {
            releaseEnrichment.complete(Unit)
            scope.cancel()
        }
    }

    private fun newController(
        scope: CoroutineScope,
        uiState: MutableStateFlow<LevyraUiState>,
        lyricsRepository: LyricsRepository,
        localIntelligence: LevyraLocalIntelligence = LevyraLocalIntelligence()
    ) = LyricsController(
        scope = scope,
        uiState = uiState,
        context = mock(Context::class.java),
        repository = mock(YoutubeMusicRepository::class.java),
        lyricsRepository = lyricsRepository,
        playbackGeneration = PlaybackGenerationGuard(),
        queueEngine = mock(PersistentQueueEngine::class.java),
        adaptivePlaybackPolicy = mock(AdaptivePlaybackPolicy::class.java),
        localIntelligence = localIntelligence,
        lyricsNetworkProfile = { LyricsNetworkProfile(connected = true, unmetered = true) }
    )

    private fun sampleTrack() = Track(
        id = "dQw4w9WgXcQ",
        title = "Song",
        artist = "Artist",
        album = "",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "youtube",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )

    private fun selectionEntity(key: String, payload: String) = LyricsSelectionEntity(
        trackKey = key,
        candidateId = "cand-1",
        provider = "LRCLIB",
        title = "Song",
        artist = "Artist",
        durationSec = 180L,
        payload = payload,
        updatedAt = 0L
    )

    private class TestSelectionDao : LyricsSelectionDao {
        private val rows = ConcurrentHashMap<String, LyricsSelectionEntity>()
        var onDelete: (() -> Unit)? = null
        var onGet: (suspend () -> Unit)? = null
        var upserts = 0
        override suspend fun get(trackKey: String): LyricsSelectionEntity? {
            onGet?.invoke()
            return rows[trackKey]
        }
        override suspend fun upsert(entity: LyricsSelectionEntity) {
            upserts++
            rows[entity.trackKey] = entity
        }
        override suspend fun delete(trackKey: String) {
            rows.remove(trackKey)
            onDelete?.invoke()
        }
        override suspend fun countProviderSelections() = rows.size
        override suspend fun deleteOldestProviderSelections(count: Int) = Unit
        fun isEmpty(): Boolean = rows.isEmpty()
    }
}
