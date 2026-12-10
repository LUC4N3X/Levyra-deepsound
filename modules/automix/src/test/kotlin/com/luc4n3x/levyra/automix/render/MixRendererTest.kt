package com.luc4n3x.levyra.automix.render

import com.luc4n3x.levyra.automix.Fixtures
import com.luc4n3x.levyra.automix.plan.DeckAutomation
import com.luc4n3x.levyra.automix.plan.Envelope
import com.luc4n3x.levyra.automix.plan.LoopSpec
import com.luc4n3x.levyra.automix.plan.TrackMapping
import com.luc4n3x.levyra.automix.plan.TransitionPlan
import com.luc4n3x.levyra.automix.plan.TransitionStyle
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MixRendererTest {
    private val rate = Fixtures.RATE

    private fun deck(fader: Float) = DeckAutomation(
        Envelope.constant(fader),
        Envelope.constant(0f),
        Envelope.constant(20f),
        Envelope.constant(20_000f)
    )

    private fun plan(
        cue: Double,
        outMapping: TrackMapping,
        inMapping: TrackMapping,
        outFader: Float,
        inFader: Float,
        outEnd: Double,
        loop: LoopSpec? = null
    ) = TransitionPlan(
        style = TransitionStyle.BEAT_MIX,
        outCueSeconds = cue,
        outMapping = outMapping,
        inMapping = inMapping,
        inStartMixSeconds = 0.0,
        outEndMixSeconds = outEnd,
        handoverMixSeconds = outEnd,
        out = deck(outFader),
        incoming = deck(inFader),
        headroom = Envelope.constant(1f),
        loop = loop,
        beats = 16,
        startBpm = 120.0,
        endBpm = 120.0,
        beatTimes = doubleArrayOf(0.0),
        keyDistance = null,
        confidence = 1f,
        reasons = emptyList()
    )

    private fun silentRegion() = PcmRegion(ShortArray(0), 0, rate, 0.0)

    private fun feed(renderer: MixRenderer, track: FloatArray) {
        val frames = track.size / 2
        val chunk = 1024
        var frame = 0L
        while (frame < frames && renderer.wantsOutgoing()) {
            val count = minOf(chunk.toLong(), frames - frame).toInt()
            renderer.pushOutgoing(frame, track.copyOfRange((frame * 2).toInt(), ((frame + count) * 2).toInt()), count)
            frame += count
        }
    }

    @Test
    fun unityRateReproducesOutgoingSamples() {
        val track = Fixtures.beatTrack(120.0, 12.0).map { it * 0.7f }.toFloatArray()
        val cue = 4.0
        val renderer = MixRenderer(
            plan(cue, TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(cue, cue + 1.0), Double.MAX_VALUE), TrackMapping.identity(0.0), 1f, 0f, 6.0),
            rate,
            silentRegion()
        )
        feed(renderer, track)
        val output = FloatArray(rate * 5 * 2)
        assertEquals(rate * 5, renderer.render(output, rate * 5))
        val cueFrame = (cue * rate).toInt()
        var maxError = 0f
        for (index in output.indices) maxError = max(maxError, abs(output[index] - track[cueFrame * 2 + index]))
        assertTrue(maxError < 1e-3f, "max error $maxError")
    }

    @Test
    fun timeStretchKeepsPitch() {
        val tone = Fixtures.sine(440.0, 20.0, 0.5)
        val renderer = MixRenderer(
            plan(
                1.0,
                TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 2.0), Double.MAX_VALUE),
                TrackMapping(doubleArrayOf(0.0, 10.0), doubleArrayOf(0.0, 10.6), Double.MAX_VALUE),
                0f,
                1f,
                0.0
            ),
            rate,
            PcmRegion(Fixtures.toPcm16(tone), tone.size / 2, rate, 0.0)
        )
        renderer.endOutgoing()
        val frames = rate * 8
        val output = FloatArray(frames * 2)
        assertEquals(frames, renderer.render(output, frames))
        var crossings = 0
        val from = rate
        val to = rate * 7
        for (frame in from + 1 until to) {
            if (output[(frame - 1) * 2] < 0f && output[frame * 2] >= 0f) crossings++
        }
        val frequency = crossings / ((to - from).toDouble() / rate)
        assertTrue(abs(frequency - 440.0) < 2.0, "frequency $frequency")
        val level = (from until to).maxOf { abs(output[it * 2]) }
        assertTrue(level in 0.4f..0.56f, "level $level")
    }

    @Test
    fun summedFullScaleDecksNeverClip() {
        val tone = Fixtures.sine(110.0, 10.0, 0.99)
        val outgoingTone = Fixtures.sine(165.0, 10.0, 0.99)
        val renderer = MixRenderer(
            plan(
                2.0,
                TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(2.0, 3.0), Double.MAX_VALUE),
                TrackMapping.identity(0.0),
                1f,
                1f,
                4.0
            ),
            rate,
            PcmRegion(Fixtures.toPcm16(tone), tone.size / 2, rate, 0.0)
        )
        feed(renderer, outgoingTone)
        val frames = rate * 3
        val output = FloatArray(frames * 2)
        assertEquals(frames, renderer.render(output, frames))
        val peak = output.maxOf { abs(it) }
        assertTrue(peak <= 1f && peak > 0.92f, "peak $peak")
        assertTrue(output.all { it.isFinite() })
    }

    @Test
    fun loopSeamHasNoClick() {
        val tone = Fixtures.sine(200.0, 10.0, 0.5)
        val cue = 2.0
        val loop = LoopSpec(cue, cue + 0.5013, 4)
        val renderer = MixRenderer(
            plan(cue, TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(cue, cue + 1.0), Double.MAX_VALUE), TrackMapping.identity(0.0), 1f, 0f, 3.0, loop),
            rate,
            silentRegion()
        )
        feed(renderer, tone)
        val frames = rate * 2
        val output = FloatArray(frames * 2)
        assertEquals(frames, renderer.render(output, frames))
        var maxStep = 0f
        for (frame in 1 until frames) maxStep = max(maxStep, abs(output[frame * 2] - output[(frame - 1) * 2]))
        assertTrue(maxStep < 0.05f, "max step $maxStep")
        assertTrue(renderer.outgoingTrackSecondsAt(1.5) < cue + 0.5013)
    }

    private fun incomingOnly(tone: FloatArray, gain: Float): FloatArray {
        val renderer = MixRenderer(
            plan(1.0, TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 2.0), Double.MAX_VALUE), TrackMapping.identity(0.0), 0f, 1f, 0.0),
            rate,
            PcmRegion(Fixtures.toPcm16(tone), tone.size / 2, rate, 0.0, gain)
        )
        renderer.endOutgoing()
        val frames = rate * 2
        val output = FloatArray(frames * 2)
        assertEquals(frames, renderer.render(output, frames))
        return output
    }

    @Test
    fun incomingDeckHoldsOneOffsetAfterATempoRampAndPublishesIt() {
        val source = Fixtures.beatTrack(118.0, 40.0)
        val region = PcmRegion(Fixtures.toPcm16(source), source.size / 2, rate, 0.0)
        for (stretch in doubleArrayOf(0.966, 1.034, 1.05)) {
            for (start in doubleArrayOf(10.0, 10.013, 11.37)) {
                val inMapping = TrackMapping(doubleArrayOf(0.0, 4.0), doubleArrayOf(start, start + 4.0 * stretch), 4.0)
                val plan = plan(1.0, TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 2.0), Double.MAX_VALUE), inMapping, 0f, 1f, 4.0)
                val renderer = MixRenderer(plan, rate, region)
                renderer.endOutgoing()
                val output = FloatArray(rate * 8 * 2)
                assertEquals(rate * 8, renderer.render(output, rate * 8))
                val referenceShiftMs = (renderer.incomingReferenceSeconds(6.0) - inMapping.trackTime(6.0)) * 1000.0
                for (second in doubleArrayOf(4.5, 5.5, 7.0)) {
                    val heardShiftMs = closestShiftMs(output, source, (second * rate).toInt(), (inMapping.trackTime(second) * rate).toInt())
                    assertTrue(
                        abs(heardShiftMs - referenceShiftMs) < 0.1,
                        "stretch $stretch start $start at $second heard $heardShiftMs reference $referenceShiftMs"
                    )
                }
            }
        }
    }

    private fun closestShiftMs(output: FloatArray, source: FloatArray, mixFrame: Int, nominalFrame: Int): Double {
        var bestLag = 0
        var bestError = Double.MAX_VALUE
        for (lag in -rate * 20 / 1000..rate * 20 / 1000) {
            var error = 0.0
            for (index in 0 until rate / 4) {
                val difference = output[(mixFrame + index) * 2] - source[(nominalFrame + index + lag) * 2]
                error += difference * difference
            }
            if (error < bestError) {
                bestError = error
                bestLag = lag
            }
        }
        return bestLag * 1000.0 / rate
    }

    @Test
    fun regionGainIsAppliedBeforeSoftClip() {
        val quiet = Fixtures.sine(220.0, 4.0, 0.2)
        val unity = incomingOnly(quiet, 1f).maxOf { abs(it) }
        val doubled = incomingOnly(quiet, 2f).maxOf { abs(it) }
        assertTrue(abs(doubled / unity - 2f) < 0.02f, "ratio ${doubled / unity}")
        val loud = incomingOnly(Fixtures.sine(220.0, 4.0, 0.6), 2f)
        assertTrue(loud.all { it.isFinite() && abs(it) <= 1f })
        val peak = loud.maxOf { abs(it) }
        assertTrue(peak > 0.99f, "peak $peak")
    }

    @Test
    fun rendererWaitsForLiveOutgoingAudio() {
        val track = Fixtures.sine(300.0, 10.0, 0.4)
        val cue = 2.0
        val renderer = MixRenderer(
            plan(cue, TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(cue, cue + 1.0), Double.MAX_VALUE), TrackMapping.identity(0.0), 1f, 0f, 4.0),
            rate,
            silentRegion()
        )
        val output = FloatArray(4096 * 2)
        assertEquals(0, renderer.render(output, 4096))
        val upTo = (cue * rate).toInt() + 3000
        renderer.pushOutgoing(0, track.copyOfRange(0, upTo * 2), upTo)
        val rendered = renderer.render(output, 4096)
        assertTrue(rendered in 1 until 4096, "rendered $rendered")
    }
}
