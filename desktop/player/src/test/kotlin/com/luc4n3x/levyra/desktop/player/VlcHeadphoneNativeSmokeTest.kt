package com.luc4n3x.levyra.desktop.player

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class VlcHeadphoneNativeSmokeTest {
    @Test
    fun javaSoundDefaultAndSelectedDevicesSupportTwoStreamsAndTransportControls() {
        assumeTrue("Set LEVYRA_NATIVE_SMOKE=1 with audio output available", System.getenv("LEVYRA_NATIVE_SMOKE") == "1")
        val devices = JavaSoundPcmOutput.devices()
        assumeTrue("No Java Sound stereo PCM output available", devices.isNotEmpty())
        val silence = ByteArray(128 * 4)
        JavaSoundPcmOutput.open("").use { outgoing ->
            JavaSoundPcmOutput.open(devices.first().id).use { incoming ->
                outgoing.pause()
                outgoing.resume()
                for (sink in listOf(outgoing, incoming)) {
                    assertTrue(sink.writableFrames >= 128)
                    assertEquals(silence.size, sink.write(silence, 0, silence.size))
                    sink.flush()
                }
            }
        }
    }

    @Test
    fun nativeCallbacksPreserveTransportControlsAndCompanionOwnership() {
        assumeTrue("Set LEVYRA_NATIVE_SMOKE=1 with VLC installed", System.getenv("LEVYRA_NATIVE_SMOKE") == "1")
        val fixture = Files.createTempFile("levyra-headphone-", ".wav")
        val sinks = CopyOnWriteArrayList<CountingOutput>()
        var player: VlcAudioPlayer? = null
        var companion: AudioPlayer? = null
        val sampling = AtomicBoolean(true)
        val queryFailure = AtomicReference<Throwable>()
        var sampler: Thread? = null
        try {
            val dataBytes = 8_000 * 2 * 12
            val wave = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
            wave.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(8_000).putInt(16_000).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(dataBytes)
            repeat(dataBytes / 2) { wave.putShort(if (it % 32 < 16) 4_000 else -4_000) }
            Files.write(fixture, wave.array())
            val active = VlcAudioPlayer.createWithPcmOutput {
                CountingOutput().also(sinks::add)
            }
            player = active
            sampler = Thread {
                try {
                    while (sampling.get()) {
                        active.positionMs()
                        active.durationMs()
                        active.isPlaying()
                        Thread.sleep(2)
                    }
                } catch (error: Throwable) { queryFailure.set(error) }
            }.apply { start() }
            active.applyHeadphoneSpatialization(true)
            active.setVolume(0)
            active.setMuted(true)
            active.play(fixture.toUri().toASCIIString(), 0)
            await { sinks.isNotEmpty() && sinks[0].bytes.get() > 0 && active.positionMs() >= 100 }
            assertEquals(0, sinks[0].nonzero.get())
            active.setVolume(50)
            active.setMuted(false)
            await { sinks[0].nonzero.get() > 0 }
            active.seekTo(2_000)
            await { active.positionMs() >= 1_800 }
            active.pause()
            await { !active.isPlaying() }
            val pausedAt = active.positionMs()
            active.setMuted(true)
            active.applyHeadphoneSpatialization(false)
            await { kotlin.math.abs(active.positionMs() - pausedAt) < 250 }
            assertFalse(active.isPlaying())
            Thread.sleep(150)
            assertTrue("Paused replacement position: ${active.positionMs()}, expected $pausedAt",
                kotlin.math.abs(active.positionMs() - pausedAt) < 250)
            assertEquals(1, sinks[0].closes.get())
            active.applyHeadphoneSpatialization(true)
            assertFalse(active.isPlaying())
            assertTrue(active.setSpeed(1.25f))
            active.resume()
            await { active.isPlaying() && sinks.size >= 2 && sinks[1].bytes.get() > 0 }
            val incoming = active.createCompanion()!!
            companion = incoming
            incoming.setVolume(0)
            incoming.setMuted(true)
            assertTrue(incoming.prepare(fixture.toUri().toASCIIString(), 0))
            assertTrue(incoming.startPrepared())
            await { sinks.size >= 3 && sinks[2].bytes.get() > 0 }
            incoming.stop()
            incoming.close()
            companion = null
            active.stop()
            active.close()
            player = null
            assertTrue(sinks.all { it.closes.get() == 1 })
            assertNull(queryFailure.get())
        } finally {
            companion?.close()
            player?.close()
            sampling.set(false)
            sampler?.join(1_000)
            Files.deleteIfExists(fixture)
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(10)
        assertTrue("Timed out waiting for libVLC PCM transport", condition())
    }

    private class CountingOutput : PcmOutput {
        val bytes = AtomicLong()
        val nonzero = AtomicLong()
        val closes = AtomicInteger()
        override val writableFrames: Int get() = 1_024
        override val queuedFrames: Int get() = 0
        override fun write(bytes: ByteArray, offset: Int, length: Int): Int {
            this.bytes.addAndGet(length.toLong())
            nonzero.addAndGet((offset until offset + length).count { bytes[it] != 0.toByte() }.toLong())
            return length
        }
        override fun pause() = Unit
        override fun resume() = Unit
        override fun flush() = Unit
        override fun close() { closes.incrementAndGet() }
    }
}
