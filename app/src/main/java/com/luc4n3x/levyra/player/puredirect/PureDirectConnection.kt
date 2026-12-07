package com.luc4n3x.levyra.player.puredirect

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.annotation.Keep
import androidx.media3.common.C
import androidx.media3.common.Format
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred

@Keep
internal object PureDirectNative {
    val loaded by lazy {
        try {
            System.loadLibrary("levyra_puredirect")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    external fun duplicate(descriptor: Int): Long
    external fun discover(handle: Long, descriptors: ByteArray): Int
    external fun profiles(handle: Long): IntArray?
    external fun testRate(handle: Long, rate: Int, channels: Int, bits: Int): Int
    external fun start(handle: Long, rate: Int, channels: Int, bits: Int): Int
    external fun write(handle: Long, buffer: ByteBuffer, offset: Int, size: Int): Int
    external fun play(handle: Long, playing: Boolean)
    external fun setPadding(handle: Long, frames: Int): Boolean
    external fun drain(handle: Long)
    external fun stop(handle: Long)
    external fun stats(handle: Long, output: LongArray)
    external fun volume(handle: Long): IntArray?
    external fun setVolume(handle: Long, volume: Int): Int
    external fun close(handle: Long)
}

internal data class PureDirectRateRange(val minimum: Int, val maximum: Int, val resolution: Int) {
    operator fun contains(rate: Int): Boolean =
        rate in minimum..maximum && (resolution == 0 || (rate - minimum) % resolution == 0)
}

internal data class PureDirectProfile(
    val audioClass: Int,
    val channels: Int,
    val bits: Int,
    val subslotBits: Int,
    val maximumRate: Int,
    val rates: List<PureDirectRateRange>
) {
    fun supports(rate: Int, sourceChannels: Int, sourceBits: Int): Boolean =
        sourceBits in 1..bits && channels == sourceChannels && rate <= maximumRate && rates.any { rate in it }
}

internal data class PureDirectVolume(val minimum: Int, val maximum: Int, val step: Int, val current: Int)

internal data class PureDirectMetrics(
    val frames: Long,
    val packets: Long,
    val underruns: Long,
    val timeouts: Long,
    val rejectedFeedback: Long,
    val bufferedFrames: Long,
    val targetFrames: Long,
    val error: Int,
    val configured: Boolean,
    val feedbackLocked: Boolean,
    val pcmVerified: Boolean,
    val ended: Boolean,
    val feedbackRequired: Boolean,
    val hardwareVolume: Boolean
)

internal enum class PureDirectPath { USB, NATIVE, RELAY }

internal interface PureDirectPcmRoute : AutoCloseable {
    val path: PureDirectPath get() = PureDirectPath.USB
    val profiles: List<PureDirectProfile>
    val revoked: Boolean
    val acceptsFloat: Boolean get() = false
    fun supports(rate: Int, channels: Int, bits: Int): Boolean = profiles.any { it.supports(rate, channels, bits) }
    fun revoke() {}
    fun start(rate: Int, channels: Int, bits: Int): Int
    fun play(playing: Boolean)
    fun setPadding(frames: Int): Boolean
    fun write(buffer: ByteBuffer, offset: Int, size: Int): Int
    fun drain()
    fun stop()
    fun stats(output: LongArray)
    fun setVolume(volume: Float) {}
    suspend fun awaitClosed() {}
}

internal class PureDirectConnection private constructor(
    private var handle: Long,
    override val profiles: List<PureDirectProfile>
) : PureDirectPcmRoute {
    private val lifecycle = Any()
    private val closed = CompletableDeferred<Unit>()
    private var uses = 0
    private var closing = false

    @Volatile
    override var revoked = false
        private set

    override fun revoke() {
        revoked = true
    }

    inline fun <T> call(closed: T, action: (Long) -> T): T {
        val current = synchronized(lifecycle) {
            if (closing || handle == 0L) return closed
            ++uses
            handle
        }
        try {
            return action(current)
        } finally {
            val toClose = synchronized(lifecycle) {
                --uses
                takeClosedHandle()
            }
            if (toClose != 0L) closeNative(toClose)
        }
    }

    override fun start(rate: Int, channels: Int, bits: Int): Int =
        call(DEVICE_GONE) { PureDirectNative.start(it, rate, channels, bits) }

    override fun play(playing: Boolean) = call(Unit) { PureDirectNative.play(it, playing) }

    override fun setPadding(frames: Int): Boolean = call(false) { PureDirectNative.setPadding(it, frames) }

    override fun write(buffer: ByteBuffer, offset: Int, size: Int): Int =
        call(DEVICE_GONE) { PureDirectNative.write(it, buffer, offset, size) }

    override fun drain() = call(Unit, PureDirectNative::drain)

    override fun stop() = call(Unit, PureDirectNative::stop)

    override fun stats(output: LongArray) = call(Unit) { PureDirectNative.stats(it, output) }

    override fun close() {
        val toClose = synchronized(lifecycle) {
            closing = true
            takeClosedHandle()
        }
        if (toClose != 0L) closeNative(toClose)
    }

    override suspend fun awaitClosed() = closed.await()

    private fun closeNative(handle: Long) {
        releaseExecutor.execute {
            try {
                PureDirectNative.close(handle)
            } finally {
                closed.complete(Unit)
            }
        }
    }

    private fun takeClosedHandle(): Long {
        if (!closing || uses != 0) return 0L
        val current = handle
        handle = 0
        return current
    }

    companion object {
        const val RETRY = -11
        const val DEVICE_GONE = -19
        private val releaseExecutor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "LevyraPureDirectRelease").apply { isDaemon = true }
        }
        const val UNSUPPORTED = -95
        const val INVALID = -22

        fun open(manager: UsbManager, device: UsbDevice): Result<PureDirectConnection> = runCatching {
            var handle = 0L
            try {
                val connection = manager.openDevice(device) ?: throw PureDirectUsbException(DEVICE_GONE)
                val descriptors = try {
                    val raw = connection.rawDescriptors ?: throw PureDirectUsbException(INVALID)
                    handle = PureDirectNative.duplicate(connection.fileDescriptor)
                    raw
                } finally {
                    connection.close()
                }
                if (handle == 0L) throw PureDirectUsbException(DEVICE_GONE)
                val result = PureDirectNative.discover(handle, descriptors)
                if (result != 0) throw PureDirectUsbException(result)
                val rawProfiles = PureDirectNative.profiles(handle) ?: throw PureDirectUsbException(INVALID)
                val profiles = decodeProfiles(rawProfiles)
                if (profiles.isEmpty()) throw PureDirectUsbException(UNSUPPORTED)
                PureDirectConnection(handle, profiles).also { handle = 0 }
            } finally {
                if (handle != 0L) PureDirectNative.close(handle)
            }
        }

        private fun decodeProfiles(values: IntArray): List<PureDirectProfile> = buildList {
            var index = 1
            while (index + 6 <= values.size) {
                val audioClass = values[index++]
                val channels = values[index++]
                val bits = values[index++]
                val subslotBits = values[index++]
                val maximumRate = values[index++]
                val count = values[index++]
                check(count in 1..64 && count * 3 <= values.size - index)
                val rates = List(count) {
                    PureDirectRateRange(values[index++], values[index++], values[index++])
                }
                add(PureDirectProfile(audioClass, channels, bits, subslotBits, maximumRate, rates))
            }
            check(index == values.size)
        }
    }
}

internal class PureDirectUsbException(val errno: Int) : Exception("USB audio error $errno")

internal fun Format.pureDirectBits(): Int = when (pcmEncoding) {
    C.ENCODING_PCM_16BIT -> 16
    C.ENCODING_PCM_24BIT -> 24
    C.ENCODING_PCM_32BIT -> 32
    else -> 0
}

internal fun floatToPcm24(value: Float): Int {
    if (value.isNaN()) return 0
    return Math.rint(value.toDouble() * 8_388_608.0).coerceIn(-8_388_608.0, 8_388_607.0).toInt()
}

internal fun LongArray.pureDirectMetrics() = PureDirectMetrics(
    frames = this[0], packets = this[1], underruns = this[2], timeouts = this[3],
    rejectedFeedback = this[4], bufferedFrames = this[5], targetFrames = this[6],
    error = this[7].toInt(), configured = this[8] != 0L, feedbackLocked = this[9] != 0L,
    pcmVerified = this[10] != 0L, ended = this[11] != 0L, feedbackRequired = this[12] != 0L,
    hardwareVolume = this[13] != 0L
)
