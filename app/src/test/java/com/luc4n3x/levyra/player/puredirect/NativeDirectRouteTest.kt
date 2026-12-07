package com.luc4n3x.levyra.player.puredirect

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeDirectRouteTest {
    @Test
    fun trackSpecKeepsSourceDepthAndUsesFloatBeforeAndroid12() {
        assertEquals(AudioFormat.ENCODING_PCM_16BIT, nativeTrackSpec(44_100, 2, 16, 26)?.encoding)
        assertEquals(AudioFormat.ENCODING_PCM_24BIT_PACKED, nativeTrackSpec(96_000, 2, 24, 31)?.encoding)
        assertEquals(AudioFormat.ENCODING_PCM_32BIT, nativeTrackSpec(192_000, 2, 32, 31)?.encoding)
        val legacy24 = nativeTrackSpec(96_000, 2, 24, 26)
        assertEquals(AudioFormat.ENCODING_PCM_FLOAT, legacy24?.encoding)
        assertEquals(24, legacy24?.bits)
        assertEquals(24, nativeTrackSpec(96_000, 2, 32, 26)?.bits)
        assertEquals(6, nativeTrackSpec(48_000, 2, 24, 34)?.frameBytes)
        assertNull(nativeTrackSpec(48_000, 2, 8, 34))
        assertNull(nativeTrackSpec(48_000, 9, 16, 34))
        assertNull(nativeTrackSpec(0, 2, 16, 34))
    }

    @Test
    fun obtainedPathNeverClaimsBitPerfectWithoutAndroidConfirmation() {
        assertEquals(
            NativeObtainedPath.BIT_PERFECT,
            nativeObtainedPath(NativeBitPerfect.APPLIED, NativeDirectDeclared.UNKNOWN, 96_000, 2)
        )
        assertEquals(
            NativeObtainedPath.MIXER_EXPECTED,
            nativeObtainedPath(NativeBitPerfect.NOT_OFFERED, NativeDirectDeclared.DECLARED, 96_000, 2)
        )
        assertEquals(
            NativeObtainedPath.MIXER_EXPECTED,
            nativeObtainedPath(NativeBitPerfect.REJECTED, NativeDirectDeclared.NOT_DECLARED, 384_000, 2)
        )
        assertEquals(
            NativeObtainedPath.DIRECT_EXPECTED,
            nativeObtainedPath(NativeBitPerfect.UNSUPPORTED_ANDROID, NativeDirectDeclared.DECLARED, 384_000, 2)
        )
        assertEquals(
            NativeObtainedPath.UNKNOWN,
            nativeObtainedPath(NativeBitPerfect.UNSUPPORTED_ANDROID, NativeDirectDeclared.UNKNOWN, 384_000, 2)
        )
        assertEquals(NativeResampling.NONE_VERIFIED, nativeResampling(NativeObtainedPath.BIT_PERFECT, 96_000, 48_000))
        assertEquals(NativeResampling.LIKELY, nativeResampling(NativeObtainedPath.MIXER_EXPECTED, 96_000, 48_000))
        assertEquals(NativeResampling.RATE_MATCHES_MIXER, nativeResampling(NativeObtainedPath.MIXER_EXPECTED, 48_000, 48_000))
        assertEquals(NativeResampling.UNKNOWN, nativeResampling(NativeObtainedPath.MIXER_EXPECTED, 96_000, 0))
        assertEquals(NativeResampling.UNKNOWN, nativeResampling(NativeObtainedPath.DIRECT_EXPECTED, 384_000, 48_000))
    }

    @Test
    fun bitPerfectSelectionRequiresExactFormatMatch() {
        val spec = checkNotNull(nativeTrackSpec(96_000, 2, 24, 34))
        val options = listOf(
            NativeMixerOption(false, 96_000, spec.encoding, 2),
            NativeMixerOption(true, 48_000, spec.encoding, 2),
            NativeMixerOption(true, 96_000, AudioFormat.ENCODING_PCM_16BIT, 2),
            NativeMixerOption(true, 96_000, spec.encoding, 2)
        )
        assertEquals(3, selectBitPerfect(options, spec))
        assertEquals(-1, selectBitPerfect(options.dropLast(1), spec))
    }

    @Test
    fun floatRebuildsEveryPcm24SampleExactly() {
        val samples = listOf(-8_388_608, -8_388_607, -65_536, -1, 0, 1, 255, 65_535, 4_194_304, 8_388_607)
        samples.forEach { sample -> assertEquals(sample, floatToPcm24(sample / 8_388_608f)) }
        (-8_388_608..8_388_607 step 977).forEach { sample -> assertEquals(sample, floatToPcm24(sample / 8_388_608f)) }
        assertEquals(8_388_607, floatToPcm24(1.5f))
        assertEquals(-8_388_608, floatToPcm24(-1.5f))
        assertEquals(0, floatToPcm24(Float.NaN))
    }

    @Test
    fun startOpensTrackAndPublishesReport() {
        val platform = FakePlatform(bitPerfect = NativeBitPerfect.APPLIED)
        val reports = mutableListOf<NativeStreamReport?>()
        val route = NativeDirectRoute(platform, { _, report -> reports += report }, now = { 0L })

        assertEquals(24, route.start(96_000, 2, 24))

        assertEquals(1, platform.tracks.size)
        assertEquals(AudioFormat.ENCODING_PCM_24BIT_PACKED, platform.specs.single().encoding)
        val report = checkNotNull(reports.last())
        assertEquals(NativeObtainedPath.BIT_PERFECT, report.obtained)
        assertEquals(48_000, report.mixerRate)
        assertEquals(PureDirectPath.NATIVE, route.path)
        assertTrue(route.acceptsFloat)
    }

    @Test
    fun sameFormatReusesTrackAndRateChangeOpensNewOne() {
        val platform = FakePlatform()
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })

        route.start(44_100, 2, 16)
        route.stop()
        route.start(44_100, 2, 16)
        assertEquals(1, platform.tracks.size)

        route.start(96_000, 2, 16)
        assertEquals(2, platform.tracks.size)
        assertTrue(platform.tracks[0].released)
        assertEquals(96_000, platform.specs.last().rate)
    }

    @Test
    fun failedOpenReportsUnsupportedAndClearsBitPerfect() {
        val platform = FakePlatform(bitPerfect = NativeBitPerfect.APPLIED, failOpen = true)
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })

        assertEquals(PureDirectConnection.UNSUPPORTED, route.start(48_000, 2, 16))
        assertEquals(1, platform.cleared)
        assertEquals(PureDirectConnection.UNSUPPORTED, route.start(48_000, 2, 12))
    }

    @Test
    fun paddingIsHeldAndDiscardedAtEndOfStream() {
        val platform = FakePlatform()
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        val stats = LongArray(12)
        route.start(44_100, 2, 16)
        route.play(true)
        assertTrue(route.setPadding(10))

        assertEquals(400, route.write(pcm16Frames(100), 0, 400))
        val track = platform.tracks.single()
        assertEquals(360, track.bytes.size())
        route.stats(stats)
        assertEquals(100, stats[5])

        route.drain()
        assertTrue(track.stopped)
        track.head = 90
        route.stats(stats)
        assertEquals(90, stats[0])
        assertEquals(1, stats[11])
        assertEquals(360, track.bytes.size())
    }

    @Test
    fun partialTrackWritesApplyBackpressure() {
        val platform = FakePlatform(acceptBytes = 64)
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        route.start(48_000, 2, 16)
        route.play(true)

        val input = pcm16Frames(8192)
        var offset = 0
        var rounds = 0
        while (offset < input.limit() && rounds < 10) {
            val consumed = route.write(input, offset, input.limit() - offset)
            assertTrue(consumed >= 0)
            offset += consumed
            rounds++
        }

        assertTrue(offset < input.limit())
        assertEquals(64 * rounds, platform.tracks.single().bytes.size())
        assertEquals(0, offset % 4)
    }

    @Test
    fun legacyAndroidReceivesExactFloatFrom24BitInput() {
        val platform = FakePlatform(sdk = 26)
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        assertEquals(24, route.start(96_000, 2, 24))
        route.play(true)
        val samples = intArrayOf(8_388_607, -8_388_608, 1, -1)
        val input = ByteBuffer.allocate(samples.size * 3)
        samples.forEach { sample ->
            input.put(sample.toByte()).put((sample shr 8).toByte()).put((sample shr 16).toByte())
        }
        input.flip()

        assertEquals(12, route.write(input, 0, 12))

        val output = ByteBuffer.wrap(platform.tracks.single().bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { sample -> assertEquals(sample / 8_388_608f, output.float, 0f) }
    }

    @Test
    fun routingToLoudspeakerStopsTheRoute() {
        val platform = FakePlatform()
        val reports = mutableListOf<NativeStreamReport?>()
        val route = NativeDirectRoute(platform, { _, report -> reports += report }, now = { 0L })
        val stats = LongArray(12)
        route.start(48_000, 2, 16)

        platform.onRouted?.invoke(NativeRoutedDevice(7, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "Jack"))
        route.stats(stats)
        assertEquals(0, stats[7])
        assertEquals(true, reports.last()?.routedMatches)

        platform.onRouted?.invoke(NativeRoutedDevice(2, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Speaker"))
        route.stats(stats)
        assertEquals(PureDirectConnection.DEVICE_GONE.toLong(), stats[7])
        assertEquals(false, reports.last()?.routedMatches)
        assertEquals(PureDirectConnection.DEVICE_GONE, route.write(pcm16Frames(4), 0, 16))
    }

    @Test
    fun pollingKeepsQueuedAudioMovingWithoutNewInput() {
        val platform = FakePlatform(acceptBytes = 64)
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        route.start(48_000, 2, 16)
        route.play(true)
        assertEquals(400, route.write(pcm16Frames(100), 0, 400))
        val track = platform.tracks.single()
        assertEquals(64, track.bytes.size())

        route.stats(LongArray(12))
        route.stats(LongArray(12))

        assertEquals(192, track.bytes.size())
    }

    @Test
    fun routingEventFromReplacedTrackIsIgnored() {
        val platform = FakePlatform()
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        val stats = LongArray(12)
        route.start(44_100, 2, 16)
        val previousTrackRouting = checkNotNull(platform.onRouted)
        route.start(96_000, 2, 16)

        previousTrackRouting(NativeRoutedDevice(2, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Speaker"))

        route.stats(stats)
        assertEquals(0, stats[7])
    }

    @Test
    fun drainAfterRouteErrorWritesNothingMore() {
        val platform = FakePlatform(acceptBytes = 64)
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        route.start(48_000, 2, 16)
        route.play(true)
        route.write(pcm16Frames(100), 0, 400)
        val track = platform.tracks.single()
        val sent = track.bytes.size()

        platform.onRouted?.invoke(NativeRoutedDevice(2, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Speaker"))
        route.drain()
        route.stats(LongArray(12))

        assertEquals(sent, track.bytes.size())
        assertFalse(track.stopped)
    }

    @Test
    fun volumeReachesCurrentAndFutureTracks() {
        val platform = FakePlatform()
        val route = NativeDirectRoute(platform, { _, _ -> }, now = { 0L })
        route.setVolume(0.25f)
        route.start(48_000, 2, 16)
        assertEquals(0.25f, platform.tracks.last().gain, 0f)
        route.setVolume(2f)
        assertEquals(1f, platform.tracks.last().gain, 0f)
    }

    @Test
    fun closeReleasesTrackAndClearsPublishedStream() {
        val platform = FakePlatform()
        val reports = mutableListOf<NativeStreamReport?>()
        val route = NativeDirectRoute(platform, { _, report -> reports += report }, now = { 0L })
        route.start(48_000, 2, 16)

        route.close()
        route.close()
        runBlocking { route.awaitClosed() }

        assertTrue(platform.tracks.single().released)
        assertEquals(1, platform.cleared)
        assertNull(reports.last())
        assertEquals(PureDirectConnection.DEVICE_GONE, route.start(48_000, 2, 16))
        route.revoke()
        assertTrue(route.revoked)
        assertFalse(platform.tracks.single().playing)
    }

    @Test
    fun reportSeparatesRequestedObtainedAndHardwareVerification() {
        val device = PureDirectDeviceInfo("LGE", "V60", "timelm", "qcom", "kona", "", "ROM", "13", 33, "2026-01-01")
        val output = PureDirectDac("native:7", "Jack", "", PureDirectPath.NATIVE, AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        val spec = checkNotNull(nativeTrackSpec(96_000, 2, 24, 33))
        val mixed = NativeStreamReport(spec, NativeBitPerfect.NOT_OFFERED, NativeDirectDeclared.DECLARED, 48_000, 7)
        val active = PureDirectState(selected = output, status = PureDirectStatus.REQUESTED, nativeStream = mixed)

        val report = org.json.JSONObject(active.report(device))
        assertEquals(2, report.getInt("schema"))
        assertEquals("NATIVE", report.getString("pathRequested"))
        assertEquals("ANDROID_MIXER_EXPECTED", report.getString("pathObtained"))
        assertEquals("not_performed_by_app", report.getString("hardwareVerification"))
        assertEquals("not_exposed_to_apps", report.getJSONObject("system").getString("audioHal"))
        assertEquals("LIKELY", report.getJSONObject("nativeStream").getString("resampling"))
        assertFalse(report.getBoolean("directActive"))

        val confirmed = active.copy(nativeStream = mixed.copy(bitPerfect = NativeBitPerfect.APPLIED))
        assertEquals("NATIVE_BIT_PERFECT_CONFIRMED_BY_ANDROID", org.json.JSONObject(confirmed.report(device)).getString("pathObtained"))

        val fallback = active.copy(status = PureDirectStatus.FAILED, fallback = PureDirectFallback.UNSUPPORTED_FORMAT)
        val relay = org.json.JSONObject(fallback.report(device))
        assertEquals("RELAY", relay.getString("pathRequested"))
        assertEquals("ANDROID_RELAY", relay.getString("pathObtained"))
        assertEquals("UNSUPPORTED_FORMAT", relay.getString("fallbackReason"))
    }

    private fun pcm16Frames(frames: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames * 2) { buffer.putShort(it.toShort()) }
        buffer.flip()
        return buffer
    }

    private class FakeTrack(private val acceptBytes: Int) : NativePcmTrack {
        val bytes = ByteArrayOutputStream()
        var head = 0
        var playing = false
        var stopped = false
        var released = false
        var gain = 1f

        override val bufferFrames: Int = 1024

        override fun write(buffer: ByteBuffer, size: Int): Int {
            val chunk = ByteArray(minOf(size, acceptBytes))
            buffer.get(chunk)
            bytes.write(chunk)
            return chunk.size
        }

        override fun play() {
            playing = true
            stopped = false
        }

        override fun pause() {
            playing = false
        }

        override fun flush() {
            head = 0
        }

        override fun stop() {
            stopped = true
        }

        override fun headPosition(): Int = head

        override fun underruns(): Int = 0

        override fun setVolume(volume: Float) {
            gain = volume
        }

        override fun routedDevice(): NativeRoutedDevice? = null

        override fun release() {
            released = true
            playing = false
        }
    }

    private class FakePlatform(
        override val sdk: Int = 34,
        private val bitPerfect: NativeBitPerfect = NativeBitPerfect.NOT_OFFERED,
        private val failOpen: Boolean = false,
        private val acceptBytes: Int = Int.MAX_VALUE
    ) : NativeOutputPlatform {
        override val deviceId: Int = 7
        override val deviceType: Int = AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        val tracks = mutableListOf<FakeTrack>()
        val specs = mutableListOf<NativeTrackSpec>()
        var cleared = 0
        var onRouted: ((NativeRoutedDevice?) -> Unit)? = null

        override fun openTrack(spec: NativeTrackSpec, onRouted: (NativeRoutedDevice?) -> Unit): NativePcmTrack {
            if (failOpen) throw UnsupportedOperationException()
            specs += spec
            this.onRouted = onRouted
            return FakeTrack(acceptBytes).also { tracks += it }
        }

        override fun applyBitPerfect(spec: NativeTrackSpec): NativeBitPerfect = bitPerfect

        override fun clearBitPerfect() {
            cleared++
        }

        override fun directDeclared(spec: NativeTrackSpec): NativeDirectDeclared = NativeDirectDeclared.UNKNOWN

        override fun mixerRate(): Int = 48_000
    }
}
