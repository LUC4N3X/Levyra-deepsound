package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.model.*
import com.luc4n3x.levyra.desktop.core.storage.*
import com.luc4n3x.levyra.desktop.core.stream.*
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineDownloadRetryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun cancelledDownloadRefreshesWithoutReportingFailureOrDeletingItsPartial() = verifyRetry(false)
    @Test fun expiredSourceRefreshesOnceWithoutReportingTheMatchAsFailed() = verifyRetry(true)

    @Test fun playbackEnrichmentKeepsAnExplicitDownloadCopy() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val track = Track("one", "Song", "Artist", videoUrl = Track.watchUrlOf("one"))
        val preferred = Files.write(paths.downloadsDirectory.resolve("song.m4a"), byteArrayOf(1))
        val selected = Files.write(paths.downloadsDirectory.resolve("song.flac"), byteArrayOf(2))
        val store = DownloadStore.create(paths)
        store.upsert(DownloadRecord(track.id, track, DownloadStatus.COMPLETED, filePath = preferred.toString()))
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        try {
            val explicitCopy = track.copy(offlinePath = selected.toString())
            assertEquals(preferred.toString(), controller.completedTrack(track)?.offlinePath)
            assertEquals(explicitCopy, controller.completedTrack(explicitCopy) ?: explicitCopy)
        } finally { controller.shutdown() }
    }

    @Test fun deletingADownloadRemovesItsSavedLyrics() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val track = Track("one", "Song", "Artist", videoUrl = Track.watchUrlOf("one"))
        val audio = Files.write(paths.downloadsDirectory.resolve("song.m4a"), byteArrayOf(1))
        val lyrics = Files.writeString(paths.downloadsDirectory.resolve("song.lrc"), "[00:01.000]Line")
        val store = DownloadStore.create(paths)
        store.upsert(DownloadRecord(track.id, track, DownloadStatus.COMPLETED, filePath = audio.toString()))
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        try {
            controller.delete(track.id)
            assertFalse(Files.exists(audio))
            assertFalse(Files.exists(lyrics))
        } finally { controller.shutdown() }
    }

    @Test fun onlinePreferenceQueuesTheStreamAndKeepsAnExplicitDownload() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val track = Track("one", "Song", "Artist", videoUrl = Track.watchUrlOf("one"))
        val file = Files.write(paths.downloadsDirectory.resolve("song.m4a"), byteArrayOf(1))
        val store = DownloadStore.create(paths)
        store.upsert(DownloadRecord(track.id, track, DownloadStatus.COMPLETED, filePath = file.toString()))
        val settings = SettingsStore.create(paths)
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            settings, store, { _, _ -> error("Unexpected transcoding") })
        try {
            val download = store.record(track.id)!!.playableTrack()
            assertEquals(download, controller.playbackTrack(track))
            settings.update { it.copy(preferOnlineAudio = true) }
            assertEquals(track, controller.playbackTrack(track))
            assertEquals(download, controller.playbackTrack(download))
            settings.update { it.copy(preferOnlineAudio = false, highestQualityAudio = true) }
            assertEquals(track, controller.playbackTrack(track))
        } finally { controller.shutdown() }
    }

    @Test fun aDownloadOlderThanTheChosenVersionNoLongerReplacesTheStream() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val track = Track("official001", "Song", "Artist", videoUrl = Track.watchUrlOf("official001"))
        val file = Files.write(paths.downloadsDirectory.resolve("song.m4a"), byteArrayOf(1))
        var now = 1_000L
        val store = DownloadStore(JsonFileStore(paths.downloadsFile, DownloadData.serializer(), ::DownloadData), { now })
        val record = DownloadRecord(track.id, track, DownloadStatus.COMPLETED, filePath = file.toString())
        store.upsert(record)
        val versions = AudioVersionStore.create(paths)
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") }, audioVersions = versions)
        try {
            assertEquals(file.toString(), controller.playbackTrack(track).offlinePath)
            versions.choose(track, "olderCopy01")
            assertEquals(track, controller.playbackTrack(track))
            now = System.currentTimeMillis() + 1_000L
            store.upsert(record)
            assertEquals(file.toString(), controller.playbackTrack(track).offlinePath)
        } finally { controller.shutdown() }
    }

    @Test fun cancellingEveryDownloadStopsTheWholeQueueAndKeepsFinishedSongs() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val finished = Track("done", "Done", "Artist", videoUrl = Track.watchUrlOf("done"))
        val file = Files.write(paths.downloadsDirectory.resolve("done.m4a"), byteArrayOf(1))
        val queued = (1..150).map { Track("song$it", "Song $it", "Artist", videoUrl = Track.watchUrlOf("song$it")) }
        val store = DownloadStore.create(paths)
        store.upsert(DownloadRecord(finished.id, finished, DownloadStatus.COMPLETED, filePath = file.toString()))
        val resolver = PendingResolver(false)
        val controller = OfflineDownloadController(backgroundScope, paths, resolver, CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        fun count(status: DownloadStatus) = store.current.records.count { it.status == status }
        try {
            (queued + finished).forEach(controller::enqueue)
            runCurrent()
            queued.forEach(controller::enqueue)
            assertEquals(2, count(DownloadStatus.RESOLVING))
            assertEquals(148, count(DownloadStatus.QUEUED))

            controller.cancelAll()
            runCurrent()
            assertEquals(150, count(DownloadStatus.CANCELLED))
            assertEquals(DownloadStatus.COMPLETED, store.record(finished.id)?.status)
            assertEquals(2, resolver.attempts)

            controller.enqueue(queued.first())
            runCurrent()
            assertEquals(DownloadStatus.RESOLVING, store.record("song1")?.status)

            controller.retryCancelled()
            runCurrent()
            assertEquals(2, count(DownloadStatus.RESOLVING))
            assertEquals(148, count(DownloadStatus.QUEUED))

            controller.cancelAll()
            runCurrent()
            val partial = Files.write(paths.downloadsDirectory.resolve("song2.m4a.part"), byteArrayOf(1))
            store.update("song2") { it.copy(temporaryPath = partial.toString()) }
            controller.deleteCancelled()
            assertEquals(listOf(finished.id), store.current.records.map { it.id })
            assertFalse(Files.exists(partial))
            assertTrue(Files.exists(file))
        } finally { controller.shutdown() }
    }

    @Test fun aCancelledDownloadNeitherUndoesAFinishedSongNorStopsTheOneStartedAfterIt() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val store = DownloadStore.create(paths)
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        val (finished, restarted) = listOf("one", "two").map { Track(it, it, "Artist", videoUrl = Track.watchUrlOf(it)) }
        try {
            controller.enqueue(finished)
            controller.enqueue(restarted)
            runCurrent()
            store.update(finished.id) { it.copy(status = DownloadStatus.COMPLETED) }
            controller.cancelAll()
            controller.enqueue(restarted)
            runCurrent()
            assertEquals(DownloadStatus.COMPLETED, store.record(finished.id)?.status)
            assertEquals(DownloadStatus.RESOLVING, store.record(restarted.id)?.status)
        } finally { controller.shutdown() }
    }

    @Test fun aSongCancelledTwiceWaitsForItsFirstDownloadToStopBeforeStartingAgain() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val stopped = CompletableDeferred<Unit>()
        var attempts = 0
        val resolver = object : StreamResolver {
            override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
                attempts++
                withContext(NonCancellable) { stopped.await() }
                awaitCancellation()
            }
            override fun refresh(track: Track) = Unit
            override fun invalidate(track: Track) = Unit
        }
        val controller = OfflineDownloadController(backgroundScope, paths, resolver, CatalogRepository(),
            SettingsStore.create(paths), DownloadStore.create(paths), { _, _ -> error("Unexpected transcoding") })
        val song = Track("one", "one", "Artist", videoUrl = Track.watchUrlOf("one"))
        try {
            controller.enqueue(song)
            runCurrent()
            repeat(2) {
                controller.cancelAll()
                controller.retryCancelled()
            }
            runCurrent()
            assertEquals(1, attempts)

            stopped.complete(Unit)
            runCurrent()
            assertEquals(2, attempts)
        } finally { controller.shutdown() }
    }

    @Test fun deletingARunningDownloadRemovesItsFilesOnceItHasStopped() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val store = DownloadStore.create(paths)
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        val song = Track("one", "one", "Artist", videoUrl = Track.watchUrlOf("one"))
        awaitStartupCleanup()
        val partial = Files.write(paths.downloadsDirectory.resolve("one.m4a.part"), byteArrayOf(1))
        try {
            controller.enqueue(song)
            runCurrent()
            store.update(song.id) { it.copy(temporaryPath = partial.toString()) }
            controller.delete(song.id)
            assertTrue(Files.exists(partial))
            assertNull(store.record(song.id))

            controller.enqueue(song)
            runCurrent()
            assertFalse(Files.exists(partial))
            assertEquals(DownloadStatus.RESOLVING, store.record(song.id)?.status)
        } finally { controller.shutdown() }
    }

    @Test fun partialFilesOfADeletedDownloadAreClearedAtTheNextStart() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        fun file(name: String) = Files.write(paths.downloadsDirectory.resolve(name), byteArrayOf(1))
        val kept = file("Artist - Paused [1a].m4a.part")
        val song = file("Artist - Done [2b].m4a")
        val renamed = Track("renamed", "Old title", "Artist", videoUrl = "")
        val moved = file(OfflineFileName.baseName(renamed.copy(title = "New title")) + ".m4a.part")
        listOf("Artist - Gone [3c].m4a.part", "Artist - Gone [3c].m4a.ranges.part", "Artist - Gone [3c].mp3.part").forEach(::file)
        val store = DownloadStore.create(paths)
        store.upsert(DownloadRecord("paused", Track("paused", "Paused", "Artist", videoUrl = ""), DownloadStatus.CANCELLED, temporaryPath = kept.toString()))
        store.upsert(DownloadRecord("renamed", renamed, DownloadStatus.CANCELLED,
            temporaryPath = paths.downloadsDirectory.resolve(OfflineFileName.baseName(renamed) + ".m4a.part").toString()))
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), DownloadStore.create(paths), { _, _ -> error("Unexpected transcoding") })
        try {
            awaitStartupCleanup()
            assertEquals(setOf(kept, song, moved), Files.list(paths.downloadsDirectory).use { it.toList() }.toSet())
        } finally { controller.shutdown() }
    }

    @Test fun partialFilesStayWhenTheDownloadListIsMissingOrUnreadable() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val partial = Files.write(paths.downloadsDirectory.resolve("Artist - Paused [1a].m4a.part"), byteArrayOf(1))
        Files.writeString(paths.downloadsFile, "{ broken")
        repeat(2) {
            val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
                SettingsStore.create(paths), DownloadStore.create(paths), { _, _ -> error("Unexpected transcoding") })
            awaitStartupCleanup()
            controller.shutdown()
            assertTrue(Files.exists(partial))
        }
    }

    @Test fun partialFilesStayAfterANewDownloadReplacesAnUnreadableList() = verifyPartialsOutliveReplacedList("{ broken")

    @Test fun partialFilesStayAfterANewDownloadReplacesAnEmptyList() = verifyPartialsOutliveReplacedList("")

    private fun verifyPartialsOutliveReplacedList(list: String) = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val partial = Files.write(paths.downloadsDirectory.resolve("Artist - Paused [1a].m4a.part"), byteArrayOf(1))
        Files.writeString(paths.downloadsFile, list)
        DownloadStore.create(paths).upsert(DownloadRecord("new", Track("new", "New", videoUrl = ""), DownloadStatus.CANCELLED))
        val replaced = DownloadStore.create(paths)
        assertEquals(listOf("new"), replaced.current.records.map { it.id })
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), replaced, { _, _ -> error("Unexpected transcoding") })
        awaitStartupCleanup()
        controller.shutdown()
        assertTrue(Files.exists(partial))
    }

    @Test fun deletingADownloadThatIsFinishingLeavesNoAudioFile() =
        verifyFinishingDownload(restartBeforeItStops = false) { delete(it) }

    @Test fun aRemovedDownloadThatIsFinishingLeavesTheOneRequestedAfterItAlone() =
        verifyFinishingDownload(restartBeforeItStops = true) { cancelAll(); deleteCancelled() }

    private fun verifyFinishingDownload(restartBeforeItStops: Boolean, remove: OfflineDownloadController.(String) -> Unit) = runBlocking {
        val downloads = SupervisorJob()
        val scope = CoroutineScope(downloads + Dispatchers.Default)
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val store = DownloadStore.create(paths)
        val converted = CompletableDeferred<Unit>()
        val startedAgain = CompletableDeferred<Unit>()
        val finishing = CountDownLatch(1)
        val resolver = object : StreamResolver {
            private var attempts = 0
            override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
                if (++attempts == 1) return ResolvedAudio("https://audio.example.com/one", "AAC", 0L, 1_000L, "", "", "")
                startedAgain.complete(Unit)
                awaitCancellation()
            }
            override fun refresh(track: Track) = Unit
            override fun invalidate(track: Track) = Unit
        }
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(byteArrayOf(1, 2, 3, 4).toResponseBody()).build()
        }.build()
        val controller = OfflineDownloadController(scope, paths, resolver, CatalogRepository(), SettingsStore.create(paths), store, { _, target ->
            Files.write(target, byteArrayOf(5, 6))
            converted.complete(Unit)
            finishing.await()
        }, client)
        val song = Track("one", "one", "Artist", videoUrl = Track.watchUrlOf("one"))
        try {
            withTimeout(20_000) {
                controller.enqueue(song)
                converted.await()
                controller.remove(song.id)
                assertNull(store.record(song.id))
                if (restartBeforeItStops) controller.enqueue(song)
                finishing.countDown()
                controller.enqueue(song)
                startedAgain.await()
            }
            assertEquals(emptyList<String>(), Files.list(paths.downloadsDirectory).use { files -> files.map { it.fileName.toString() }.toList() })
            assertEquals(DownloadStatus.RESOLVING, store.record(song.id)?.status)
        } finally {
            finishing.countDown()
            controller.shutdown()
            downloads.cancelAndJoin()
        }
    }

    @Test fun cancellingStopsSongsStillBeingAddedToTheQueue() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val store = DownloadStore.create(paths)
        val controller = OfflineDownloadController(backgroundScope, paths, PendingResolver(false), CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        fun song(index: Int) = Track("song$index", "Song $index", "Artist", videoUrl = Track.watchUrlOf("song$index"))
        val cancelledAtTheThird = object : AbstractList<Track>() {
            override val size = 50
            override fun get(index: Int): Track {
                if (index == 2) controller.cancelAll()
                return song(index)
            }
        }
        val laterSongs = CompletableDeferred<List<Track>>()
        try {
            controller.enqueueAll(cancelledAtTheThird)
            runCurrent()
            assertEquals(listOf("song1", "song0"), store.current.records.map { it.id })

            controller.enqueueAll(emptyList()) { laterSongs.await() }
            runCurrent()
            controller.cancelAll()
            laterSongs.complete(List(50, ::song))
            runCurrent()
            assertEquals(2, store.current.records.size)
            assertTrue(store.current.records.all { it.status == DownloadStatus.CANCELLED })
        } finally { controller.shutdown() }
    }

    private suspend fun TestScope.awaitStartupCleanup() =
        backgroundScope.coroutineContext.job.children.toList().forEach { if (it !is CompletableJob) it.join() }

    private fun verifyRetry(expired: Boolean) = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val partial = paths.downloadsDirectory.resolve("matched.m4a.part")
        val bytes = byteArrayOf(1, 2, 3, 4)
        Files.write(partial, bytes)
        val track = Track("one", "Song", "Artist", videoUrl = Track.watchUrlOf("one"))
        val store = DownloadStore.create(paths)
        store.upsert(DownloadRecord(track.id, track, DownloadStatus.CANCELLED,
            temporaryPath = partial.toString(), bytesDownloaded = bytes.size.toLong(), streamIdentity = "jiosaavn:one"))
        val resolver = PendingResolver(expired)
        val controller = OfflineDownloadController(backgroundScope, paths, resolver, CatalogRepository(),
            SettingsStore.create(paths), store, { _, _ -> error("Unexpected transcoding") })
        try {
            controller.retry(track.id)
            runCurrent()
            assertEquals(if (expired) 2 else 1, resolver.refreshes)
            assertEquals(0, resolver.failures)
            assertEquals(if (expired) 2 else 1, resolver.attempts)
            assertEquals(DownloadStatus.RESOLVING, store.record(track.id)?.status)
            assertEquals(4L, store.record(track.id)?.bytesDownloaded)
            assertArrayEquals(bytes, Files.readAllBytes(partial))
        } finally { controller.shutdown() }
    }

    private class PendingResolver(private val expireFirst: Boolean) : StreamResolver {
        var refreshes = 0
        var failures = 0
        var attempts = 0
        override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
            if (++attempts == 1 && expireFirst) throw StreamSourceExpiredException()
            return CompletableDeferred<ResolvedAudio>().await()
        }
        override fun refresh(track: Track) { refreshes++ }
        override fun invalidate(track: Track) { failures++ }
    }
}
