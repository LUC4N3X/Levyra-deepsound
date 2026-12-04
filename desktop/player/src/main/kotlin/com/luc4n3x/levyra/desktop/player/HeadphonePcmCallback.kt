package com.luc4n3x.levyra.desktop.player

import com.luc4n3x.levyra.audio.HeadphoneRenderer
import com.sun.jna.Pointer
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.roundToInt
import uk.co.caprica.vlcj.binding.lib.LibVlc
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.callback.AudioCallback

internal class HeadphonePcmCallback(
    private val openOutput: () -> PcmOutput,
    private val onFailure: (Throwable) -> Unit,
    private val nanoTime: () -> Long = System::nanoTime
) : AudioCallback, AutoCloseable {
    private class Block {
        val samples = FloatArray(BLOCK_FRAMES * 2)
        var frames = 0
        var dueNanos = 0L
    }

    private val lock = Object()
    private val outputLock = Any()
    private val blocks = Array(QUEUE_BLOCKS) { Block() }
    private val renderer = HeadphoneRenderer(SAMPLE_RATE)
    private val nativeSamples = ShortArray(BLOCK_FRAMES * 2)
    private val input = FloatArray(BLOCK_FRAMES * 2)
    private val rendered = FloatArray(BLOCK_FRAMES * 2)
    private val bytes = ByteArray(BLOCK_FRAMES * FRAME_BYTES)
    private var readIndex = 0
    private var writeIndex = 0
    private var queued = 0
    @Volatile private var epoch = 0L
    private var resetPending = false
    private var draining = false
    private var tailRemaining = 0

    @Volatile private var closed = false
    @Volatile private var paused = false
    @Volatile private var gain = 1f
    @Volatile private var muted = false
    @Volatile private var output: PcmOutput? = null

    private val worker = Thread(::runOutput, "levyra-headphone-output").apply {
        isDaemon = true
        start()
    }

    override fun play(mediaPlayer: MediaPlayer, samples: Pointer, count: Int, pts: Long) {
        val due = nanoTime() + (pts - LibVlc.libvlc_clock()) * 1_000L
        enqueue(count, due) { sourceOffset, target, sampleCount ->
            samples.read(sourceOffset.toLong() * Short.SIZE_BYTES, nativeSamples, 0, sampleCount)
            for (sample in 0 until sampleCount) target[sample] = nativeSamples[sample] / 32768f
        }
    }

    internal fun submit(samples: FloatArray, frames: Int, dueNanos: Long = nanoTime()) {
        require(frames >= 0 && frames <= samples.size / 2)
        enqueue(frames, dueNanos) { sourceOffset, target, sampleCount ->
            samples.copyInto(target, 0, sourceOffset, sourceOffset + sampleCount)
        }
    }

    private inline fun enqueue(frames: Int, dueNanos: Long, read: (Int, FloatArray, Int) -> Unit) {
        if (frames <= 0) return
        var offset = 0
        synchronized(lock) {
            val generation = epoch
            while (offset < frames && !closed && generation == epoch) {
                while (queued == QUEUE_BLOCKS && !closed && generation == epoch) lock.wait(10L)
                if (closed || generation != epoch) return
                val count = min(BLOCK_FRAMES, frames - offset)
                val block = blocks[writeIndex]
                read(offset * 2, block.samples, count * 2)
                block.frames = count
                block.dueNanos = dueNanos + offset.toLong() * NANOS_PER_SECOND / SAMPLE_RATE
                writeIndex = (writeIndex + 1) % QUEUE_BLOCKS
                queued++
                offset += count
                lock.notifyAll()
            }
        }
    }

    override fun pause(mediaPlayer: MediaPlayer, pts: Long) = pauseOutput()
    override fun resume(mediaPlayer: MediaPlayer, pts: Long) = resumeOutput()
    override fun flush(mediaPlayer: MediaPlayer, pts: Long) = flushOutput()
    override fun drain(mediaPlayer: MediaPlayer) = drainOutput()

    override fun setVolume(volume: Float, mute: Boolean) = Unit

    fun applyVolume(volume: Int, mute: Boolean) {
        gain = volume.coerceIn(0, 100) / 100f
        muted = mute
    }

    fun pauseOutput() {
        paused = true
        synchronized(outputLock) { output?.pause() }
        synchronized(lock) { lock.notifyAll() }
    }

    fun resumeOutput() {
        synchronized(outputLock) { output?.resume() }
        paused = false
        synchronized(lock) { lock.notifyAll() }
    }

    fun flushOutput() {
        synchronized(outputLock) {
            synchronized(lock) {
                epoch++
                queued = 0
                readIndex = 0
                writeIndex = 0
                draining = false
                tailRemaining = 0
                resetPending = true
                lock.notifyAll()
            }
            output?.flush()
        }
    }

    internal fun drainOutput() {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        synchronized(lock) {
            if (closed || paused) return
            val generation = epoch
            draining = true
            tailRemaining = renderer.tailFrames
            lock.notifyAll()
            while (draining && !closed && !paused && generation == epoch && System.nanoTime() < deadline) lock.wait(10L)
            if (draining && !closed && !paused && generation == epoch) {
                fail(IllegalStateException("Headphone audio output did not drain"))
            }
        }
    }

    private fun runOutput() {
        var frames = 0
        var frameOffset = 0
        var dueNanos = 0L
        var generation = -1L
        try {
            while (!closed) {
                synchronized(lock) {
                    if (generation != epoch) {
                        frames = 0
                        generation = epoch
                    }
                    if (resetPending) {
                        renderer.reset()
                        resetPending = false
                    }
                    if (paused) {
                        lock.wait()
                    } else if (frames == 0) {
                        if (queued > 0) {
                            val block = blocks[readIndex]
                            frames = block.frames
                            dueNanos = block.dueNanos
                            block.samples.copyInto(input, 0, 0, frames * 2)
                            readIndex = (readIndex + 1) % QUEUE_BLOCKS
                            queued--
                            lock.notifyAll()
                        } else if (draining && tailRemaining > 0) {
                            frames = min(BLOCK_FRAMES, tailRemaining)
                            tailRemaining -= frames
                            input.fill(0f, 0, frames * 2)
                            dueNanos = nanoTime()
                        } else {
                            if (draining && (output?.queuedFrames ?: 0) == 0) {
                                draining = false
                                lock.notifyAll()
                            }
                            lock.wait(if (draining) 2L else 0L)
                        }
                        frameOffset = 0
                        for (frame in 0 until frames) {
                            renderer.process(input[frame * 2], input[frame * 2 + 1])
                            rendered[frame * 2] = renderer.left
                            rendered[frame * 2 + 1] = renderer.right
                        }
                    }
                }
                if (closed || paused || frames == 0) continue
                if (output == null) {
                    val opened = openOutput()
                    synchronized(outputLock) {
                        if (closed) opened.close() else {
                            output = opened
                            if (paused) opened.pause()
                        }
                    }
                }
                var writtenFrames = 0
                synchronized(outputLock) {
                    val sink = output
                    if (!closed && !paused && generation == epoch && sink != null) {
                        val queuedNanos = sink.queuedFrames.toLong() * NANOS_PER_SECOND / SAMPLE_RATE
                        val nextDue = dueNanos + frameOffset.toLong() * NANOS_PER_SECOND / SAMPLE_RATE
                        if (nextDue <= nanoTime() + queuedNanos) {
                            val count = min(frames - frameOffset, sink.writableFrames)
                            val scale = if (muted) 0f else gain
                            for (sample in 0 until count * 2) {
                                val value = rendered[frameOffset * 2 + sample] * scale
                                val pcm = if (value.isFinite()) {
                                    (value.coerceIn(-1f, 1f) * 32767f).roundToInt()
                                } else 0
                                bytes[sample * 2] = pcm.toByte()
                                bytes[sample * 2 + 1] = (pcm shr 8).toByte()
                            }
                            if (count > 0) {
                                val written = sink.write(bytes, 0, count * FRAME_BYTES)
                                check(written >= 0 && written % FRAME_BYTES == 0 && written <= count * FRAME_BYTES)
                                writtenFrames = written / FRAME_BYTES
                            }
                        }
                    }
                }
                frameOffset += writtenFrames
                if (frameOffset == frames) frames = 0
                if (writtenFrames == 0) synchronized(lock) { if (!closed) lock.wait(2L) }
            }
        } catch (error: Throwable) {
            if (!closed) fail(error)
        } finally {
            synchronized(outputLock) {
                runCatching { output?.close() }
                output = null
            }
        }
    }

    private fun fail(error: Throwable) {
        synchronized(lock) {
            if (closed) return
            closed = true
            lock.notifyAll()
        }
        onFailure(error)
    }

    override fun close() {
        synchronized(lock) {
            closed = true
            lock.notifyAll()
        }
        synchronized(outputLock) { runCatching { output?.close() }; output = null }
        if (Thread.currentThread() !== worker) worker.join(1_000L)
    }

    internal val isWorkerAlive: Boolean get() = worker.isAlive

    companion object {
        const val SAMPLE_RATE = 48_000
        internal const val BLOCK_FRAMES = 1_024
        internal const val QUEUE_BLOCKS = 16
        private const val FRAME_BYTES = 4
        private const val NANOS_PER_SECOND = 1_000_000_000L
    }
}
