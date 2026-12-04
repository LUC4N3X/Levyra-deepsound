package com.luc4n3x.levyra.desktop.player

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine

internal interface PcmOutput : AutoCloseable {
    val writableFrames: Int
    val queuedFrames: Int
    fun write(bytes: ByteArray, offset: Int, length: Int): Int
    fun pause()
    fun resume()
    fun flush()
}

internal object JavaSoundPcmOutput {
    private const val OUTPUT_NAME = "javasound"
    private const val FRAME_BYTES = 4
    private val format = AudioFormat(HeadphonePcmCallback.SAMPLE_RATE.toFloat(), 16, 2, true, false)
    private val lineInfo = DataLine.Info(SourceDataLine::class.java, format)

    fun devices(): List<AudioOutputDevice> = AudioOutputDevice.sanitize(
        mixers().map { info ->
            AudioOutputDevice.create(OUTPUT_NAME, mixerId(info), info.name)
        }
    )

    fun open(deviceId: String): PcmOutput {
        val selection = AudioOutputDevice.fromPersistedId(deviceId)
        val selected = if (selection.outputName == OUTPUT_NAME) {
            mixers().firstOrNull { mixerId(it) == selection.deviceId }
        } else null
        val line = if (selected == null) {
            AudioSystem.getSourceDataLine(format)
        } else {
            AudioSystem.getMixer(selected).getLine(lineInfo) as SourceDataLine
        }
        try {
            line.open(format, HeadphonePcmCallback.SAMPLE_RATE / 20 * FRAME_BYTES)
            line.start()
        } catch (error: Throwable) {
            line.close()
            throw error
        }
        return object : PcmOutput {
            override val writableFrames: Int get() = line.available() / FRAME_BYTES
            override val queuedFrames: Int get() = (line.bufferSize - line.available()).coerceAtLeast(0) / FRAME_BYTES
            override fun write(bytes: ByteArray, offset: Int, length: Int): Int = line.write(bytes, offset, length)
            override fun pause() = line.stop()
            override fun resume() = line.start()
            override fun flush() = line.flush()
            override fun close() {
                line.stop()
                line.flush()
                line.close()
            }
        }
    }

    private fun mixers(): List<Mixer.Info> = AudioSystem.getMixerInfo().filter { info ->
        runCatching { AudioSystem.getMixer(info).isLineSupported(lineInfo) }.getOrDefault(false)
    }

    private fun mixerId(info: Mixer.Info): String = MessageDigest.getInstance("SHA-256")
        .digest(listOf(info.name, info.vendor, info.version, info.description).joinToString("\u001e")
            .toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
