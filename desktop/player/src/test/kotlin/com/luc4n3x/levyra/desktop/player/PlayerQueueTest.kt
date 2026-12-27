package com.luc4n3x.levyra.desktop.player

import com.luc4n3x.levyra.desktop.core.model.Track
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerQueueTest {

    private fun track(id: String) = Track(
        id = id,
        title = "Track $id",
        videoUrl = "https://www.youtube.com/watch?v=$id"
    )

    private val tracks = listOf(track("a"), track("b"), track("c"))

    @Test
    fun `replace keeps insertion order and honours the start index`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 1)
        assertEquals(tracks, queue.items)
        assertEquals("b", queue.current?.id)
        assertEquals(listOf("c"), queue.upcoming.map { it.id })
    }

    @Test
    fun `replace drops duplicated tracks`() {
        val queue = PlayerQueue().replace(tracks + track("a"))
        assertEquals(3, queue.items.size)
    }

    @Test
    fun `replace starts the selected track when an earlier copy was dropped`() {
        val queue = PlayerQueue().replace(listOf(track("a"), track("b"), track("a"), track("c")), startIndex = 2)
        assertEquals("a", queue.current?.id)
        assertEquals(listOf("c"), queue.upcoming.map { it.id })
    }

    @Test
    fun `separate downloads survive queue replacement and shuffle`() {
        val first = track("a").copy(offlinePath = "/downloads/song.m4a")
        val second = first.copy(offlinePath = "/downloads/song.flac")
        val queue = PlayerQueue().replace(listOf(first, second, first))

        assertEquals(listOf(first, second), queue.items)
        assertEquals(second, queue.advance(automatic = true)?.current)
        assertEquals(second, PrefetchPlanner.handoffTrack(queue))

        val shuffled = queue.jumpTo(1).withShuffle(enabled = true, random = Random(7))
        assertEquals(listOf(second, first), shuffled.items)
        assertEquals(second, shuffled.withShuffle(enabled = false).current)
        assertEquals(listOf(first), shuffled.removeAt(0).withShuffle(enabled = false).items)
    }

    @Test
    fun `advance stops at the end when repeat is off`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 2)
        assertNull(queue.advance(automatic = true))
        assertFalse(queue.hasNext)
    }

    @Test
    fun `advance wraps when repeat all is active`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 2).withRepeat(RepeatMode.ALL)
        assertEquals("a", queue.advance(automatic = true)?.current?.id)
        assertTrue(queue.hasNext)
    }

    @Test
    fun `automatic advance repeats the same track when repeat one is active`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 1).withRepeat(RepeatMode.ONE)
        assertEquals("b", queue.advance(automatic = true)?.current?.id)
        assertEquals("c", queue.advance(automatic = false)?.current?.id)
    }

    @Test
    fun `rewind honours repeat all`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 0)
        assertNull(queue.rewind())
        assertEquals("c", queue.withRepeat(RepeatMode.ALL).rewind()?.current?.id)
    }

    @Test
    fun `shuffle keeps the current track first and can be restored`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 1)
        val shuffled = queue.withShuffle(enabled = true, random = Random(7))

        assertEquals("b", shuffled.current?.id)
        assertEquals(3, shuffled.items.size)
        assertEquals(setOf("a", "b", "c"), shuffled.items.map { it.id }.toSet())

        val restored = shuffled.withShuffle(enabled = false)
        assertEquals(tracks.map { it.id }, restored.items.map { it.id })
        assertEquals("b", restored.current?.id)
    }

    @Test
    fun `shuffled additions mix with the upcoming tracks and keep picked ones next`() {
        val more = (1..40).map { track("m$it") }
        val queue = PlayerQueue(shuffle = true).replace(tracks, random = Random(7)).enqueueNext(listOf(more.last()))
            .continueFrom(tracks, more, mix = true, random = Random(7))

        assertEquals(listOf("a", "m40"), queue.items.take(2).map { it.id })
        assertEquals((tracks + more).map { it.id }.toSet(), queue.items.map { it.id }.toSet())
        assertFalse(queue.items.subList(2, 4).map { it.id }.toSet() == setOf("b", "c"))
        assertEquals(43, queue.items.size)
        assertEquals(listOf("a", "b", "c", "m40", "m1", "m2"), queue.withShuffle(enabled = false).items.take(6).map { it.id })
    }

    @Test
    fun `a play continues only the queue that still holds most of what it started`() {
        val more = listOf(track("d"))
        val started = PlayerQueue().replace(tracks)

        assertEquals(listOf("a", "c", "d"), started.removeAt(1).continueFrom(tracks, more, mix = true).items.map { it.id })
        val other = PlayerQueue().replace(listOf(track("a"), track("z")))
        assertEquals(other, other.continueFrom(tracks, more, mix = true))
    }

    @Test
    fun `enqueue next inserts after the current track`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 0).enqueueNext(listOf(track("z")))
        assertEquals(listOf("a", "z", "b", "c"), queue.items.map { it.id })
        assertEquals("a", queue.current?.id)
    }

    @Test
    fun `enqueue ignores tracks already queued`() {
        val queue = PlayerQueue().replace(tracks).enqueueLast(listOf(track("a"), track("z")))
        assertEquals(listOf("a", "b", "c", "z"), queue.items.map { it.id })
    }

    @Test
    fun `removing a track before the cursor keeps the current track`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 2).removeAt(0)
        assertEquals("c", queue.current?.id)
        assertEquals(1, queue.index)
    }

    @Test
    fun `removing the current track keeps the cursor in range`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 2).removeAt(2)
        assertEquals("b", queue.current?.id)
        assertEquals(1, queue.index)
    }

    @Test
    fun `removing the last remaining track empties the queue`() {
        val queue = PlayerQueue().replace(listOf(track("a"))).removeAt(0)
        assertTrue(queue.isEmpty)
        assertEquals(-1, queue.index)
        assertNull(queue.current)
    }

    @Test
    fun `trim played drops the oldest entries and keeps the current track`() {
        val many = (1..10).map { track("t$it") }
        val queue = PlayerQueue().replace(many, startIndex = 9).trimPlayed(maxSize = 4)

        assertEquals(4, queue.items.size)
        assertEquals("t10", queue.current?.id)
        assertEquals(listOf("t7", "t8", "t9", "t10"), queue.items.map { it.id })
        assertEquals(listOf("t7", "t8", "t9", "t10"), queue.original.map { it.id })
    }

    @Test
    fun `trim played never drops upcoming tracks`() {
        val many = (1..10).map { track("t$it") }
        val queue = PlayerQueue().replace(many, startIndex = 2).trimPlayed(maxSize = 4)

        assertEquals(8, queue.items.size)
        assertEquals("t3", queue.current?.id)
        assertEquals(0, queue.index)
    }

    @Test
    fun `trim played leaves short queues untouched`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 2)
        assertEquals(queue, queue.trimPlayed(maxSize = 5))
        assertEquals(queue, queue.trimPlayed(maxSize = 0))
    }

    @Test
    fun `jump to track selects the matching entry`() {
        val queue = PlayerQueue().replace(tracks).jumpToTrack("c")
        assertEquals(2, queue.index)
        assertEquals(queue, queue.jumpToTrack("missing"))
    }

    @Test
    fun `advance with a skip filter jumps over filtered tracks`() {
        val queue = PlayerQueue().replace(listOf(track("a"), track("b"), track("c"), track("d")))

        val next = queue.advance(automatic = true) { it.id == "b" || it.id == "c" }

        assertEquals("d", next?.current?.id)
        assertEquals("b", queue.advance(automatic = true) { false }?.current?.id)
    }

    @Test
    fun `advance returns null when every remaining track is filtered`() {
        val queue = PlayerQueue().replace(tracks)

        assertNull(queue.advance(automatic = true) { it.id != "a" })
        assertNull(queue.withRepeat(RepeatMode.ALL).advance(automatic = false) { true })
    }

    @Test
    fun `repeat all wraps past filtered tracks without looping forever`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 1).withRepeat(RepeatMode.ALL)

        assertEquals("a", queue.advance(automatic = true) { it.id == "c" }?.current?.id)
    }

    @Test
    fun `repeat one does not replay a filtered current track`() {
        val queue = PlayerQueue().replace(tracks).withRepeat(RepeatMode.ONE)

        assertEquals("a", queue.advance(automatic = true) { false }?.current?.id)
        assertEquals("b", queue.advance(automatic = true) { it.id == "a" }?.current?.id)
    }

    @Test
    fun `rewind with a skip filter jumps over filtered tracks`() {
        val queue = PlayerQueue().replace(tracks, startIndex = 2)

        assertEquals("a", queue.rewind { it.id == "b" }?.current?.id)
        assertNull(queue.rewind { it.id != "c" })
    }
}
