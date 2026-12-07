package com.luc4n3x.levyra.player.puredirect

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.os.SystemClock
import java.nio.ByteBuffer
import kotlinx.coroutines.CompletableDeferred

internal enum class NativeBitPerfect { UNSUPPORTED_ANDROID, NOT_OFFERED, REJECTED, APPLIED }
internal enum class NativeDirectDeclared { DECLARED, NOT_DECLARED, UNKNOWN }
internal enum class NativeObtainedPath { BIT_PERFECT, DIRECT_EXPECTED, MIXER_EXPECTED, UNKNOWN }
internal enum class NativeResampling { NONE_VERIFIED, LIKELY, RATE_MATCHES_MIXER, UNKNOWN }

internal data class NativeTrackSpec(
    val rate: Int,
    val channels: Int,
    val sourceBits: Int,
    val encoding: Int,
    val bits: Int
) {
    val frameBytes: Int get() = channels * nativeBytesPerSample(encoding)
}

internal data class NativeRoutedDevice(val id: Int, val type: Int, val name: String)

internal data class NativeMixerOption(val bitPerfect: Boolean, val rate: Int, val encoding: Int, val channels: Int)

internal data class NativeStreamReport(
    val spec: NativeTrackSpec,
    val bitPerfect: NativeBitPerfect,
    val directDeclared: NativeDirectDeclared,
    val mixerRate: Int,
    val requestedDeviceId: Int,
    val routed: NativeRoutedDevice? = null
) {
    val obtained: NativeObtainedPath get() = nativeObtainedPath(bitPerfect, directDeclared, spec.rate, spec.channels)
    val resampling: NativeResampling get() = nativeResampling(obtained, spec.rate, mixerRate)
    val routedMatches: Boolean? get() = routed?.let { it.id == requestedDeviceId }
}

internal interface NativePcmTrack {
    val bufferFrames: Int
    fun write(buffer: ByteBuffer, size: Int): Int
    fun play()
    fun pause()
    fun flush()
    fun stop()
    fun headPosition(): Int
    fun underruns(): Int
    fun setVolume(volume: Float)
    fun routedDevice(): NativeRoutedDevice?
    fun release()
}

internal interface NativeOutputPlatform {
    val sdk: Int
    val deviceId: Int
    val deviceType: Int
    fun openTrack(spec: NativeTrackSpec, onRouted: (NativeRoutedDevice?) -> Unit): NativePcmTrack
    fun applyBitPerfect(spec: NativeTrackSpec): NativeBitPerfect
    fun clearBitPerfect()
    fun directDeclared(spec: NativeTrackSpec): NativeDirectDeclared
    fun mixerRate(): Int
}

internal const val AOSP_MIXED_PCM_MAX_RATE = 192_000
internal const val NATIVE_OUTPUT_ERROR = -5

internal fun nativeBytesPerSample(encoding: Int): Int = when (encoding) {
    AudioFormat.ENCODING_PCM_16BIT -> 2
    AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
    else -> 4
}

internal fun nativeTrackSpec(rate: Int, channels: Int, bits: Int, sdk: Int): NativeTrackSpec? {
    if (rate <= 0 || channels !in 1..8) return null
    val packedIntegers = sdk >= 31
    return when (bits) {
        16 -> NativeTrackSpec(rate, channels, bits, AudioFormat.ENCODING_PCM_16BIT, 16)
        24 -> if (packedIntegers) NativeTrackSpec(rate, channels, bits, AudioFormat.ENCODING_PCM_24BIT_PACKED, 24)
            else NativeTrackSpec(rate, channels, bits, AudioFormat.ENCODING_PCM_FLOAT, 24)
        32 -> if (packedIntegers) NativeTrackSpec(rate, channels, bits, AudioFormat.ENCODING_PCM_32BIT, 32)
            else NativeTrackSpec(rate, channels, bits, AudioFormat.ENCODING_PCM_FLOAT, 24)
        else -> null
    }
}

