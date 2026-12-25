package com.luc4n3x.levyra.player.queue

import com.luc4n3x.levyra.domain.AiMusicClassifier
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.domain.ContentFilterRules
import com.luc4n3x.levyra.domain.RecommendationFeedback
import com.luc4n3x.levyra.domain.RecommendationFeedbackKind
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.contentTrackKeys
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSpaceEngineTest {

    @Test
    fun restoreLoadsTheActiveSpace() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("gym", listOf(track("g1"), track("g2")), currentIndex = 1, positionMs = 42_000L))
        storage.activeId = "gym"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())

        val restored = engine.restore(emptyList(), -1, 0L)

        assertEquals("gym", restored.spaceId)
        assertEquals(listOf("g1", "g2"), restored.tracks.map { it.id })
        assertEquals(1, restored.currentIndex)
        assertEquals(42_000L, restored.positionMs)
    }

    @Test
    fun metadataUpdateAddsGenreAndNeverErasesIt() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("gym", listOf(track("g1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "gym"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertEquals("Jazz", engine.updateTrackMetadata(track("g1").copy(genre = "Jazz")).tracks.single().genre)
        assertEquals("Jazz", engine.updateTrackMetadata(track("g1")).tracks.single().genre)
    }

    @Test
    fun restorePreservesExactShuffleTraversalAndCursor() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        val savedOrder = listOf(2, 0, 3, 1)
        storage.put(
            persisted("shuffle", listOf(track("1"), track("2"), track("3"), track("4")), 3, 18_000L)
                .copy(
                    shuffleEnabled = true,
                    shuffleOrder = savedOrder,
                    shuffleCursor = 2,
                    repeatMode = RepeatMode.All
                )
        )
        storage.activeId = "shuffle"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())

        val restored = engine.restore(emptyList(), -1, 0L)

        assertTrue(restored.shuffleEnabled)
        assertEquals(savedOrder, restored.shuffleOrder)
        assertEquals(2, restored.shuffleCursor)
        assertEquals(3, restored.currentIndex)
        assertEquals(18_000L, restored.positionMs)
        assertEquals(RepeatMode.All, restored.repeatMode)
    }

    @Test
    fun restoreOfAnEmptyActiveSpaceDoesNotInheritFallbackQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("drive", emptyList(), currentIndex = -1, positionMs = 0L))
        storage.activeId = "drive"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())

        val restored = engine.restore(listOf(track("last")), 0, 12_000L)

        assertEquals("drive", restored.spaceId)
        assertTrue(restored.tracks.isEmpty())
        assertEquals(-1, restored.currentIndex)
        assertEquals(0L, restored.positionMs)
    }

    @Test
    fun nextWhereFollowsShuffleOrderAndGivesWayToANewSelection() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(
            persisted("shuffle", listOf(track("1"), track("2"), track("3"), track("4")), currentIndex = 2, positionMs = 0L)
                .copy(shuffleEnabled = true, shuffleOrder = listOf(2, 0, 3, 1), shuffleCursor = 0)
        )
        storage.activeId = "shuffle"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertNull(engine.nextWhere { false })
        assertEquals(2, engine.state.value.currentIndex)
        assertNull(engine.nextWhere { engine.select(0); true })
        assertEquals(0, engine.state.value.currentIndex)
        assertEquals("2", engine.nextWhere { it.id == "2" }?.id)
        assertEquals(1, engine.state.value.currentIndex)
        assertNull(engine.nextWhere { true })
    }

    @Test
    fun nextWhereSelectsTheUpcomingCopyOfARepeatedTrack() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a"), track("b"), track("a"), track("c")), currentIndex = 1, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertEquals("a", engine.nextWhere { it.id != "b" }?.id)
        assertEquals(2, engine.state.value.currentIndex)
    }

    @Test
    fun nextWhereDropsAWrappedTrackWhenRepeatIsTurnedOff() = runBlocking {
        val engine = filterEngine(3, ContentFilterRules.Inactive, startIndex = 2)
        engine.setRepeatMode(RepeatMode.All)

        assertNull(engine.nextWhere { engine.setRepeatMode(RepeatMode.Off); true })
        assertEquals(2, engine.state.value.currentIndex)
    }

    @Test
    fun nextWherePassesATrackBlockedDuringTheSearch() = runBlocking {
        val engine = filterEngine(3, ContentFilterRules.Inactive)

        assertEquals("3", engine.nextWhere { engine.setContentFilter(blockRules("2")); true }?.id)
        assertEquals(2, engine.state.value.currentIndex)
    }

    @Test
    fun nextWhereCountsTheFilteredTracksItPasses() = runBlocking {
        val engine = filterEngine(5, blockRules("2", "4"))

        assertEquals("5", engine.nextWhere { it.id == "5" }?.id)
        assertEquals(2L, engine.contentFilterSkips.value)
    }

    @Test
    fun switchPersistsOutgoingPositionAndRestoresTarget() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1"), track("a2"), track("a3")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("b1"), track("b2")), currentIndex = 1, positionMs = 73_000L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)
        engine.select(2)
        val generationBefore = engine.state.value.generation

        val switched = engine.switchSpace("b", outgoingPositionMs = 95_500L)

        assertNotNull(switched)
        assertEquals("b", engine.state.value.spaceId)
        assertEquals("b2", engine.state.value.currentTrack?.id)
        assertEquals(73_000L, engine.state.value.positionMs)
        assertTrue(engine.state.value.generation > generationBefore)
        assertEquals("b", storage.activeId)
        val savedA = storage.saved.getValue("a")
        assertEquals(2, savedA.currentIndex)
        assertEquals(95_500L, savedA.positionMs)
        assertEquals(listOf("a1", "a2", "a3"), savedA.tracks.map { it.id })

        engine.switchSpace("a")

        assertEquals("a3", engine.state.value.currentTrack?.id)
        assertEquals(95_500L, engine.state.value.positionMs)
        assertEquals(73_000L, storage.saved.getValue("b").positionMs)
    }

    @Test
    fun switchingToTheActiveSpaceIsANoOp() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)
        val saves = storage.saveCount

        val result = engine.switchSpace("a", outgoingPositionMs = 10_000L)

        assertEquals("a", result?.spaceId)
        assertEquals(saves, storage.saveCount)
    }

    @Test
    fun switchToAMissingSpaceKeepsTheCurrentQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertNull(engine.switchSpace("ghost"))
        assertEquals("a", engine.state.value.spaceId)
        assertEquals("a", storage.activeId)
    }

    @Test
    fun switchIsRefusedDuringTransientPlayback() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("b1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        val preserved = engine.restore(emptyList(), -1, 0L)
        engine.beginTransientPlayback(preserved, listOf(track("live")), 0)

        assertNull(engine.switchSpace("b"))
        assertEquals("a", storage.activeId)
    }

    @Test
    fun transientPreservedSnapshotKeepsTheDurableQueueOnlyWhileTransient() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1"), track("a2")), currentIndex = 1, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        val preserved = engine.restore(emptyList(), -1, 0L)
        assertNull(engine.transientPreservedSnapshot)

        engine.beginTransientPlayback(preserved, listOf(track("live")), 0)
        engine.replaceTransient(listOf(track("live2")), 0)
        assertEquals(listOf("a1", "a2"), engine.transientPreservedSnapshot?.tracks?.map { it.id })

        engine.endTransientPlayback(engine.transientPreservedSnapshot!!)
        assertNull(engine.transientPreservedSnapshot)
        assertEquals(listOf("a1", "a2"), engine.state.value.tracks.map { it.id })

        engine.beginTransientPlayback(engine.state.value, listOf(track("live")), 0)
        engine.restore(emptyList(), -1, 0L)
        assertNull(engine.transientPreservedSnapshot)
    }

    @Test
    fun mutationsDuringASwitchAreSavedToTheOutgoingSpace() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val storage = FakeQueueSpaceStorage(loadGate = gate)
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("b1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        storage.loadGateEnabled = false
        engine.restore(emptyList(), -1, 0L)
        storage.loadGateEnabled = true

        val switch = async(Dispatchers.Default) { engine.switchSpace("b") }
        while (!storage.loadWaiting) yield()
        engine.addLast(track("a2"))
        gate.complete(Unit)
        switch.await()

        assertEquals("b", engine.state.value.spaceId)
        assertEquals(listOf("b1"), engine.state.value.tracks.map { it.id })
        assertEquals(listOf("a1", "a2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun concurrentSwitchesSettleOnAConsistentActiveSpace() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        listOf("a", "b", "c").forEach { id ->
            storage.put(persisted(id, listOf(track("${id}1"), track("${id}2")), currentIndex = 0, positionMs = 0L))
        }
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        repeat(20) { round ->
            listOf("b", "c", "a").map { id ->
                async(Dispatchers.Default) { engine.switchSpace(id, outgoingPositionMs = round * 1_000L) }
            }.awaitAll()
            val active = engine.state.value
            assertEquals(storage.activeId, active.spaceId)
            assertTrue(active.tracks.all { it.id.startsWith(active.spaceId) })
        }
        listOf("a", "b", "c").forEach { id ->
            assertTrue(storage.saved.getValue(id).tracks.all { it.id.startsWith(id) })
        }
    }

    @Test
    fun staleDeferredPositionIsNotWrittenIntoTheNewSpace() = runBlocking {
        val dispatcher = ManualDispatcher()
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("b1")), currentIndex = 0, positionMs = 9_000L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, dispatcher)
        engine.restore(emptyList(), -1, 0L)
        engine.updatePosition(61_000L)

        engine.switchSpace("b")
        dispatcher.runAll()

        assertTrue(storage.positionUpdates.none { it.first == "b" })
        assertEquals(9_000L, engine.state.value.positionMs)
        assertEquals(9_000L, storage.saved.getValue("b").positionMs)
    }

    @Test
    fun activeSpaceCannotBeDeletedButOthersCan() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("b1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertFalse(engine.deleteSpace("a"))
        assertTrue(engine.deleteSpace("b"))
        assertFalse(storage.saved.containsKey("b"))
        assertTrue(storage.saved.containsKey("a"))
    }

    @Test
    fun appendToInactiveSpaceDeduplicatesAndSelectsFirstTrackOfEmptySpace() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("empty", emptyList(), currentIndex = -1, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertTrue(engine.appendToSpace("empty", listOf(track("x"), track("y"), track("x"))))
        assertTrue(engine.appendToSpace("empty", listOf(track("y"), track("z"))))

        val saved = storage.saved.getValue("empty")
        assertEquals(listOf("x", "y", "z"), saved.tracks.map { it.id })
        assertEquals(0, saved.currentIndex)
        assertEquals(listOf("a1"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun appendToTheActiveSpaceUsesTheLiveQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertTrue(engine.appendToSpace("a", listOf(track("a2"))))

        assertEquals(listOf("a1", "a2"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun clearingTheActiveSpacePersistsAnEmptyQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1"), track("a2")), currentIndex = 1, positionMs = 5_000L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertTrue(engine.clearSpace("a"))

        assertTrue(engine.state.value.tracks.isEmpty())
        assertEquals(-1, engine.state.value.currentIndex)
        assertEquals("a", engine.state.value.spaceId)
        assertTrue(storage.saved.getValue("a").tracks.isEmpty())
    }

    @Test
    fun createdSpaceIsSeededWithoutActivation() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        val created = engine.createSpace("Gym", listOf(track("g1"), track("g1"), track("g2")))

        assertNotNull(created)
        assertEquals("a", storage.activeId)
        assertEquals(listOf("g1", "g2"), storage.saved.getValue(created!!.id).tracks.map { it.id })
        assertEquals("a", engine.state.value.spaceId)
    }

    @Test
    fun duplicatingTheActiveSpaceCapturesItsLatestState() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)
        engine.addLast(track("a2"))

        val copy = engine.duplicateSpace("a", "Copy")

        assertNotNull(copy)
        assertEquals(listOf("a1", "a2"), storage.saved.getValue(copy!!.id).tracks.map { it.id })
    }

    @Test
    fun appendKeepsShuffleOrderCompleteForNewTracks() {
        val existing = persisted("s", listOf(track("1"), track("2")), currentIndex = 1, positionMs = 3_000L)
            .copy(shuffleEnabled = true, shuffleOrder = listOf(1, 0))
        val next = existing.tracks + track("3")

        val updated = queueSpaceAfterAppend(existing, next, now = 99L)

        assertEquals(listOf(1, 0, 2), updated.shuffleOrder)
        assertEquals(1, updated.currentIndex)
        assertEquals(3_000L, updated.positionMs)
        assertEquals(existing.generation + 1L, updated.generation)
    }

    @Test
    fun summaryValuesCountTracksAndCollectDistinctArtwork() {
        val tracks = listOf(
            track("1").copy(durationMs = 1_000L, thumbnailUrl = "a"),
            track("2").copy(durationMs = 2_000L, thumbnailUrl = "a"),
            track("3").copy(durationMs = -5L, thumbnailUrl = "", largeThumbnailUrl = "b")
        )

        val summary = queueSpaceSummaryValues(tracks, updatedAt = 7L)

        assertEquals(3, summary.trackCount)
        assertEquals(3_000L, summary.durationMs)
        assertEquals("a\nb", summary.artworkUrls)
    }

    @Test
    fun spaceNamesAreTrimmedAndBounded() {
        assertEquals("Late night drive", normalizeQueueSpaceName("  Late   night\tdrive "))
        assertEquals(48, normalizeQueueSpaceName("x".repeat(80)).length)
    }

    @Test
    fun queueSpacePlaylistReadKeepsOrderWithoutChangingTheActiveSpace() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("active", listOf(track("a1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("saved", listOf(track("s2"), track("s1")), currentIndex = 1, positionMs = 0L))
        storage.activeId = "active"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        val tracks = engine.tracksForSpace("saved")

        assertEquals(listOf("s2", "s1"), tracks?.map { it.id })
        assertEquals("active", engine.state.value.spaceId)
        assertEquals(listOf("s2", "s1"), storage.saved.getValue("saved").tracks.map { it.id })
    }

    @Test
    fun referencedRemovalBeforeCurrentKeepsTheSameTrackAndRebasesIndex() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2"), track("3"), track("4")), 2, 8_000L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        val restored = engine.restore(emptyList(), -1, 0L)

        val updated = engine.remove("a", restored.tracks.first())

        assertNotNull(updated)
        assertEquals(listOf("2", "3", "4"), updated!!.tracks.map { it.id })
        assertEquals(1, updated.currentIndex)
        assertEquals("3", updated.currentTrack?.id)
        assertEquals(8_000L, updated.positionMs)
    }

    @Test
    fun referencedRemovalRejectsTheCurrentTrack() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2"), track("3")), 1, 6_000L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        val restored = engine.restore(emptyList(), -1, 0L)

        val result = engine.remove("a", restored.tracks[1])

        assertNull(result)
        assertEquals(listOf("1", "2", "3"), engine.state.value.tracks.map { it.id })
        assertEquals("2", engine.state.value.currentTrack?.id)
    }

    @Test
    fun referencedRemovalAfterCurrentKeepsCurrentIndex() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2"), track("3")), 1, 6_000L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        val restored = engine.restore(emptyList(), -1, 0L)

        val updated = engine.remove("a", restored.tracks.last())

        assertNotNull(updated)
        assertEquals(listOf("1", "2"), updated!!.tracks.map { it.id })
        assertEquals(1, updated.currentIndex)
        assertEquals("2", updated.currentTrack?.id)
        assertEquals(6_000L, updated.positionMs)
    }

    @Test
    fun failedRestoreDoesNotOverwriteTheSavedQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        val spaceId = PlaybackQueueSnapshot().spaceId
        storage.put(persisted(spaceId, listOf(track("1"), track("2")), currentIndex = 1, positionMs = 9_000L))
        storage.activeId = spaceId
        storage.loadFails = true
        val dispatcher = ManualDispatcher()
        val engine = PersistentQueueEngine(storage, dispatcher)

        engine.restore(listOf(track("fallback")), 0, 0L)
        dispatcher.runAll()
        engine.flush()

        assertEquals(listOf("1", "2"), storage.saved.getValue(spaceId).tracks.map { it.id })

        storage.loadFails = false
        assertEquals(listOf("1", "2"), engine.restore(emptyList(), -1, 0L).tracks.map { it.id })
    }

    @Test
    fun queueBuiltAfterAFailedRestoreIsSaved() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        engine.replace(listOf(track("new")), 0)
        engine.flush()

        assertEquals(listOf("new"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun radioAdditionsAfterAFailedRestoreKeepTheSavedQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 1, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val dispatcher = ManualDispatcher()
        val engine = PersistentQueueEngine(storage, dispatcher)
        engine.restore(listOf(track("fallback")), 0, 0L)

        assertEquals(listOf("fallback", "radio"), engine.appendRadioTracks(listOf(track("radio"))).tracks.map { it.id })
        dispatcher.runAll()
        engine.flush()

        assertEquals(listOf("1", "2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun spaceReadAfterAFailedRestoreSavesItsChanges() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("2")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(listOf(track("1")), 0, 0L)
        storage.loadFails = false

        engine.switchSpace("b")
        engine.switchSpace("a")
        val saves = storage.saveCount
        engine.flush()

        assertEquals(saves + 1, storage.saveCount)
    }

    @Test
    fun switchingAwayFromAnUnreadSpaceKeepsItsSavedTracks() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val storage = FakeQueueSpaceStorage(loadGate = gate)
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("3")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        storage.loadGateEnabled = false
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(listOf(track("fallback")), 0, 0L)
        storage.loadFails = false
        storage.loadGateEnabled = true

        val switch = async(Dispatchers.Default) { engine.switchSpace("b") }
        while (!storage.loadWaiting) yield()
        engine.updatePosition(5_000L)
        gate.complete(Unit)
        switch.await()

        assertEquals("b", engine.state.value.spaceId)
        assertEquals(listOf("1", "2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun radioAddedDuringASwitchDoesNotUnprotectTheOutgoingFallback() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val storage = FakeQueueSpaceStorage(loadGate = gate)
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("3")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        storage.loadGateEnabled = false
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(listOf(track("fallback")), 0, 0L)
        storage.loadFails = false
        storage.loadGateEnabled = true

        val switch = async(Dispatchers.Default) { engine.switchSpace("b") }
        while (!storage.loadWaiting) yield()
        engine.appendRadioTracks(listOf(track("radio")))
        gate.complete(Unit)
        switch.await()

        assertEquals(listOf("1", "2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun saveFinishingAfterAFailedRestoreKeepsTheNewProtection() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)
        val gate = CompletableDeferred<Unit>()
        storage.saveGate = gate

        val pending = async(Dispatchers.Default) { engine.flush() }
        while (!storage.saveWaiting) yield()
        storage.loadFails = true
        engine.restore(listOf(track("fallback")), 0, 0L)
        storage.saveGate = null
        gate.complete(Unit)
        pending.await()
        engine.flush()

        assertEquals(listOf("1", "2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun snapshotOlderThanTheFailedRestoreIsNotSavedOverTheUnreadQueue() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val dispatcher = ManualDispatcher()
        val engine = PersistentQueueEngine(storage, dispatcher)
        val older = engine.restore(emptyList(), -1, 0L)
        storage.put(persisted("a", listOf(track("9")), currentIndex = 0, positionMs = 0L))
        storage.loadFails = true
        engine.restore(listOf(track("fallback")), 0, 0L)

        engine.beginTransientPlayback(older, listOf(track("radio")), 0)
        dispatcher.runAll()

        assertEquals(listOf("9"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun resolvedFallbackTrackKeepsTheUnreadQueueProtected() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(listOf(track("fallback")), 0, 0L)

        engine.updateTrackAt(0, track("fallback").copy(videoUrl = "https://www.youtube.com/watch?v=abcdefghijk"))
        engine.flush()

        assertEquals(listOf("1", "2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun fallbackCapturedBeforeEnrichmentStaysProtected() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val dispatcher = ManualDispatcher()
        val engine = PersistentQueueEngine(storage, dispatcher)
        val captured = engine.restore(listOf(track("fallback")), 0, 0L)
        engine.updateTrackAt(0, track("fallback").copy(videoUrl = "https://www.youtube.com/watch?v=abcdefghijk"))

        engine.beginTransientPlayback(captured, listOf(track("radio")), 0)
        dispatcher.runAll()

        assertEquals(listOf("1", "2"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun removingAnotherTrackKeepsTheCurrentDuplicateOccurrence() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(
            persisted("a", listOf(track("a"), track("a"), track("b"), track("c")), 1, 0L)
                .copy(shuffleEnabled = true, shuffleOrder = listOf(0, 1, 2, 3), shuffleCursor = 1)
        )
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        engine.removeIndices(listOf(2))

        assertEquals(1, engine.state.value.currentIndex)
        assertEquals("c", engine.next()?.id)
    }

    @Test
    fun appendingKeepsWhichDuplicateWasAlreadyPlayed() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(
            persisted("a", listOf(track("a"), track("a"), track("b")), 2, 0L)
                .copy(shuffleEnabled = true, shuffleOrder = listOf(1, 2, 0), shuffleCursor = 1)
        )
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        engine.addLast(track("c"))
        engine.remove(1)

        assertEquals(setOf("a", "c"), engine.upcoming(10).map { it.id }.toSet())
    }

    @Test
    fun nextIfLeavesTheQueueAloneWhenTheGuardRejects() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), 0, 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        assertEquals(null, engine.nextIf({ false }))
        assertEquals(0, engine.state.value.currentIndex)
        assertEquals("2", engine.nextIf({ true })?.id)
    }

    @Test
    fun removingAPlayedDuplicateKeepsTheUpcomingCopy() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(
            persisted("a", listOf(track("a"), track("a"), track("b")), 2, 0L)
                .copy(shuffleEnabled = true, shuffleOrder = listOf(0, 2, 1), shuffleCursor = 1)
        )
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        engine.remove(0)

        assertEquals("a", engine.next()?.id)
    }

    @Test
    fun removalDuringASwitchIsSavedAfterRadioRefreshesTheProtection() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("3")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(listOf(track("x")), 0, 0L)
        storage.loadFails = false
        engine.addLast(track("y"))
        val gate = CompletableDeferred<Unit>()
        storage.saveGate = gate

        val switch = async(Dispatchers.Default) { engine.switchSpace("b") }
        while (!storage.saveWaiting) yield()
        engine.remove(1)
        engine.appendRadioTracks(listOf(track("r")))
        storage.saveGate = null
        gate.complete(Unit)
        switch.await()

        assertEquals(listOf("x", "r"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun removalAfterASavedChangeIsSavedToo() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("1"), track("2")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        storage.loadFails = true
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(listOf(track("x")), 0, 0L)

        engine.addLast(track("y"))
        engine.flush()
        engine.remove(1)
        engine.flush()

        assertEquals(listOf("x"), storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun shuffleDoesNotReplayTracksAfterTheQueueChanges() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(
            persisted("a", (1..6).map { track(it.toString()) }, 5, 0L)
                .copy(shuffleEnabled = true, shuffleOrder = listOf(2, 0, 5, 1, 4, 3), shuffleCursor = 2)
        )
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)

        engine.addLast(track("7"))
        assertEquals(setOf("2", "5", "4", "7"), engine.upcoming(10).map { it.id }.toSet())
        assertEquals(listOf("2", "5", "4"), engine.upcoming(10).map { it.id }.filter { it != "7" })

        engine.remove(1)
        assertEquals(setOf("5", "4", "7"), engine.upcoming(10).map { it.id }.toSet())

        engine.playNext(track("8"))
        assertEquals("8", engine.upcoming(1).single().id)
        assertEquals(setOf("8", "5", "4", "7"), engine.upcoming(10).map { it.id }.toSet())

        val current = engine.state.value
        engine.remove(current.currentIndex)
        val after = engine.state.value
        assertEquals(after.tracks.indices.toSet(), after.shuffleOrder.toSet())
        assertEquals(after.tracks.size, after.shuffleOrder.size)
        assertFalse(engine.upcoming(10).map { it.id }.contains("3"))
    }

    @Test
    fun referencedRemovalWithShuffleKeepsTraversalCompleteAndPersists() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(
            persisted("a", listOf(track("1"), track("2"), track("3"), track("4")), 1, 4_000L)
                .copy(
                    shuffleEnabled = true,
                    shuffleOrder = listOf(1, 3, 0, 2),
                    shuffleCursor = 0,
                    history = listOf(0, 3)
                )
        )
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        val restored = engine.restore(emptyList(), -1, 0L)

        val updated = engine.remove("a", restored.tracks.last())
        engine.flush()

        assertNotNull(updated)
        assertEquals("2", updated!!.currentTrack?.id)
        assertEquals(updated.tracks.indices.toSet(), updated.shuffleOrder.toSet())
        assertEquals(updated.tracks.size, updated.shuffleOrder.size)
        assertEquals(updated.tracks.map { it.id }, storage.saved.getValue("a").tracks.map { it.id })
    }

    @Test
    fun referencedRemovalTargetsTheSameTrackAfterTheQueueChanges() = runBlocking {
        val engine = restoredEngine("a", listOf(track("1"), track("2"), track("3")))
        val gestureSnapshot = engine.state.value
        engine.addLast(track("4"))

        val result = engine.remove("a", gestureSnapshot.tracks[1])

        assertNotNull(result)
        assertEquals(listOf("1", "3", "4"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun referencedRemovalSurvivesMetadataOnlyUpdates() = runBlocking {
        val engine = restoredEngine("a", listOf(track("1"), track("2"), track("3")))
        val gestureTrack = engine.state.value.tracks[1]
        engine.updateTrackAt(1, gestureTrack.copy(title = "Updated title"))

        val result = engine.remove("a", gestureTrack)

        assertNotNull(result)
        assertEquals(listOf("1", "3"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun referencedRemovalRejectsAnAmbiguousIdentity() = runBlocking {
        val duplicate = track("2")
        val engine = restoredEngine("a", listOf(track("1"), duplicate, duplicate))

        val result = engine.remove("a", duplicate)

        assertNull(result)
        assertEquals(listOf("1", "2", "2"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun removedAutomaticTrackIsNotReinsertedByRadioInTheSameSpace() = runBlocking {
        val engine = restoredEngine("a", listOf(track("seed")))
        engine.appendRadioTracks(listOf(track("r1"), track("r2")))
        val removedIndex = engine.state.value.tracks.indexOfFirst { it.id == "r1" }

        engine.remove(removedIndex)
        engine.appendRadioTracks(listOf(track("r1"), track("r3")))

        assertEquals(listOf("seed", "r2", "r3"), engine.state.value.tracks.map { it.id })
        assertTrue(engine.rejectedAutomaticKeys().isNotEmpty())
    }

    @Test
    fun mixedRadioInsertKeepsManualPlayNextTracksAheadOfTheRadio() = runBlocking {
        val engine = restoredEngine("a", listOf(track("seed"), track("later")))
        engine.playNext(track("manual"))
        val snapshot = engine.state.value
        val mixed = com.luc4n3x.levyra.domain.RadioMixer.mix(
            candidates = listOf(track("manual"), track("r1"), track("r2")),
            seed = snapshot.currentTrack!!,
            queued = snapshot.tracks,
            recentContext = radioMixContext(snapshot, insertAfterCurrent = true),
            limit = 5
        )

        engine.insertRadioTracksAfterCurrent(mixed)

        assertEquals(listOf("seed", "manual", "r1", "r2", "later"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun removingAManualTrackDoesNotCreateATombstone() = runBlocking {
        val engine = restoredEngine("a", listOf(track("seed")))
        engine.addLast(track("m1"))

        engine.remove(1)
        engine.appendRadioTracks(listOf(track("m1")))

        assertEquals(listOf("seed", "m1"), engine.state.value.tracks.map { it.id })
        assertTrue(engine.rejectedAutomaticKeys().isEmpty())
    }

    @Test
    fun explicitAddClearsTheTombstoneAndIsAccepted() = runBlocking {
        val engine = restoredEngine("a", listOf(track("seed")))
        engine.appendRadioTracks(listOf(track("r1")))
        engine.remove(1)

        engine.playNext(track("r1"))

        assertEquals(listOf("seed", "r1"), engine.state.value.tracks.map { it.id })
        assertTrue(engine.rejectedAutomaticKeys().isEmpty())
    }

    @Test
    fun undoRestoresAutomaticProvenanceWithoutTombstone() = runBlocking {
        val engine = restoredEngine("a", listOf(track("seed")))
        engine.appendRadioTracks(listOf(track("r1")))
        engine.remove(1)

        engine.undoRemove()

        assertTrue(engine.rejectedAutomaticKeys().isEmpty())
        engine.remove(1)
        assertTrue(engine.rejectedAutomaticKeys().isNotEmpty())
    }

    @Test
    fun tombstoneMatchesAlternateUploadsOfTheSameSong() = runBlocking {
        val engine = restoredEngine("a", listOf(track("seed")))
        engine.appendRadioTracks(listOf(track("r1")))
        engine.remove(1)

        engine.appendRadioTracks(listOf(track("r1-alt").copy(title = "Title r1")))

        assertEquals(listOf("seed"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun tombstonesAreScopedPerSpaceAndClearedWithTheSession() = runBlocking {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted("a", listOf(track("seed")), currentIndex = 0, positionMs = 0L))
        storage.put(persisted("b", listOf(track("seed")), currentIndex = 0, positionMs = 0L))
        storage.activeId = "a"
        val engine = PersistentQueueEngine(storage, ManualDispatcher())
        engine.restore(emptyList(), -1, 0L)
        engine.appendRadioTracks(listOf(track("r1")))
        engine.remove(1)

        engine.switchSpace("b")
        engine.appendRadioTracks(listOf(track("r1")))
        assertEquals(listOf("seed", "r1"), engine.state.value.tracks.map { it.id })

        engine.switchSpace("a")
        assertTrue(engine.rejectedAutomaticKeys().isNotEmpty())
        engine.clear()
        assertTrue(engine.rejectedAutomaticKeys().isEmpty())
    }

    @Test
    fun tombstoneMemoryIsBounded() {
        val tombstones = AutoQueueTombstones(maxKeysPerSpace = 4, maxSpaces = 2)
        val tracks = (1..10).map { track("t$it") }
        tombstones.markAutomatic("a", tracks)
        assertFalse(tombstones.isAutomatic("a", tracks.first()))
        assertTrue(tombstones.isAutomatic("a", tracks.last()))
        tombstones.recordRemoval("a", tracks.takeLast(2))
        assertTrue(tombstones.rejectedKeys("a").size <= 4)

        tombstones.markAutomatic("b", tracks.take(1))
        tombstones.markAutomatic("c", tracks.take(1))
        assertFalse(tombstones.isAutomatic("a", tracks[7]))
    }

    @Test
    fun consecutivePlayNextCallsRemainFifo() = runBlocking {
        val engine = restoredEngine("a", listOf(track("current"), track("normal-1"), track("normal-2")))

        engine.playNext(track("a"))
        engine.playNext(track("b"))
        engine.playNext(listOf(track("c"), track("d")))

        assertEquals(
            listOf("current", "a", "b", "c", "d", "normal-1", "normal-2"),
            engine.state.value.tracks.map { it.id }
        )
    }

    @Test
    fun advancingConsumesOnlyThePlayedPendingItem() = runBlocking {
        val engine = restoredEngine("a", listOf(track("current"), track("normal")))
        engine.playNext(listOf(track("a"), track("b")))

        assertEquals("a", engine.next()?.id)
        engine.playNext(track("c"))

        assertEquals(listOf("current", "a", "b", "c", "normal"), engine.state.value.tracks.map { it.id })
        assertEquals(listOf("b", "c", "normal"), engine.upcoming(3).map { it.id })
    }

    @Test
    fun removingPendingItemsRebasesTheRemainingIntent() = runBlocking {
        val engine = restoredEngine("a", listOf(track("current"), track("normal")))
        engine.playNext(listOf(track("a"), track("b"), track("c")))

        engine.remove(2)
        engine.playNext(track("d"))

        assertEquals(listOf("current", "a", "c", "d", "normal"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun directSelectionInvalidatesThePreviousPendingRegion() = runBlocking {
        val engine = restoredEngine("a", listOf(track("current"), track("normal-1"), track("normal-2")))
        engine.playNext(listOf(track("a"), track("b")))

        engine.select(3)
        engine.playNext(track("c"))

        assertEquals(
            listOf("current", "a", "b", "normal-1", "c", "normal-2"),
            engine.state.value.tracks.map { it.id }
        )
    }

    @Test
    fun restoringASnapshotDoesNotRestoreTransientPlayNextIntent() = runBlocking {
        val engine = restoredEngine("a", listOf(track("current"), track("normal")))
        val queued = engine.playNext(listOf(track("a"), track("b")))

        engine.restoreSnapshot(queued)
        engine.playNext(track("c"))

        assertEquals(listOf("current", "c", "a", "b", "normal"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun shuffleTraversalKeepsThePendingRegionFifoAndComplete() = runBlocking {
        val engine = restoredEngine("a", listOf(track("current"), track("normal-1"), track("normal-2")))
        engine.setShuffle(true)

        engine.playNext(listOf(track("a"), track("b")))
        val updated = engine.playNext(track("c"))

        assertEquals(listOf("a", "b", "c"), engine.upcoming(3).map { it.id })
        assertEquals(updated.tracks.indices.toSet(), updated.shuffleOrder.toSet())
        assertEquals(updated.tracks.size, updated.shuffleOrder.size)
    }

    @Test
    fun anEmptyQueueTreatsTheFirstBatchItemAsTheNewAnchor() = runBlocking {
        val engine = restoredEngine("a", emptyList())

        engine.playNext(listOf(track("a"), track("b")))
        engine.playNext(track("c"))

        assertEquals(listOf("a", "b", "c"), engine.state.value.tracks.map { it.id })
        assertEquals("a", engine.state.value.currentTrack?.id)
    }

    private suspend fun restoredEngine(spaceId: String, tracks: List<Track>): PersistentQueueEngine {
        val storage = FakeQueueSpaceStorage()
        storage.put(persisted(spaceId, tracks, currentIndex = 0, positionMs = 0L))
        storage.activeId = spaceId
        return PersistentQueueEngine(storage, ManualDispatcher()).also { it.restore(emptyList(), -1, 0L) }
    }

    @Test
    fun nextSkipsConsecutiveDislikedTracks() {
        val engine = dislikeEngine(5, disliked = setOf("2", "3"))

        assertEquals("4", engine.next()?.id)
        assertEquals(3, engine.state.value.currentIndex)
    }

    @Test
    fun nextStopsAtTheEndWhenEveryRemainingTrackIsDisliked() {
        val engine = dislikeEngine(4, disliked = setOf("2", "3", "4"))

        assertNull(engine.next())
        assertEquals(0, engine.state.value.currentIndex)
    }

    @Test
    fun repeatAllWrapsPastDislikedTracksWithoutLooping() {
        val engine = dislikeEngine(4, disliked = setOf("1", "4"), startIndex = 2)
        engine.setRepeatMode(RepeatMode.All)

        assertEquals("2", engine.next()?.id)
        assertEquals("3", engine.next()?.id)
    }

    @Test
    fun fullyDislikedQueueYieldsNoNextTrackEvenWithRepeatAll() {
        val engine = dislikeEngine(3, disliked = setOf("1", "2", "3"))
        engine.setRepeatMode(RepeatMode.All)

        assertNull(engine.next())
        assertNull(engine.next(respectRepeatOne = false))
        assertTrue(engine.upcoming(10).isEmpty())
        assertNull(engine.firstPlayableIndex())
    }

    @Test
    fun repeatOneAdvancesAwayFromADislikedCurrentTrack() {
        val engine = dislikeEngine(3, disliked = setOf("1"))
        engine.setRepeatMode(RepeatMode.One)

        assertEquals("2", engine.next()?.id)
        assertEquals("2", engine.next()?.id)
    }

    @Test
    fun upcomingHidesDislikedTracksWithoutRemovingThemFromTheQueue() {
        val engine = dislikeEngine(6, disliked = setOf("2", "4"))

        assertEquals(listOf("3", "5"), engine.upcoming(2).map { it.id })
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), engine.state.value.tracks.map { it.id })
    }

    @Test
    fun shuffleNeverLandsOnDislikedTracks() {
        val engine = dislikeEngine(8, disliked = setOf("3", "5", "6"))
        engine.setRepeatMode(RepeatMode.All)
        engine.setShuffle(true)

        val visited = (1..12).mapNotNull { engine.next()?.id }

        assertEquals(12, visited.size)
        assertTrue(visited.none { it in setOf("3", "5", "6") })
    }

    @Test
    fun previousSkipsDislikedTracks() {
        val engine = dislikeEngine(4, disliked = setOf("2", "3"), startIndex = 3)

        assertEquals("1", engine.previous()?.id)
    }

    @Test
    fun removingADislikeRestoresTheTrack() {
        val engine = dislikeEngine(3, disliked = setOf("2"))
        engine.setRecommendationFeedback(RecommendationFeedback.Empty)

        assertEquals("2", engine.next()?.id)
    }

    @Test
    fun explicitSelectionStillPlaysADislikedTrack() {
        val engine = dislikeEngine(3, disliked = setOf("2"))

        assertEquals("2", engine.select(1)?.id)
        assertEquals("3", engine.next()?.id)
    }

    @Test
    fun serviceSeedDoesNotOverrideFeedbackPublishedByTheApp() {
        val engine = dislikeEngine(3, disliked = setOf("2"))
        engine.seedRecommendationFeedback(RecommendationFeedback.Empty)

        assertEquals("3", engine.next()?.id)
    }

    @Test
    fun inactiveContentFilterKeepsQueueBehaviorUnchanged() {
        val engine = filterEngine(4, ContentFilterRules.Inactive)

        assertEquals(listOf("2", "3", "4"), engine.upcoming(10).map { it.id })
        assertEquals("2", engine.next()?.id)
        assertEquals(0L, engine.contentFilterSkips.value)
    }

    @Test
    fun blockedSongIsSkippedByNextUpcomingAndPrevious() {
        val engine = filterEngine(4, blockRules("2"))

        assertEquals(listOf("3", "4"), engine.upcoming(10).map { it.id })
        assertEquals("3", engine.next()?.id)
        assertEquals(1L, engine.contentFilterSkips.value)
        assertEquals("1", engine.previous()?.id)
    }

    @Test
    fun confirmedAiTrackIsSkippedOnlyWhenTheSettingIsOn() {
        val off = filterEngine(3, aiRules("2", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, AiMusicFilterSettings()))
        val on = filterEngine(3, aiRules("2", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, AiMusicFilterSettings(skipAiMusic = true)))

        assertEquals("2", off.next()?.id)
        assertEquals("3", on.next()?.id)
    }

    @Test
    fun suspectedAiTrackIsSkippedOnlyWithTheExperimentalSetting() {
        val confirmedOnly = filterEngine(
            3,
            aiRules("2", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE, AiMusicFilterSettings(skipAiMusic = true))
        )
        val withSuspected = filterEngine(
            3,
            aiRules("2", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE, AiMusicFilterSettings(skipAiMusic = true, includeSuspected = true))
        )

        assertEquals("2", confirmedOnly.next()?.id)
        assertEquals("3", withSuspected.next()?.id)
    }

    @Test
    fun manualPickPlaysOnlyWhenManualPlaybackIsAllowed() {
        val allowed = filterEngine(3, blockRules("2"))
        allowed.markManualPicks(listOf(track("2")))
        val strict = filterEngine(3, blockRules("2", settings = AiMusicFilterSettings(allowManualPlayback = false)))
        strict.markManualPicks(listOf(track("2")))

        assertEquals("2", allowed.next()?.id)
        assertEquals("3", strict.next()?.id)
    }

    @Test
    fun replacingTheQueueDropsEarlierManualPicks() {
        val engine = filterEngine(3, blockRules("2"))
        engine.markManualPicks(listOf(track("2")))
        engine.replace((1..3).map { track(it.toString()) }, 0)

        assertEquals("3", engine.next()?.id)
    }

    @Test
    fun forgettingAManualPickFiltersItAgain() {
        val engine = filterEngine(3, blockRules("2"))
        engine.markManualPicks(listOf(track("2")))
        engine.forgetManualPick(track("2"))

        assertEquals("3", engine.next()?.id)
    }

    @Test
    fun fullyFilteredQueueStopsWithoutLooping() {
        val engine = filterEngine(3, blockRules("1", "2", "3"))
        engine.setRepeatMode(RepeatMode.All)

        assertNull(engine.next())
        assertEquals(0, engine.state.value.currentIndex)
        assertTrue(engine.upcoming(10).isEmpty())
        assertNull(engine.nextPlayableIndex(engine.state.value))
    }

    @Test
    fun repeatAllWrapsPastFilteredTracks() {
        val engine = filterEngine(3, blockRules("3"), startIndex = 1)
        engine.setRepeatMode(RepeatMode.All)

        assertEquals("1", engine.next()?.id)
    }

    @Test
    fun repeatAllWrapBackToTheCurrentTrackCountsSkippedTracks() {
        val engine = filterEngine(2, blockRules("2"))
        engine.setRepeatMode(RepeatMode.All)

        assertEquals("1", engine.next()?.id)
        assertEquals(1L, engine.contentFilterSkips.value)
        engine.select(0)
        assertEquals(1L, engine.contentFilterSkips.value)
    }

    @Test
    fun repeatOneDoesNotReplayAFilteredCurrentTrack() {
        val engine = filterEngine(3, blockRules("1"))
        engine.setRepeatMode(RepeatMode.One)

        assertEquals("2", engine.next()?.id)
        assertEquals("2", engine.next()?.id)
    }

    @Test
    fun shuffleNeverLandsOnAFilteredTrack() {
        val engine = filterEngine(8, blockRules("3", "5", "7"))
        engine.setShuffle(true)

        val played = mutableListOf<String>()
        repeat(16) { engine.next()?.let { played += it.id } }

        assertTrue(played.isNotEmpty())
        assertFalse(played.any { it in setOf("3", "5", "7") })
    }

    @Test
    fun radioCandidatesAreFilteredBeforeEnteringTheQueue() {
        val engine = filterEngine(2, blockRules("r1"))

        engine.appendRadioTracks(listOf(track("r1"), track("r2")))

        val ids = engine.state.value.tracks.map { it.id }
        assertFalse("r1" in ids)
        assertTrue("r2" in ids)
    }

    @Test
    fun feedbackSkipsStayIndependentFromTheContentFilter() {
        val engine = dislikeEngine(4, disliked = setOf("2"))
        engine.setContentFilter(blockRules("3"))

        assertEquals("4", engine.next()?.id)
        assertEquals(1L, engine.contentFilterSkips.value)
    }

    @Test
    fun manualSelectionOfTheNextPlayableTrackCountsSkippedTracks() {
        val engine = filterEngine(4, blockRules("2"))

        engine.select(2)
        assertEquals(1L, engine.contentFilterSkips.value)
        engine.select(0)
        assertEquals(1L, engine.contentFilterSkips.value)
    }

    @Test
    fun manualPicksAreBoundedAndKeepTheNewest() {
        val tracks = (1..(MAX_MANUAL_PICKS + 10)).map { track("m$it") }

        val picks = boundedManualPicks(emptySet(), tracks)

        assertEquals(MAX_MANUAL_PICKS, picks.size)
        assertTrue(playbackQueueIdentity(tracks.last()) in picks)
        assertFalse(playbackQueueIdentity(tracks.first()) in picks)
        assertTrue(boundedManualPicks(picks, emptyList()) === picks)
    }

    private fun filterEngine(count: Int, rules: ContentFilterRules, startIndex: Int = 0): PersistentQueueEngine {
        val engine = PersistentQueueEngine(FakeQueueSpaceStorage(), ManualDispatcher())
        engine.replace((1..count).map { track(it.toString()) }, startIndex)
        engine.setContentFilter(rules)
        return engine
    }

    private fun blockRules(vararg ids: String, settings: AiMusicFilterSettings = AiMusicFilterSettings()) =
        ContentFilterRules(settings, ids.flatMap { contentTrackKeys(track(it)) })

    private fun aiRules(id: String, label: AiTrackLabel, settings: AiMusicFilterSettings) =
        ContentFilterRules(
            settings,
            emptyList(),
            AiMusicClassifier(contentTrackKeys(track(id)).map { AiTrackRecord(it, label) })
        )

    private fun dislikeEngine(count: Int, disliked: Set<String>, startIndex: Int = 0): PersistentQueueEngine {
        val tracks = (1..count).map { track(it.toString()) }
        val engine = PersistentQueueEngine(FakeQueueSpaceStorage(), ManualDispatcher())
        engine.replace(tracks, startIndex)
        engine.setRecommendationFeedback(
            RecommendationFeedback.from(
                tracks.filter { it.id in disliked }.mapNotNull {
                    RecommendationFeedback.entryFor(it, RecommendationFeedbackKind.LESS_LIKE_THIS)
                }
            )
        )
        return engine
    }

    private fun persisted(id: String, tracks: List<Track>, currentIndex: Int, positionMs: Long) = PersistentQueueSnapshot(
        spaceId = id,
        tracks = tracks,
        currentIndex = currentIndex,
        positionMs = positionMs,
        shuffleEnabled = false,
        shuffleOrder = emptyList(),
        shuffleCursor = -1,
        history = emptyList(),
        repeatMode = RepeatMode.Off,
        radioEnabled = false,
        generation = 3L,
        updatedAt = 1L
    )

    private fun track(id: String) = Track(
        id = id,
        title = "Title $id",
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

    private class ManualDispatcher : CoroutineDispatcher() {
        private val tasks = ConcurrentLinkedQueue<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks += block
        }

        fun runAll() {
            while (true) tasks.poll()?.run() ?: return
        }
    }

    private class FakeQueueSpaceStorage(
        private val loadGate: CompletableDeferred<Unit>? = null
    ) : QueueSpaceStorage {
        val saved = ConcurrentHashMap<String, PersistentQueueSnapshot>()
        val positionUpdates = ConcurrentLinkedQueue<Pair<String, Long>>()
        @Volatile var activeId: String = ""
        @Volatile var saveCount = 0
        @Volatile var loadGateEnabled = true
        @Volatile var loadWaiting = false
        @Volatile var loadFails = false
        @Volatile var saveGate: CompletableDeferred<Unit>? = null
        @Volatile var saveWaiting = false
        private var created = 0

        override val spaces: Flow<List<QueueSpaceSummary>> = MutableStateFlow(emptyList())

        fun put(snapshot: PersistentQueueSnapshot) {
            saved[snapshot.spaceId] = snapshot
        }

        override suspend fun activeSpaceId(): String = activeId

        override suspend fun load(spaceId: String): PersistentQueueSnapshot? {
            if (loadFails) throw IllegalStateException("database unavailable")
            if (loadGate != null && loadGateEnabled) {
                loadWaiting = true
                loadGate.await()
            }
            return saved[spaceId]
        }

        override suspend fun save(snapshot: PersistentQueueSnapshot): Boolean {
            saveGate?.let { gate ->
                saveWaiting = true
                gate.await()
            }
            if (!saved.containsKey(snapshot.spaceId)) return false
            saveCount++
            saved[snapshot.spaceId] = snapshot
            return true
        }

        override suspend fun updatePosition(spaceId: String, positionMs: Long, updatedAt: Long) {
            positionUpdates += spaceId to positionMs
            saved[spaceId]?.let { saved[spaceId] = it.copy(positionMs = positionMs) }
        }

        override suspend fun activate(spaceId: String): Boolean {
            if (!saved.containsKey(spaceId)) return false
            activeId = spaceId
            return true
        }

        override suspend fun create(name: String): QueueSpaceSummary {
            val id = "created-${++created}"
            saved[id] = PersistentQueueSnapshot(
                id, emptyList(), -1, 0L, false, emptyList(), -1, emptyList(), RepeatMode.Off, false, 1L, 0L
            )
            return QueueSpaceSummary(id, name, 0L, 0L, 0L, false, 0, 0L, emptyList())
        }

        override suspend fun rename(spaceId: String, name: String): Boolean = saved.containsKey(spaceId)

        override suspend fun duplicate(sourceId: String, name: String): QueueSpaceSummary? {
            val source = saved[sourceId] ?: return null
            val summary = create(name)
            saved[summary.id] = source.copy(spaceId = summary.id)
            return summary
        }

        override suspend fun clear(spaceId: String) {
            saved[spaceId]?.let { saved[spaceId] = it.copy(tracks = emptyList(), currentIndex = -1) }
        }

        override suspend fun delete(spaceId: String): Boolean = saved.remove(spaceId) != null
    }
}
