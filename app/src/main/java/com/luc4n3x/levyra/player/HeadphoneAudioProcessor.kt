package com.luc4n3x.levyra.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.luc4n3x.levyra.audio.HeadphoneRenderer
import java.nio.ByteBuffer
import java.nio.ByteOrder

class HeadphoneAudioProcessor : AudioProcessor {
    @Volatile var enabled: Boolean = false
    private var inputFormat = AudioFormat.NOT_SET
    private var pendingFormat = AudioFormat.NOT_SET
    private var renderer: HeadphoneRenderer? = null
    private var compatible = false
    private val frame = ByteArray(8)
    private var pendingBytes = 0
    private var wet = 0f
    private var ended = false
    private var buffer = AudioProcessor.EMPTY_BUFFER
    private var output = AudioProcessor.EMPTY_BUFFER

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0 ||
            inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        pendingFormat = inputAudioFormat
        return if (inputAudioFormat.channelCount <= 2 && inputAudioFormat.sampleRate in 8_000..192_000) {
            AudioFormat(inputAudioFormat.sampleRate, 2, inputAudioFormat.encoding)
        } else {
            inputAudioFormat
        }
    }

    override fun isActive(): Boolean = pendingFormat != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        check(inputFormat != AudioFormat.NOT_SET)
        if (!inputBuffer.hasRemaining()) return
        if (inputBuffer === buffer) buffer = AudioProcessor.EMPTY_BUFFER
        if (!compatible) {
            replaceBuffer(inputBuffer.remaining()).put(inputBuffer).flip()
            return
        }
        val bytesPerSample = if (inputFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameBytes = bytesPerSample * inputFormat.channelCount
        val frames = (pendingBytes + inputBuffer.remaining()) / frameBytes
        val target = replaceBuffer(frames * bytesPerSample * 2)
        if (canPassThrough(inputBuffer, frameBytes)) {
            target.put(inputBuffer).flip()
            return
        }
        if ((enabled || wet > 0f) && renderer == null) renderer = HeadphoneRenderer(inputFormat.sampleRate)
        while (inputBuffer.hasRemaining()) {
            frame[pendingBytes++] = inputBuffer.get()
            if (pendingBytes == frameBytes) {
                pendingBytes = 0
                processFrame(target, bytesPerSample)
            }
        }
        target.flip()
    }

    private fun canPassThrough(inputBuffer: ByteBuffer, frameBytes: Int): Boolean =
        !enabled && wet == 0f && inputFormat.channelCount == 2 && pendingBytes == 0 &&
            inputBuffer.remaining() % frameBytes == 0

    private fun processFrame(target: ByteBuffer, bytesPerSample: Int) {
        val mono = inputFormat.channelCount == 1
        if (renderer == null || !enabled && wet == 0f) {
            target.put(frame, 0, bytesPerSample)
            target.put(frame, if (mono) 0 else bytesPerSample, bytesPerSample)
        } else {
            val left = sample(0, bytesPerSample)
            val right = if (mono) left else sample(bytesPerSample, bytesPerSample)
            writeFrame(target, left, right, bytesPerSample)
        }
    }

    private fun sample(offset: Int, bytes: Int): Float {
        var bits = 0
        for (index in 0 until bytes) bits = bits or ((frame[offset + index].toInt() and 255) shl index * 8)
        return if (bytes == 4) Float.fromBits(bits) else bits.toShort() / 32768f
    }

    private fun writeFrame(target: ByteBuffer, left: Float, right: Float, bytes: Int) {
        val processor = renderer ?: return
        processor.process(left, right)
        val step = 1f / (inputFormat.sampleRate * 0.01f)
        wet = if (enabled) (wet + step).coerceAtMost(1f) else (wet - step).coerceAtLeast(0f)
        writeSample(target, left * (1f - wet) + processor.left * wet, bytes)
        writeSample(target, right * (1f - wet) + processor.right * wet, bytes)
        if (wet == 0f) processor.reset()
    }

    private fun writeSample(target: ByteBuffer, value: Float, bytes: Int) {
        val safe = if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f
        if (bytes == 4) target.putFloat(safe) else target.putShort((safe * 32768f).toInt().coerceIn(-32768, 32767).toShort())
    }

    private fun replaceBuffer(size: Int): ByteBuffer {
        if (buffer.capacity() < size) buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.LITTLE_ENDIAN)
        else buffer.clear()
        output = buffer
        return buffer
    }

    override fun queueEndOfStream() {
        if (ended) return
        ended = true
        pendingBytes = 0
        val processor = renderer ?: return
        if (wet == 0f) return
        val bytes = if (inputFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val target = ByteBuffer.allocateDirect(output.remaining() + processor.tailFrames * bytes * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
        target.put(output)
        repeat(processor.tailFrames) { writeFrame(target, 0f, 0f, bytes) }
        target.flip()
        output = target
    }

    override fun getOutput(): ByteBuffer = output.also { output = AudioProcessor.EMPTY_BUFFER }
    override fun isEnded(): Boolean = ended && !output.hasRemaining()

    override fun flush(streamMetadata: AudioProcessor.StreamMetadata) {
        output = AudioProcessor.EMPTY_BUFFER
        pendingBytes = 0
        wet = 0f
        ended = false
        if (pendingFormat != AudioFormat.NOT_SET) {
            val previousRate = inputFormat.sampleRate
            inputFormat = pendingFormat
            compatible = inputFormat.channelCount <= 2 && inputFormat.sampleRate in 8_000..192_000
            if (!compatible || previousRate != inputFormat.sampleRate) renderer = null
        }
        renderer?.reset()
    }

    override fun reset() {
        pendingFormat = AudioFormat.NOT_SET
        flush(AudioProcessor.StreamMetadata.DEFAULT)
        inputFormat = AudioFormat.NOT_SET
        renderer = null
        compatible = false
        buffer = AudioProcessor.EMPTY_BUFFER
    }
}
