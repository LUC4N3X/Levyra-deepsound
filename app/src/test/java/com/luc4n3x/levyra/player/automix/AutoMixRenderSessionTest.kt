package com.luc4n3x.levyra.player.automix

import androidx.media3.common.util.UnstableApi
import com.luc4n3x.levyra.automix.plan.DeckAutomation
import com.luc4n3x.levyra.automix.plan.Envelope
import com.luc4n3x.levyra.automix.plan.TrackMapping
import com.luc4n3x.levyra.automix.plan.TransitionPlan
import com.luc4n3x.levyra.automix.plan.TransitionStyle
import com.luc4n3x.levyra.automix.render.MixRenderer
import com.luc4n3x.levyra.automix.render.PcmRegion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@UnstableApi
class AutoMixRenderSessionTest {
    private val deck = DeckAutomation(Envelope.constant(1f), Envelope.constant(0f), Envelope.constant(20f), Envelope.constant(20_000f))

    private fun session() = AutoMixRenderSession(
        MixRenderer(
            TransitionPlan(
                style = TransitionStyle.BEAT_MIX,
                outCueSeconds = 1.0,
                outMapping = TrackMapping.identity(1.0),
                inMapping = TrackMapping.identity(0.0),
                inStartMixSeconds = 0.0,
                outEndMixSeconds = 2.0,
                handoverMixSeconds = 2.0,
                out = deck,
                incoming = deck,
                headroom = Envelope.constant(1f),
                loop = null,
                beats = 4,
                startBpm = 120.0,
                endBpm = 120.0,
                beatTimes = doubleArrayOf(0.0),
                keyDistance = null,
                confidence = 1f,
                reasons = emptyList()
            ),
            44_100,
            PcmRegion(ShortArray(0), 0, 44_100, 0.0)
        ),
        generation = 1L
    )

    @Test
    fun cancelStopsMixInProgressAndDrainedSessions() {
        val processor = AutoMixAudioProcessor()
        val mixing = session()
        assertTrue(mixing.move(AutoMixRenderStatus.ARMED, AutoMixRenderStatus.MIXING))
        processor.cancel(mixing)
        assertEquals(AutoMixRenderStatus.CANCELLED, mixing.status)
        assertFalse(mixing.move(AutoMixRenderStatus.MIXING, AutoMixRenderStatus.DRAINED))

        val drained = session()
        drained.move(AutoMixRenderStatus.ARMED, AutoMixRenderStatus.MIXING)
        drained.move(AutoMixRenderStatus.MIXING, AutoMixRenderStatus.DRAINED)
        processor.cancel(drained)
        assertEquals(AutoMixRenderStatus.CANCELLED, drained.status)
    }

    @Test
    fun cancelWinsOverLateStartAndKeepsRejection() {
        val processor = AutoMixAudioProcessor()
        val armed = session()
        processor.cancel(armed)
        assertFalse(armed.move(AutoMixRenderStatus.ARMED, AutoMixRenderStatus.MIXING))
        assertEquals(AutoMixRenderStatus.CANCELLED, armed.status)

        val rejected = session()
        assertFalse(processor.arm(rejected))
        processor.cancel(rejected)
        assertEquals(AutoMixRenderStatus.REJECTED, rejected.status)
    }
}
