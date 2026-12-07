package com.luc4n3x.levyra.player.puredirect

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.AudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

class PureDirectSinkTest {
    private val standard = mock(AudioSink::class.java)
    private val errors = mutableListOf<Int>()
    private val sink = PureDirectSink(
        standard, { _, _, _, _ -> }, { _, code -> errors += code }, { 500L }
    )

    @Test
    fun standardModeDelegatesAudioAndConfiguration() {
        val configuration = configuration(48000)
        val buffer = ByteBuffer.allocateDirect(12)
        sink.configure(configuration)
        sink.play()
        sink.handleBuffer(buffer, 1_000L, 1)
        sink.pause()
        verify(standard).configure(configuration)
        verify(standard).play()
        verify(standard).handleBuffer(buffer, 1_000L, 1)
        verify(standard).pause()
    }

    @Test
    fun outputStreamOffsetReachesStandardSinkForProcessorPositions() {
        sink.setOutputStreamOffsetUs(1_000_000_000_000L)
        verify(standard).setOutputStreamOffsetUs(1_000_000_000_000L)
    }

    @Test
    fun directPcmSkipsProcessorsAndSwitchesBackToStandard() {
        val route = VirtualPcmRoute()
        sink.select(route)
        verify(standard).reset()
        val config = configuration(48000)
        sink.configure(config)
        sink.play()
        val pcm = byteArrayOf(1, 0, 0, 2, 0, 0)
        assertTrue(sink.handleBuffer(ByteBuffer.wrap(pcm), 100_000L, 1))
        assertArrayEquals(pcm, route.written.toByteArray())
        assertEquals(PlaybackParameters.DEFAULT, sink.playbackParameters)
        assertEquals(AudioOffloadSupport.DEFAULT_UNSUPPORTED, sink.getFormatOffloadSupport(config.format))
        assertEquals(100_020L, sink.getCurrentPositionUs(false))
        sink.select(null)
        assertEquals(1, route.closed)
        sink.configure(config)
        verify(standard).configure(config)
    }

    @Test
    fun duckingKeepsDirectPlaybackRunningWithoutScalingTheUsbSamples() {
        val route = VirtualPcmRoute()
        sink.select(route)
        sink.configure(configuration(48000))
        sink.play()
        sink.setVolume(0.2f)
        val pcm = byteArrayOf(1, 0, 0, 2, 0, 0)
        assertTrue(sink.handleBuffer(ByteBuffer.wrap(pcm), 100_000L, 1))
        assertArrayEquals(pcm, route.written.toByteArray())
        assertTrue(route.playStates.isNotEmpty() && route.playStates.all { it })
        verify(standard).setVolume(0.2f)
    }

    @Test
    fun changingRatesDrainsBeforeStartingTheNextFormat() {
        val route = VirtualPcmRoute()
        sink.select(route)
        sink.play()
        val first = ByteBuffer.allocateDirect(6)
        sink.configure(configuration(44100))
        assertTrue(sink.handleBuffer(first, 100_000L, 1))
        sink.configure(configuration(48000))
        val next = ByteBuffer.allocateDirect(6)
        assertTrue(sink.handleBuffer(next, 200_000L, 1))
        assertEquals(listOf("start:44100", "drain", "stop", "start:48000"), route.lifecycle)
    }

    @Test
    fun disconnectedRouteCannotWriteThroughStandardOutput() {
        val route = VirtualPcmRoute()
        sink.select(route)
        sink.configure(configuration(48000))
        route.revoked = true
        assertThrows(AudioSink.WriteException::class.java) {
            sink.handleBuffer(ByteBuffer.allocateDirect(6), 0, 1)
        }
        assertEquals(listOf(PureDirectConnection.DEVICE_GONE), errors)
        assertTrue(route.written.isEmpty())
        assertFalse(sink.hasPendingData())
        verify(standard).reset()
        org.mockito.Mockito.verifyNoMoreInteractions(standard)
    }

