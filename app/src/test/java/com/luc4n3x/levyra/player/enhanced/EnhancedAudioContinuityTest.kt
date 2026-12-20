package com.luc4n3x.levyra.player.enhanced

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhancedAudioContinuityTest {
    private var nowNs = 0L
    private var callCostNs = 0L
    private val processor = EnhancedAudioProcessor(
        timeProvider = TimeProvider { nowNs.also { nowNs += callCostNs } }
    )
    private val source = bandLimitedNoise((WARMUP_BLOCKS + 80) * BLOCK_FRAMES)
    private var block = 0

    @Test
    fun overloadBypassFadesTheAddedBandOutAndBackIn() {
        val before = warmUp()
        callCostNs = OVERLOAD_NS
        var last = before
        repeat(5) { last = nextResidual() }
        assertEquals(EnhancedAudioBypassReason.CPU_OVERLOAD, processor.metricsState.value.bypassReason)

        val fadeOut = nextResidual()
        assertTrue(rms(fadeOut, 0, EDGE) > rms(last, BLOCK_FRAMES - EDGE, BLOCK_FRAMES) * 0.5)
        assertTrue(rms(fadeOut, BLOCK_FRAMES - EDGE, BLOCK_FRAMES) < rms(fadeOut, 0, EDGE) * 0.25)
        assertEquals(0.0, rms(nextResidual(), 0, BLOCK_FRAMES), 0.0)

        callCostNs = 0L
        var fadeIn = nextResidual()
        while (rms(fadeIn, 0, BLOCK_FRAMES) == 0.0) fadeIn = nextResidual()
        assertTrue(rms(fadeIn, 0, EDGE) < rms(fadeIn, BLOCK_FRAMES - EDGE, BLOCK_FRAMES) * 0.25)
    }

    @Test
    fun turningTheEffectOffFadesTheAddedBandOut() {
        val before = warmUp()
        processor.userEnabled = false

        val fadeOut = nextResidual()

        assertTrue(rms(fadeOut, 0, EDGE) > rms(before, BLOCK_FRAMES - EDGE, BLOCK_FRAMES) * 0.5)
        assertEquals(0.0, rms(nextResidual(), 0, BLOCK_FRAMES), 0.0)
    }

    @Test
    fun losslessAudioAfterAnEnhancedTrackStaysUntouchedAndTheNextTrackFadesIn() {
        warmUp()
        processor.isLosslessSource = true

        assertEquals(0.0, rms(nextResidual(), 0, BLOCK_FRAMES), 0.0)
        assertEquals(0.0, rms(nextResidual(), 0, BLOCK_FRAMES), 0.0)

        processor.isLosslessSource = false
        var fadeIn = nextResidual()
        while (rms(fadeIn, 0, BLOCK_FRAMES) == 0.0) fadeIn = nextResidual()
        assertTrue(rms(fadeIn, 0, EDGE) < rms(fadeIn, BLOCK_FRAMES - EDGE, BLOCK_FRAMES) * 0.25)
    }

    @Test
    fun blocksThatFinishWellWithinTheirOwnDurationAreNotOverload() {
        warmUp()
        callCostNs = 8_000_000L
        repeat(10) { nextResidual() }

        assertFalse(processor.metricsState.value.bypassReason == EnhancedAudioBypassReason.CPU_OVERLOAD)
    }

    @Test
    fun nextLosslessTrackReadAheadStaysLosslessAfterTheTransition() {
        val listener = EnhancedAudioSourceFormatListener(processor, "test")
        val flac = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_FLAC).build()
        listener.onAudioInputFormatChanged(eventTime(1L), flac, null)
        listener.onMediaItemTransition(eventTime(1L), null, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        assertTrue(processor.isLosslessSource)

        listener.onAudioInputFormatChanged(eventTime(2L), flac, null)
        listener.onMediaItemTransition(eventTime(2L), null, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        assertTrue(processor.isLosslessSource)

        listener.onMediaItemTransition(eventTime(3L), null, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        assertFalse(processor.isLosslessSource)
    }

    private fun eventTime(sequence: Long): AnalyticsListener.EventTime {
        val period = MediaPeriodId("period-$sequence", sequence)
        return AnalyticsListener.EventTime(0L, Timeline.EMPTY, 0, period, 0L, Timeline.EMPTY, 0, period, 0L, 0L)
    }

    private fun warmUp(): FloatArray {
        processor.configure(AudioFormat(SAMPLE_RATE, 2, C.ENCODING_PCM_FLOAT))
        var residual = FloatArray(0)
        repeat(WARMUP_BLOCKS) { residual = nextResidual() }
        assertTrue(rms(residual, 0, BLOCK_FRAMES) > 1e-4)
        return residual
    }

    private fun nextResidual(): FloatArray {
        val start = block++ * BLOCK_FRAMES
        val input = ByteBuffer.allocateDirect(BLOCK_FRAMES * 8).order(ByteOrder.LITTLE_ENDIAN)
        for (frame in 0 until BLOCK_FRAMES) repeat(2) { input.putFloat(source[start + frame]) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output
        return FloatArray(BLOCK_FRAMES) { frame -> output.getFloat(frame * 8) - source[start + frame] }
    }

    private fun rms(samples: FloatArray, from: Int, to: Int): Double {
        var energy = 0.0
        for (i in from until to) energy += samples[i].toDouble() * samples[i]
        return sqrt(energy / (to - from))
    }

    private fun bandLimitedNoise(frames: Int): FloatArray {
        val random = Random(7L)
        val white = FloatArray(frames + TAPS) { (random.nextGaussian() * 0.15).toFloat() }
        val kernel = DoubleArray(TAPS) { tap ->
            val x = tap - (TAPS - 1) / 2.0
            val cutoff = 2.0 * CUTOFF_HZ / SAMPLE_RATE
            val sinc = if (x == 0.0) cutoff else sin(PI * cutoff * x) / (PI * x)
            val phase = 2.0 * PI * tap / (TAPS - 1)
            sinc * (0.42 - 0.5 * cos(phase) + 0.08 * cos(2.0 * phase))
        }
        return FloatArray(frames) { i ->
            var sum = 0.0
            for (tap in 0 until TAPS) sum += kernel[tap] * white[i + tap]
            sum.toFloat()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val CUTOFF_HZ = 16_000.0
        const val BLOCK_FRAMES = 1_024
        const val WARMUP_BLOCKS = 120
        const val EDGE = 64
        const val TAPS = 513
        const val OVERLOAD_NS = 30_000_000L
    }
}
