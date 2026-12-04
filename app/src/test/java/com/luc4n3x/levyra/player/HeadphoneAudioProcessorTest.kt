package com.luc4n3x.levyra.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class HeadphoneAudioProcessorTest {
    @Test
    fun backupPreservesOptInAndOldBackupsKeepItOff() {
        val settings = com.luc4n3x.levyra.domain.LevyraAudioSettings(headphoneSpatializationEnabled = true)
        val restored = com.luc4n3x.levyra.data.backupAudioSettingsFromJson(
            com.luc4n3x.levyra.data.backupAudioSettingsToJson(settings)
        )
        assertTrue(restored.headphoneSpatializationEnabled)
        assertFalse(com.luc4n3x.levyra.data.backupAudioSettingsFromJson(org.json.JSONObject()).headphoneSpatializationEnabled)
    }
    @Test
    fun disabledStereoIsBitTransparentAcrossIncompleteInputFrames() {
        val processor = HeadphoneAudioProcessor()
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val bytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        processor.queueInput(ByteBuffer.wrap(bytes.copyOfRange(0, 3)))
        assertEquals(0, processor.output.remaining())
        processor.queueInput(ByteBuffer.wrap(bytes.copyOfRange(3, 8)))
        val output = processor.output
        val result = ByteArray(output.remaining())
        output.get(result)
        assertArrayEquals(bytes, result)
    }

    @Test
    fun sharedEmptyInputBufferIsIgnoredForEveryFormat() {
        for (channels in 1..3) for (enabled in listOf(false, true)) {
            val processor = HeadphoneAudioProcessor().apply { this.enabled = enabled }
            processor.configure(AudioFormat(48_000, channels, C.ENCODING_PCM_16BIT))
            processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
            processor.queueInput(AudioProcessor.EMPTY_BUFFER)
            assertEquals(0, processor.output.remaining())
        }
    }

    @Test
    fun monoProducesTwoEqualChannelsAndDrainFinishes() {
        val processor = HeadphoneAudioProcessor().apply { enabled = true }
        assertEquals(2, processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT)).channelCount)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val input = ByteBuffer.allocate(4_000).order(ByteOrder.LITTLE_ENDIAN)
        repeat(1_000) { input.putFloat(if (it == 0) 0.5f else 0f) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(8_000, output.remaining())
        while (output.hasRemaining()) assertEquals(output.float, output.float, 0.000001f)
        processor.queueEndOfStream()
        val tail = processor.output
        assertTrue(tail.remaining() > 0)
        tail.position(tail.limit())
        assertTrue(processor.isEnded)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        processor.queueInput(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(0f).also { it.flip() })
        val reset = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0f, reset.float, 0f)
        assertEquals(0f, reset.float, 0f)
    }

    @Test
    fun pendingFormatDoesNotCorruptOldOutputAndFlushActivatesTheNewStream() {
        val processor = HeadphoneAudioProcessor()
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val bytes = byteArrayOf(1, 2, 3, 4)
        processor.queueInput(ByteBuffer.wrap(bytes))
        processor.configure(AudioFormat(44_100, 1, C.ENCODING_PCM_FLOAT))
        val output = ByteArray(4)
        processor.output.get(output)
        assertArrayEquals(bytes, output)
        processor.queueEndOfStream()
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        processor.queueInput(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(0.25f).also { it.flip() })
        val mono = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0.25f, mono.float, 0f)
        assertEquals(0.25f, mono.float, 0f)
    }

    @Test
    fun offloadIsBlockedEvenWithEveryOtherEffectDisabled() {
        val settings = com.luc4n3x.levyra.domain.LevyraAudioSettings(
            headphoneSpatializationEnabled = true,
            limiterEnabled = false,
            enhancedAudioEnabled = false
        )
        val inputs = AudioOffloadInputs.from(settings, false, false, 1f, 1f, false, false)
        assertTrue(AudioOffloadPolicy.decide(inputs).blockers.contains(AudioOffloadBlocker.DSP))
    }
}