internal fun nativeObtainedPath(
    bitPerfect: NativeBitPerfect,
    directDeclared: NativeDirectDeclared,
    rate: Int,
    channels: Int
): NativeObtainedPath = when {
    bitPerfect == NativeBitPerfect.APPLIED -> NativeObtainedPath.BIT_PERFECT
    directDeclared == NativeDirectDeclared.NOT_DECLARED -> NativeObtainedPath.MIXER_EXPECTED
    rate <= AOSP_MIXED_PCM_MAX_RATE && channels <= 2 -> NativeObtainedPath.MIXER_EXPECTED
    directDeclared == NativeDirectDeclared.DECLARED -> NativeObtainedPath.DIRECT_EXPECTED
    else -> NativeObtainedPath.UNKNOWN
}

internal fun nativeResampling(path: NativeObtainedPath, rate: Int, mixerRate: Int): NativeResampling = when {
    path == NativeObtainedPath.BIT_PERFECT -> NativeResampling.NONE_VERIFIED
    path == NativeObtainedPath.MIXER_EXPECTED && mixerRate > 0 ->
        if (rate == mixerRate) NativeResampling.RATE_MATCHES_MIXER else NativeResampling.LIKELY
    else -> NativeResampling.UNKNOWN
}

internal fun selectBitPerfect(options: List<NativeMixerOption>, spec: NativeTrackSpec): Int = options.indexOfFirst {
    it.bitPerfect && it.rate == spec.rate && it.encoding == spec.encoding && it.channels == spec.channels
}

internal fun isNativeLoudspeaker(type: Int): Boolean = type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
    type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE || type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE

