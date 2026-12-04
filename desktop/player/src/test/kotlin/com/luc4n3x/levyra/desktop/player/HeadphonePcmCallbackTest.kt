package com.luc4n3x.levyra.desktop.player

import com.luc4n3x.levyra.audio.HeadphoneRenderer
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test

class HeadphonePcmCallbackTest {
    @Test
    fun rendersStereoAndMonoWithGainAndDrainsTheFirTail() {
        val sink = FakeOutput()
        val failure = AtomicReference<Throwable>()
        val callback = HeadphonePcmCallback({ sink }, failure::set)
        try {
            val input = FloatArray(64 * 2).apply {
                this[0] = 0.6f
                this[5] = -0.3f
                this[40] = 0.2f
                this[41] = 0.2f
            }
            callback.applyVolume(50, false)
            callback.submit(input, 64)
            callback.drainOutput()
            val reference = HeadphoneRenderer(HeadphonePcmCallback.SAMPLE_RATE)
            val expected = ByteArrayOutputStream()
            repeat(64 + reference.tailFrames) { frame ->
                reference.process(input.getOrElse(frame * 2) { 0f }, input.getOrElse(frame * 2 + 1) { 0f })
                for (value in floatArrayOf(reference.left, reference.right)) {
                    val pcm = (value.times(0.5f).coerceIn(-1f, 1f) * 32767f).roundToInt()
                    expected.write(pcm and 255)
                    expected.write(pcm shr 8 and 255)
                }
            }
            assertArrayEquals(expected.toByteArray(), sink.snapshot())
            assertNull(failure.get())
        } finally { callback.close() }
        assertEquals(1, sink.closes.get())
        assertFalse(callback.isWorkerAlive)
    }

    @Test
    fun pauseKeepsQueuedAudioAndMuteSilencesTheOutput() {
        val sink = FakeOutput()
        val callback = HeadphonePcmCallback({ sink }, { throw AssertionError(it) })
        try {
            callback.pauseOutput()
            callback.submit(FloatArray(128) { 0.3f }, 64)
            Thread.sleep(30)
            assertEquals(0, sink.snapshot().size)
            callback.resumeOutput()
            await { sink.snapshot().size == 64 * 4 }
            callback.applyVolume(100, true)
            callback.submit(FloatArray(128) { 0.3f }, 64)
            callback.drainOutput()
            assertTrue(sink.snapshot().drop(64 * 4).all { it == 0.toByte() })
        } finally { callback.close() }
    }

    @Test
    fun waitsForPresentationTimeAndFlushDiscardsOldAudioAndFirState() {
        val sink = FakeOutput()
        val callback = HeadphonePcmCallback({ sink }, { throw AssertionError(it) })
        try {
            callback.submit(FloatArray(128) { 0.8f }, 64, System.nanoTime() + 300_000_000L)
            Thread.sleep(30)
            assertEquals(0, sink.snapshot().size)
            callback.flushOutput()
            callback.submit(FloatArray(128), 64)
            callback.drainOutput()
            assertTrue(sink.snapshot().isNotEmpty())
            assertTrue(sink.snapshot().all { it == 0.toByte() })
            assertEquals(1, sink.flushes.get())
        } finally { callback.close() }
    }

    @Test
    fun boundedQueueBackpressuresAndCloseReleasesTheProducerAndWorker() {
        val sink = FakeOutput().apply { writable.set(0) }
        val callback = HeadphonePcmCallback({ sink }, { throw AssertionError(it) })
        val frames = (HeadphonePcmCallback.QUEUE_BLOCKS + 4) * HeadphonePcmCallback.BLOCK_FRAMES
        val producer = Thread { callback.submit(FloatArray(frames * 2), frames) }
        try {
            producer.start()
            Thread.sleep(80)
            assertTrue(producer.isAlive)
            assertEquals(0, sink.snapshot().size)
        } finally {
            callback.close()
            producer.join(1_000)
        }
        assertFalse(producer.isAlive)
        assertFalse(callback.isWorkerAlive)
        callback.close()
        assertEquals(1, sink.closes.get())
    }

    @Test
    fun drainWaitsForTheDeviceBuffer() {
        val sink = FakeOutput().apply { queued.set(16) }
        val callback = HeadphonePcmCallback({ sink }, { throw AssertionError(it) })
        val drain = Thread { callback.drainOutput() }
        try {
            callback.submit(FloatArray(128), 64)
            drain.start()
            await { sink.snapshot().size > 64 * 4 }
            assertTrue(drain.isAlive)
            sink.queued.set(0)
            drain.join(1_000)
            assertFalse(drain.isAlive)
        } finally {
            callback.close()
            drain.join(1_000)
        }
    }

    @Test
    fun unavailableOutputFailsOnceAndTerminatesTheWorker() {
        val failures = AtomicInteger()
        val callback = HeadphonePcmCallback({ error("No output device") }, { failures.incrementAndGet() })
        try {
            callback.submit(FloatArray(128), 64)
            await { failures.get() == 1 && !callback.isWorkerAlive }
            callback.submit(FloatArray(128), 64)
            assertEquals(1, failures.get())
            assertTrue(callback.isClosed)
        } finally { callback.close() }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 2_000_000_000L
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(2)
        assertTrue("Timed out waiting for PCM output", condition())
    }

    private class FakeOutput : PcmOutput {
        private val data = ByteArrayOutputStream()
        val writable = AtomicInteger(1_024)
        val queued = AtomicInteger()
        val closes = AtomicInteger()
        val flushes = AtomicInteger()
        override val writableFrames: Int get() = writable.get()
        override val queuedFrames: Int get() = queued.get()
        @Synchronized override fun write(bytes: ByteArray, offset: Int, length: Int): Int {
            data.write(bytes, offset, length)
            return length
        }
        override fun pause() = Unit
        override fun resume() = Unit
        override fun flush() { flushes.incrementAndGet() }
        override fun close() { closes.incrementAndGet() }
        @Synchronized fun snapshot(): ByteArray = data.toByteArray()
    }
}
