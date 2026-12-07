package com.luc4n3x.levyra.player.puredirect

import android.media.AudioDeviceInfo
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.Clock
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioSink
import java.nio.ByteBuffer

internal class PureDirectSink(
    private val standard: AudioSink,
    private val update: (PureDirectPcmRoute, Format?, Int, PureDirectMetrics?) -> Unit,
    private val failed: (PureDirectPcmRoute, Int) -> Unit,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime
) : AudioSink by standard {
    @Volatile
    private var route: PureDirectPcmRoute? = null
    private var activeFormat: Format? = null
    private var config: AudioSink.AudioSinkConfig? = null
    private var listener: AudioSink.Listener? = null
    private val stats = LongArray(14)
    private var effectiveBits = 0
    private var streamStarted = false
    private var playing = false
    private var ending = false
    private var errorReported = false
    private var discontinuity = false
    private var announcedPosition = false
    private var startUs = AudioSink.CURRENT_POSITION_NOT_SET
    private var writtenFrames = 0L
    private var delayFrames = 0
    private var lastUnderruns = 0L
    private var lastFeedMs = 0L
    private var lastUpdateMs = 0L
    private var applyEncoderDelay = true
    private var scratch: ByteBuffer? = null
    private var volume = 1f

    fun select(connection: PureDirectPcmRoute?) {
        val previous = route
        if (previous === connection) return
        if (previous != null) {
            clearStream(previous)
            previous.close()
        } else {
            standard.reset()
        }
        route = connection
        connection?.setVolume(volume)
        config = null
        applyEncoderDelay = true
        errorReported = false
    }

    override fun setListener(listener: AudioSink.Listener) {
        this.listener = listener
        standard.setListener(listener)
    }

    override fun setPlayerId(playerId: PlayerId?) = standard.setPlayerId(playerId)

    override fun setClock(clock: Clock) = standard.setClock(clock)

    override fun getAudioCapabilities(): AudioCapabilities? = standard.audioCapabilities

    override fun setPreferredDevice(audioDeviceInfo: AudioDeviceInfo?) = standard.setPreferredDevice(audioDeviceInfo)

    override fun setVirtualDeviceId(virtualDeviceId: Int) = standard.setVirtualDeviceId(virtualDeviceId)

    @RequiresApi(29)
    override fun setOffloadMode(offloadMode: Int) = standard.setOffloadMode(offloadMode)

    @RequiresApi(29)
    override fun setOffloadDelayPadding(delayInFrames: Int, paddingInFrames: Int) =
        standard.setOffloadDelayPadding(delayInFrames, paddingInFrames)

    override fun setAudioOutputProvider(audioOutputProvider: AudioOutputProvider) =
        standard.setAudioOutputProvider(audioOutputProvider)

    override fun setVolume(volume: Float) {
        this.volume = volume
        standard.setVolume(volume)
        route?.setVolume(volume)
    }

    override fun getFormatSupport(format: Format): Int = if (route == null) {
        standard.getFormatSupport(format)
    } else if (format.sampleMimeType == MimeTypes.AUDIO_RAW && routeBits(format) != 0) {
        AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
    } else {
        AudioSink.SINK_FORMAT_UNSUPPORTED
    }

    override fun supportsFormat(format: Format): Boolean =
        getFormatSupport(format) != AudioSink.SINK_FORMAT_UNSUPPORTED

    override fun getFormatOffloadSupport(format: Format): AudioOffloadSupport =
        if (route == null) standard.getFormatOffloadSupport(format) else AudioOffloadSupport.DEFAULT_UNSUPPORTED

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val connection = route ?: return standard.configure(audioSinkConfig)
        val format = audioSinkConfig.format
        val mapping = audioSinkConfig.outputChannelMapping
        val validMapping = mapping == null ||
            (mapping.length() == format.channelCount && (0 until mapping.length()).all { mapping[it] == it })
        if (!validMapping || !supportsFormat(format) ||
            !connection.supports(format.sampleRate, format.channelCount, routeBits(format))
        ) {
            reportError(connection, PureDirectConnection.UNSUPPORTED)
            throw AudioSink.ConfigurationException(PureDirectUsbException(PureDirectConnection.UNSUPPORTED), format)
        }
        if (config?.mediaPeriodId != audioSinkConfig.mediaPeriodId) applyEncoderDelay = true
        config = audioSinkConfig
    }

    override fun play() {
        val connection = route ?: return standard.play()
        playing = true
        announcedPosition = false
        connection.play(true)
    }

    override fun pause() {
        val connection = route ?: return standard.pause()
        playing = false
        connection.play(false)
    }

    override fun handleDiscontinuity() {
        if (route == null) standard.handleDiscontinuity() else discontinuity = true
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val connection = route ?: return standard.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        val format = config?.format ?: return false
        if (connection.revoked) throwWriteError(connection, format, PureDirectConnection.DEVICE_GONE)
        if (!finishPreviousFormat(connection, format)) return false
        if (!streamStarted && !startStream(connection, format)) return false
        applyFormat(connection, format)
        val frameSize = inputFrameSize(format)
        if (buffer.remaining() % frameSize != 0) {
            throwWriteError(connection, format, PureDirectConnection.INVALID)
        }
        val trimmed = minOf(delayFrames, buffer.remaining() / frameSize)
        delayFrames -= trimmed
        buffer.position(buffer.position() + trimmed * frameSize)
        if (!buffer.hasRemaining()) return true
        poll(connection)
        if (stats[7] != 0L) throwWriteError(connection, format, stats[7].toInt())
        updateStartTime(format, presentationTimeUs, trimmed)
        writeBuffer(connection, format, buffer, frameSize)
        return !buffer.hasRemaining()
    }

    private fun finishPreviousFormat(connection: PureDirectPcmRoute, format: Format): Boolean {
        val current = activeFormat ?: return true
        if (current.samePcm(format)) return true
        playToEndOfStream()
        if (!isEnded()) return false
        clearStream(connection)
        return true
    }

    private fun applyFormat(connection: PureDirectPcmRoute, format: Format) {
        if (activeFormat === format && !applyEncoderDelay) return
        if (applyEncoderDelay || activeFormat == null) {
            val set = connection.setPadding(format.encoderPadding)
            if (!set) throwWriteError(connection, format, PureDirectConnection.INVALID)
            delayFrames = if (applyEncoderDelay) format.encoderDelay else 0
        }
        activeFormat = format
        applyEncoderDelay = false
    }

    private fun updateStartTime(format: Format, presentationTimeUs: Long, trimmed: Int) {
        if (startUs != AudioSink.CURRENT_POSITION_NOT_SET && !discontinuity) return
        val trimmedUs = framesToUs(trimmed.toLong(), format.sampleRate)
        startUs = (presentationTimeUs + trimmedUs).coerceAtLeast(0) - framesToUs(writtenFrames, format.sampleRate)
        if (discontinuity) listener?.onPositionDiscontinuity()
        discontinuity = false
    }

    private fun writeBuffer(connection: PureDirectPcmRoute, format: Format, buffer: ByteBuffer, frameSize: Int) {
        val result = if (format.pcmEncoding == C.ENCODING_PCM_FLOAT) {
            writeFloat(connection, format, buffer, frameSize)
        } else {
            write(connection, buffer, frameSize)
        }
        if (result < 0) throwWriteError(connection, format, result)
        if (result > 0) {
            buffer.position(buffer.position() + result)
            writtenFrames += result / frameSize
            lastFeedMs = elapsedRealtime()
        }
    }

    override fun playToEndOfStream() {
        val connection = route ?: return standard.playToEndOfStream()
        if (!streamStarted) return
        if (!ending) {
            ending = true
            connection.drain()
        }
        poll(connection)
        val format = activeFormat ?: return
        if (stats[7] != 0L) throwWriteError(connection, format, stats[7].toInt())
    }

    override fun isEnded(): Boolean {
        val connection = route ?: return standard.isEnded
        if (!streamStarted) return true
        poll(connection)
        return ending && stats[11] != 0L
    }

    override fun hasPendingData(): Boolean {
        val connection = route ?: return standard.hasPendingData()
        if (!streamStarted) return false
        poll(connection)
        return stats[7] == 0L && stats[11] == 0L && writtenFrames > stats[0]
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val connection = route ?: return standard.getCurrentPositionUs(sourceEnded)
        val format = activeFormat ?: return AudioSink.CURRENT_POSITION_NOT_SET
        if (startUs == AudioSink.CURRENT_POSITION_NOT_SET) return startUs
        poll(connection)
        val progress = framesToUs(stats[0].coerceAtMost(writtenFrames), format.sampleRate)
        if (playing && !announcedPosition && progress > 0) {
            announcedPosition = true
            listener?.onPositionAdvancing(System.currentTimeMillis() - progress / 1000)
        }
        return startUs + progress
    }

    override fun getAudioTrackBufferSizeUs(): Long =
        if (route == null) standard.audioTrackBufferSizeUs else activeFormat?.let {
            framesToUs(stats[6], it.sampleRate)
        } ?: 0L

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        standard.playbackParameters = playbackParameters
    }

    override fun getPlaybackParameters(): PlaybackParameters =
        if (route == null) standard.playbackParameters else PlaybackParameters.DEFAULT

    override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {
        standard.setSkipSilenceEnabled(skipSilenceEnabled)
    }

    override fun getSkipSilenceEnabled(): Boolean = route == null && standard.skipSilenceEnabled

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        standard.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }

    override fun flush() {
        val connection = route ?: return standard.flush()
        clearStream(connection)
        applyEncoderDelay = false
    }

    override fun reset() {
        val connection = route ?: return standard.reset()
        clearStream(connection)
        config = null
        playing = false
        applyEncoderDelay = true
    }

    override fun release() {
        select(null)
        standard.release()
    }

    private fun startStream(connection: PureDirectPcmRoute, format: Format): Boolean {
        val bits = connection.start(format.sampleRate, format.channelCount, routeBits(format))
        if (bits == PureDirectConnection.RETRY) return false
        if (bits <= 0) throwWriteError(connection, format, bits)
        effectiveBits = bits
        streamStarted = true
        if (playing) connection.play(true)
        return true
    }

    private fun clearStream(connection: PureDirectPcmRoute) {
        if (streamStarted) connection.stop()
        update(connection, null, 0, null)
        streamStarted = false
        ending = false
        discontinuity = false
        announcedPosition = false
        startUs = AudioSink.CURRENT_POSITION_NOT_SET
        writtenFrames = 0
        delayFrames = 0
        activeFormat = null
        scratch = null
        stats.fill(0)
        lastUnderruns = 0
        lastUpdateMs = 0
    }

    private fun poll(connection: PureDirectPcmRoute) {
        connection.stats(stats)
        val now = elapsedRealtime()
        if (stats[7] != 0L) reportError(connection, stats[7].toInt())
        if (now - lastUpdateMs >= 250 && activeFormat != null) {
            lastUpdateMs = now
            update(connection, activeFormat, effectiveBits, stats.pureDirectMetrics())
        }
        if (stats[2] > lastUnderruns && activeFormat != null) {
            val format = checkNotNull(activeFormat)
            val bytes = stats[6].toInt() * format.channelCount * (routeBits(format) / 8)
            listener?.onUnderrun(bytes, audioTrackBufferSizeUs / 1000, now - lastFeedMs)
            lastUnderruns = stats[2]
        }
    }

    private fun write(connection: PureDirectPcmRoute, buffer: ByteBuffer, frameSize: Int): Int {
        if (buffer.isDirect) {
            return connection.write(buffer, buffer.position(), buffer.remaining())
        }
        val copy = scratch ?: ByteBuffer.allocateDirect(64 * 1024).also { scratch = it }
        val size = minOf(buffer.remaining(), copy.capacity() / frameSize * frameSize)
        val originalLimit = buffer.limit()
        val originalPosition = buffer.position()
        buffer.limit(originalPosition + size)
        copy.clear()
        copy.put(buffer)
        buffer.limit(originalLimit)
        buffer.position(originalPosition)
        return connection.write(copy, 0, size)
    }

    private fun writeFloat(connection: PureDirectPcmRoute, format: Format, buffer: ByteBuffer, frameSize: Int): Int {
        val outputFrameSize = format.channelCount * 3
        val copy = scratch ?: ByteBuffer.allocateDirect(64 * 1024).also { scratch = it }
        val frames = minOf(buffer.remaining() / frameSize, copy.capacity() / outputFrameSize)
        copy.clear()
        var index = buffer.position()
        repeat(frames * format.channelCount) {
            val bits = (buffer.get(index).toInt() and 0xff) or ((buffer.get(index + 1).toInt() and 0xff) shl 8) or
                ((buffer.get(index + 2).toInt() and 0xff) shl 16) or (buffer.get(index + 3).toInt() shl 24)
            val sample = floatToPcm24(java.lang.Float.intBitsToFloat(bits))
            copy.put(sample.toByte()).put((sample shr 8).toByte()).put((sample shr 16).toByte())
            index += 4
        }
        copy.flip()
        val written = connection.write(copy, 0, copy.limit())
        return if (written < 0) written else written / outputFrameSize * frameSize
    }

    private fun routeBits(format: Format): Int = format.pureDirectBits().takeIf { it != 0 }
        ?: if (format.pcmEncoding == C.ENCODING_PCM_FLOAT && route?.acceptsFloat == true) 24 else 0

    private fun inputFrameSize(format: Format): Int =
        format.channelCount * if (format.pcmEncoding == C.ENCODING_PCM_FLOAT) 4 else format.pureDirectBits() / 8

    private fun reportError(connection: PureDirectPcmRoute, error: Int) {
        if (errorReported) return
        errorReported = true
        failed(connection, error)
    }

    private fun throwWriteError(connection: PureDirectPcmRoute, format: Format, error: Int): Nothing {
        reportError(connection, error)
        val failure = AudioSink.WriteException(error, format, false).apply {
            initCause(PureDirectUsbException(error))
        }
        listener?.onAudioSinkError(failure)
        throw failure
    }

    private fun Format.samePcm(other: Format) =
        sampleRate == other.sampleRate && channelCount == other.channelCount && pcmEncoding == other.pcmEncoding

    private fun framesToUs(frames: Long, sampleRate: Int) = frames * 1_000_000L / sampleRate
}
