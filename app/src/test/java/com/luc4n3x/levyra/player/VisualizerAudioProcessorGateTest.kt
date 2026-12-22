package com.luc4n3x.levyra.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VisualizerAudioProcessorGateTest {
    @Before
    fun resetSharedState() {
        VisualizerAudioProcessor.clearWaveform()
    }

    @After
    fun releaseSharedState() {
        VisualizerAudioProcessor.clearWaveform()
    }

    private fun pcm(): ByteBuffer {
        val pcm = ByteBuffer.allocateDirect(4_096).order(ByteOrder.LITTLE_ENDIAN)
        while (pcm.remaining() >= 2) pcm.putShort(8_000)
        pcm.flip()
        return pcm
    }

    private fun processor(): VisualizerAudioProcessor {
        val processor = VisualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        return processor
    }

    @Test
    fun withoutDemandOrSubscribers_queueInputDoesNotPublishWaveform() {
        val processor = processor()

        processor.queueInput(pcm())

        assertTrue(VisualizerAudioProcessor.waveformState.value.isEmpty())
    }

    @Test
    fun withSubscriber_queueInputPublishesWaveform() = runBlocking {
        val processor = processor()
        val collector = launch(Dispatchers.Unconfined) {
            VisualizerAudioProcessor.waveformState.collect { }
        }
        try {
            processor.queueInput(pcm())
            assertTrue(VisualizerAudioProcessor.waveformState.value.isNotEmpty())
        } finally {
            collector.cancel()
        }
        Unit
    }

    @Test
    fun withWaveformDemand_queueInputPublishesWaveform() {
        val processor = processor()
        VisualizerAudioProcessor.acquireWaveformDemand()
        try {
            processor.queueInput(pcm())
            assertTrue(VisualizerAudioProcessor.waveformState.value.isNotEmpty())
        } finally {
            VisualizerAudioProcessor.releaseWaveformDemand()
        }
    }

    @Test
    fun afterDemandReleased_queueInputPublishesNothingNew() {
        val processor = processor()
        VisualizerAudioProcessor.acquireWaveformDemand()
        try {
            processor.queueInput(pcm())
            VisualizerAudioProcessor.clearWaveform()
        } finally {
            VisualizerAudioProcessor.releaseWaveformDemand()
        }

        processor.queueInput(pcm())

        assertTrue(VisualizerAudioProcessor.waveformState.value.isEmpty())
    }

    @Test
    fun waveformHeldFromAnEndedDemandIsDroppedOnTheNextPacket() {
        val processor = processor()
        VisualizerAudioProcessor.acquireWaveformDemand()
        try {
            processor.queueInput(pcm())
            assertTrue(VisualizerAudioProcessor.waveformState.value.isNotEmpty())
        } finally {
            VisualizerAudioProcessor.releaseWaveformDemand()
        }

        processor.queueInput(pcm())

        assertTrue(VisualizerAudioProcessor.waveformState.value.isEmpty())
    }
}