    @Test
    fun requestedAndCompletedUsbRemainDifferentFromHardwareVerification() {
        val requested = PureDirectState(status = PureDirectStatus.REQUESTED)
        assertFalse(requested.directActive)
        assertFalse(requested.pcmVerified)
        val metrics = LongArray(14).apply {
            this[1] = 8
            this[8] = 1
        }.pureDirectMetrics()
        assertTrue(requested.copy(metrics = metrics).directActive)
        assertFalse(requested.copy(metrics = metrics).pcmVerified)
        assertFalse(requested.copy(status = PureDirectStatus.FAILED, metrics = metrics).directActive)
    }

    @Test
    fun floatRouteRebuildsExactPcm24AndUsbStillRejectsFloat() {
        val float = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setSampleRate(48000).setChannelCount(2)
            .setPcmEncoding(C.ENCODING_PCM_FLOAT).build()
        sink.select(VirtualPcmRoute())
        assertEquals(AudioSink.SINK_FORMAT_UNSUPPORTED, sink.getFormatSupport(float))
        val native = VirtualPcmRoute(floatInput = true)
        sink.select(native)
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, sink.getFormatSupport(float))
        sink.configure(AudioSink.AudioSinkConfig.Builder(float).build())
        sink.play()
        val samples = intArrayOf(4_194_304, -8_388_608, 1, 8_388_607)
        val input = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { input.putFloat(it / 8_388_608f) }
        input.flip()
        assertTrue(sink.handleBuffer(input, 0L, 1))
        assertEquals(
            samples.flatMap { listOf(it.toByte(), (it shr 8).toByte(), (it shr 16).toByte()) },
            native.written
        )
    }

    @Test
    fun volumeReachesRouteThatControlsGain() {
        sink.setVolume(0.3f)
        val route = VirtualPcmRoute(floatInput = true)
        sink.select(route)
        assertEquals(0.3f, route.gain, 0f)
        sink.setVolume(0.6f)
        assertEquals(0.6f, route.gain, 0f)
    }

    @Test
    fun outputControlsAlwaysReachTheStandardSink() {
        sink.setPreferredDevice(null)
        sink.setVirtualDeviceId(3)
        sink.setOffloadMode(AudioSink.OFFLOAD_MODE_ENABLED_GAPLESS_REQUIRED)
        sink.setOffloadDelayPadding(10, 20)
        sink.setPlayerId(null)
        verify(standard).setPreferredDevice(null)
        verify(standard).setVirtualDeviceId(3)
        verify(standard).setOffloadMode(AudioSink.OFFLOAD_MODE_ENABLED_GAPLESS_REQUIRED)
        verify(standard).setOffloadDelayPadding(10, 20)
        verify(standard).setPlayerId(null)
    }

    private fun configuration(rate: Int): AudioSink.AudioSinkConfig = AudioSink.AudioSinkConfig.Builder(
        Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setSampleRate(rate).setChannelCount(2)
            .setPcmEncoding(C.ENCODING_PCM_24BIT).build()
    ).build()

    private class VirtualPcmRoute(private val floatInput: Boolean = false) : PureDirectPcmRoute {
        override val acceptsFloat: Boolean get() = floatInput
        var gain = 1f
        override val profiles = listOf(
            PureDirectProfile(2, 2, 24, 32, 192000, listOf(PureDirectRateRange(44100, 48000, 3900)))
        )
        override var revoked = false
        val written = mutableListOf<Byte>()
        val lifecycle = mutableListOf<String>()
        var closed = 0
        private var frames = 0L
        private var ended = false

        override fun start(rate: Int, channels: Int, bits: Int): Int {
            frames = 0
            ended = false
            lifecycle += "start:$rate"
            return bits
        }

        val playStates = mutableListOf<Boolean>()

        override fun play(playing: Boolean) {
            playStates += playing
        }
        override fun setPadding(frames: Int): Boolean = true

        override fun write(buffer: ByteBuffer, offset: Int, size: Int): Int {
            repeat(size) { written += buffer.get(offset + it) }
            frames += size / 6
            return size
        }

        override fun drain() {
            lifecycle += "drain"
            ended = true
        }

        override fun stop() {
            lifecycle += "stop"
        }

        override fun stats(output: LongArray) {
            output[0] = frames
            output[11] = if (ended) 1 else 0
        }

        override fun setVolume(volume: Float) {
            gain = volume
        }

        override fun close() {
            closed++
        }
    }
}