internal class NativeDirectRoute(
    private val platform: NativeOutputPlatform,
    private val onStream: (NativeDirectRoute, NativeStreamReport?) -> Unit,
    private val now: () -> Long = SystemClock::elapsedRealtime
) : PureDirectPcmRoute {
    private val lock = Any()
    private val closedSignal = CompletableDeferred<Unit>()
    private var track: NativePcmTrack? = null
    private var spec: NativeTrackSpec? = null
    private var report: NativeStreamReport? = null
    private var pending: ByteBuffer? = null
    private var holdBytes = 0
    private var framesToTrack = 0L
    private var head = 0L
    private var lastRawHead = 0L
    private var headWraps = 0L
    private var draining = false
    private var stopIssued = false
    private var stopAtMs = 0L
    private var stopHead = 0L
    private var pausedAtMs = 0L
    private var ended = false
    private var error = 0
    private var playing = false
    private var volume = 1f
    private var closed = false
    private var trackGeneration = 0

    override val path: PureDirectPath get() = PureDirectPath.NATIVE
    override val profiles: List<PureDirectProfile> get() = emptyList()
    override val acceptsFloat: Boolean get() = true

    @Volatile
    override var revoked = false
        private set

    override fun revoke() {
        revoked = true
    }

    override fun supports(rate: Int, channels: Int, bits: Int): Boolean =
        nativeTrackSpec(rate, channels, bits, platform.sdk) != null

    override fun start(rate: Int, channels: Int, bits: Int): Int {
        val published: NativeStreamReport?
        val result = synchronized(lock) {
            if (closed || revoked) return PureDirectConnection.DEVICE_GONE
            val next = nativeTrackSpec(rate, channels, bits, platform.sdk)
                ?: return PureDirectConnection.UNSUPPORTED
            resetStream()
            holdBytes = 0
            error = 0
            val current = track
            if (current == null || spec != next) {
                releaseTrack()
                val bitPerfect = platform.applyBitPerfect(next)
                val generation = ++trackGeneration
                val opened = try {
                    platform.openTrack(next) { device -> onRouted(generation, device) }
                } catch (_: IllegalArgumentException) {
                    null
                } catch (_: UnsupportedOperationException) {
                    null
                } catch (_: IllegalStateException) {
                    null
                }
                if (opened == null) {
                    platform.clearBitPerfect()
                    return PureDirectConnection.UNSUPPORTED
                }
                opened.setVolume(volume)
                track = opened
                spec = next
                report = NativeStreamReport(
                    spec = next,
                    bitPerfect = bitPerfect,
                    directDeclared = platform.directDeclared(next),
                    mixerRate = platform.mixerRate(),
                    requestedDeviceId = platform.deviceId
                )
            }
            ensurePending(next)
            if (playing) startTrack()
            published = report
            next.bits
        }
        onStream(this, published)
        return result
    }

    override fun play(playing: Boolean) {
        var routedNow: NativeRoutedDevice? = null
        var generation = 0
        synchronized(lock) {
            this.playing = playing
            val current = track ?: return
            if (playing) {
                if (stopIssued && pausedAtMs != 0L) stopAtMs += now() - pausedAtMs
                pausedAtMs = 0L
                if (!ended) startTrack()
                if (report?.routed == null) {
                    routedNow = runCatching { current.routedDevice() }.getOrNull()
                    generation = trackGeneration
                }
            } else {
                if (stopIssued) pausedAtMs = now()
                runTrack { current.pause() }
            }
        }
        routedNow?.let { onRouted(generation, it) }
    }

    override fun setPadding(frames: Int): Boolean {
        synchronized(lock) {
            val current = spec ?: return false
            holdBytes = frames.coerceIn(0, current.rate) * current.frameBytes
            ensurePending(current)
            return true
        }
    }

    override fun write(buffer: ByteBuffer, offset: Int, size: Int): Int {
        synchronized(lock) {
            val current = track ?: return PureDirectConnection.DEVICE_GONE
            val format = spec ?: return PureDirectConnection.DEVICE_GONE
            if (error != 0) return error
            if (!flushExcess(current, format, holdBytes)) return error
            val staging = checkNotNull(pending)
            staging.compact()
            val consumed = copyInput(buffer, offset, size, format, staging)
            staging.flip()
            flushExcess(current, format, holdBytes)
            return if (error != 0) error else consumed
        }
    }

    override fun drain() {
        synchronized(lock) {
            draining = true
            progressDrain()
        }
    }

    override fun stop() {
        synchronized(lock) {
            track?.let { current ->
                runTrack {
                    current.pause()
                    current.flush()
                }
            }
            resetStream()
        }
    }

    override fun stats(output: LongArray) {
        synchronized(lock) {
            output.fill(0)
            val current = track
            val format = spec
            if (current == null || format == null) {
                output[7] = error.toLong()
                return
            }
            advanceStream(current, format)
            output[0] = if (ended) framesToTrack else head.coerceAtMost(framesToTrack)
            output[2] = current.underruns().toLong()
            output[5] = (framesToTrack - output[0]).coerceAtLeast(0) +
                checkNotNull(pending).remaining() / format.frameBytes
            output[6] = current.bufferFrames.toLong()
            output[7] = error.toLong()
            output[8] = 1
            output[11] = if (ended) 1 else 0
        }
    }

    private fun advanceStream(current: NativePcmTrack, format: NativeTrackSpec) {
        if (draining && !stopIssued) {
            progressDrain()
        } else if (!stopIssued && error == 0) {
            flushExcess(current, format, holdBytes)
        }
        updateHead(current)
        if (!stopIssued || ended) return
        val remaining = (framesToTrack - stopHead).coerceAtLeast(0)
        val expectedMs = remaining * 1000 / format.rate + END_MARGIN_MS
        ended = head >= framesToTrack || (playing && pausedAtMs == 0L && now() - stopAtMs >= expectedMs)
    }

    override fun setVolume(volume: Float) {
        synchronized(lock) {
            val gain = volume.coerceIn(0f, 1f)
            this.volume = gain
            track?.let { current -> runTrack { current.setVolume(gain) } }
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            releaseTrack()
            platform.clearBitPerfect()
            pending = null
        }
        onStream(this, null)
        closedSignal.complete(Unit)
    }

    override suspend fun awaitClosed() = closedSignal.await()

    private fun onRouted(generation: Int, device: NativeRoutedDevice?) {
        val published = synchronized(lock) {
            if (generation != trackGeneration || track == null) return
            val current = report ?: return
            if (device != null && device.id != platform.deviceId && isNativeLoudspeaker(device.type) &&
                !isNativeLoudspeaker(platform.deviceType)
            ) {
                error = PureDirectConnection.DEVICE_GONE
            }
            report = current.copy(routed = device)
            report
        }
        onStream(this, published)
    }

    private fun startTrack() {
        val current = track ?: return
        runTrack { current.play() }
    }

    private inline fun runTrack(action: () -> Unit) {
        try {
            action()
        } catch (_: IllegalStateException) {
            if (error == 0) error = NATIVE_OUTPUT_ERROR
        }
    }

    private fun progressDrain() {
        val current = track ?: return
        val format = spec ?: return
        if (stopIssued || !playing || error != 0) return
        if (!flushExcess(current, format, holdBytes)) return
        checkNotNull(pending).clear().flip()
        updateHead(current)
        stopHead = head
        stopAtMs = now()
        stopIssued = true
        runTrack { current.stop() }
    }

    private fun flushExcess(current: NativePcmTrack, format: NativeTrackSpec, keepBytes: Int): Boolean {
        val staging = pending ?: return false
        val excess = staging.remaining() - keepBytes
        if (excess <= 0) return true
        val originalLimit = staging.limit()
        staging.limit(staging.position() + excess)
        val written = try {
            current.write(staging, excess)
        } catch (_: IllegalStateException) {
            NATIVE_OUTPUT_ERROR
        }
        staging.limit(originalLimit)
        if (written < 0) {
            if (error == 0) error = NATIVE_OUTPUT_ERROR
            return false
        }
        val aligned = written - written % format.frameBytes
        staging.position(staging.position() - (written - aligned))
        framesToTrack += aligned / format.frameBytes
        return aligned == excess
    }

    private fun copyInput(buffer: ByteBuffer, offset: Int, size: Int, format: NativeTrackSpec, staging: ByteBuffer): Int {
        val inputSampleBytes = format.sourceBits / 8
        val inputFrameBytes = inputSampleBytes * format.channels
        val frames = minOf(size / inputFrameBytes, staging.remaining() / format.frameBytes)
        if (frames <= 0) return 0
        val bytes = frames * inputFrameBytes
        if (format.encoding != AudioFormat.ENCODING_PCM_FLOAT) {
            val originalLimit = buffer.limit()
            val originalPosition = buffer.position()
            buffer.limit(offset + bytes).position(offset)
            staging.put(buffer)
            buffer.limit(originalLimit).position(originalPosition)
            return bytes
        }
        var index = offset
        repeat(frames * format.channels) {
            val sample = if (inputSampleBytes == 3) {
                (buffer.get(index).toInt() and 0xff) or ((buffer.get(index + 1).toInt() and 0xff) shl 8) or
                    (buffer.get(index + 2).toInt() shl 16)
            } else {
                (buffer.get(index).toInt() and 0xff) or ((buffer.get(index + 1).toInt() and 0xff) shl 8) or
                    ((buffer.get(index + 2).toInt() and 0xff) shl 16) or (buffer.get(index + 3).toInt() shl 24)
            }
            val value = if (inputSampleBytes == 3) sample / PCM24_SCALE else (sample / PCM32_SCALE).toFloat()
            putLittleEndian(staging, java.lang.Float.floatToRawIntBits(value))
            index += inputSampleBytes
        }
        return bytes
    }

    private fun putLittleEndian(target: ByteBuffer, bits: Int) {
        target.put(bits.toByte()).put((bits shr 8).toByte()).put((bits shr 16).toByte()).put((bits shr 24).toByte())
    }

    private fun updateHead(current: NativePcmTrack) {
        val raw = current.headPosition().toLong() and 0xffffffffL
        if (raw < lastRawHead && lastRawHead - raw > HALF_RANGE) headWraps++
        lastRawHead = raw
        head = maxOf(head, (headWraps shl 32) + raw)
    }

    private fun ensurePending(format: NativeTrackSpec) {
        val capacity = holdBytes + STAGING_FRAMES * format.frameBytes
        val current = pending
        if (current != null && current.capacity() >= capacity) return
        val next = ByteBuffer.allocateDirect(capacity)
        if (current != null) next.put(current)
        next.flip()
        pending = next
    }

    private fun resetStream() {
        pending?.clear()?.flip()
        framesToTrack = 0
        head = 0
        lastRawHead = 0
        headWraps = 0
        draining = false
        stopIssued = false
        stopAtMs = 0
        stopHead = 0
        pausedAtMs = 0
        ended = false
    }

    private fun releaseTrack() {
        val current = track ?: return
        track = null
        spec = null
        runCatching { current.release() }
    }

    private companion object {
        const val STAGING_FRAMES = 4096
        const val END_MARGIN_MS = 250L
        const val HALF_RANGE = 0x80000000L
        const val PCM24_SCALE = 8_388_608f
        const val PCM32_SCALE = 2_147_483_648.0
    }
}
