package com.luc4n3x.levyra.automix.plan

import com.luc4n3x.levyra.automix.Fixtures
import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import com.luc4n3x.levyra.automix.analysis.TrackAnalyzer
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TransitionPlannerTest {
    private fun outgoing(bpm: Double, duration: Double = 200.0): TrackAnalysis {
        val start = duration - TrackAnalyzer.TAIL_SECONDS
        val tail = TrackAnalyzer.analyzeWindow(
            Fixtures.features(Fixtures.beatTrack(bpm, TrackAnalyzer.TAIL_SECONDS, trackOffset = start)),
            start,
            null
        )
        return TrackAnalyzer.combine("out-$bpm", duration, null, tail, 0L)
    }

    private fun incoming(bpm: Double): TrackAnalysis {
        val head = TrackAnalyzer.analyzeWindow(Fixtures.features(Fixtures.beatTrack(bpm, TrackAnalyzer.HEAD_SECONDS)), 0.0, null)
        return TrackAnalyzer.combine("in-$bpm", 210.0, head, null, 0L)
    }

    private fun plan(out: TrackAnalysis, incoming: TrackAnalysis, sameRelease: Boolean = false, preferences: AutoMixPreferences = AutoMixPreferences()) =
        TransitionPlanner.plan(PlannerInput(out, incoming, 200.0, 150.0, sameRelease, preferences))

    @Test
    fun closeTempoProducesBeatSyncedPlanWithGradualRamp() {
        val plan = plan(outgoing(124.0), incoming(128.0))
        assertTrue(plan.style.beatSynced, "style ${plan.style} reasons ${plan.reasons}")
        assertTrue(plan.outCueSeconds >= 150.0)
        assertTrue(abs(plan.startBpm - 124.0) < 1.0, "start ${plan.startBpm}")
        assertTrue(abs(plan.endBpm - 128.0) < 1.0, "end ${plan.endBpm}")
        assertTrue(plan.beats in setOf(8, 16, 32))
        var previous = plan.beatTimes[1] - plan.beatTimes[0]
        for (index in 2 until plan.beatTimes.size) {
            val period = plan.beatTimes[index] - plan.beatTimes[index - 1]
            val bpmStep = abs(60.0 / period - 60.0 / previous)
            assertTrue(bpmStep < 1.0, "abrupt tempo step $bpmStep at beat $index")
            previous = period
        }
        assertEquals(1.0, plan.inMapping.rateAt(plan.handoverMixSeconds + 0.1), 1e-9)
        val outEndTrack = plan.outMapping.trackTime(plan.outEndMixSeconds)
        assertTrue(plan.loop != null || outEndTrack <= 200.0, "outgoing runs past its end: $outEndTrack")
    }

    @Test
    fun unitRateReferenceMatchesTheIncomingMappingFromOutEndToHandover() {
        for (incomingBpm in doubleArrayOf(128.0, 90.0)) {
            val plan = plan(outgoing(124.0), incoming(incomingBpm))
            var mix = plan.outEndMixSeconds
            while (mix <= plan.handoverMixSeconds + 2.0) {
                assertEquals(plan.inMapping.trackTime(mix), plan.incomingAtUnitRate(mix), 1e-6, "style ${plan.style} at $mix")
                mix += 0.25
            }
            val start = plan.unitRateTrackingStart(8.0)
            assertTrue(start in 0.0..plan.outEndMixSeconds, "start $start")
            assertTrue(plan.incomingAtUnitRate(start) >= -1e-9, "seek ${plan.incomingAtUnitRate(start)}")
            assertTrue(start <= maxOf(0.0, plan.outEndMixSeconds - 8.0) || plan.incomingAtUnitRate(start) < 1e-6)
        }
    }

    @Test
    fun sameReleaseStaysGapless() {
        val plan = plan(outgoing(124.0), incoming(124.0), sameRelease = true)
        assertEquals(TransitionStyle.GAPLESS, plan.style)
    }

    @Test
    fun distantTempoNeverForcesBeatMatch() {
        val plan = plan(outgoing(124.0), incoming(90.0))
        assertFalse(plan.style.beatSynced, "style ${plan.style}")
        assertTrue(plan.style == TransitionStyle.FILTER_SWEEP || plan.style == TransitionStyle.SMART_FADE)
        assertEquals(0.0, plan.tempoChangePercent, 1e-9)
    }

    @Test
    fun halfTimeTempoFoldsToBeatMatch() {
        val plan = plan(outgoing(128.0), incoming(64.5))
        assertTrue(plan.style.beatSynced, "style ${plan.style} reasons ${plan.reasons}")
    }

    @Test
    fun manualModeAvoidsTempoChanges() {
        val plan = plan(outgoing(124.0), incoming(128.0), preferences = AutoMixPreferences(automatic = false))
        assertFalse(plan.style.beatSynced)
    }
}
