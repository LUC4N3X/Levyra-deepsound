package com.luc4n3x.levyra.ui.player

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.MotionDurationScale
import com.luc4n3x.levyra.core.LevyraSourceRoots
import com.luc4n3x.levyra.ui.miniPlayerSpinAngle
import com.luc4n3x.levyra.ui.runMiniPlayerSpin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerPlaybackTickGuardTest {
    @Test
    fun `player surfaces never read the position frozen in the player projection`() {
        listOf("ui/player/LevyraNowPlaying.kt", "ui/player/PlayerFocus.kt", "ui/tv/LevyraTvPlayer.kt").forEach { path ->
            val text = LevyraSourceRoots.sourceFile(path).toFile().readText()
            assertFalse("$path must collect playbackTick", frozenPosition.containsMatchIn(text))
        }
    }

    @Test
    fun `stepped spin keeps its period and sweep`() {
        assertEquals(90f, miniPlayerSpinAngle(0f, 450L, 1_800), 0.001f)
        assertEquals(10f, miniPlayerSpinAngle(350f, 100L, 1_800), 0.001f)
        assertEquals(15f, miniPlayerSpinAngle(0f, 7_800L, 5_200, 30f), 0.001f)
    }

    @Test
    fun `spin holds at zero duration scale and resumes from stored angle`() = runBlocking {
        val angle = mutableFloatStateOf(120f)
        val zeroClock = FixedFrameClock(longArrayOf(0L, 450L))
        withTimeoutOrNull(120L) {
            withContext(zeroClock + FixedMotionScale(0f)) {
                runMiniPlayerSpin(angle, 1_800, 360f)
            }
        }
        assertEquals(0, zeroClock.calls)
        assertEquals(120f, angle.floatValue, 0.001f)

        runSpinFrames(angle, longArrayOf(0L, 450L), 1f, 1_800, 360f)
        assertEquals(210f, angle.floatValue, 0.001f)

        runSpinFrames(angle, longArrayOf(0L, 100L), 1f, 1_800, 360f)
        assertEquals(230f, angle.floatValue, 0.001f)
    }

    @Test
    fun `atelier drift retains phase across pause and reverses from peak`() = runBlocking {
        assertEquals(0.5f, atelierDriftValue(0.5f), 0.001f)
        assertEquals(1f, atelierDriftValue(1f), 0.001f)
        assertEquals(0.5f, atelierDriftValue(1.5f), 0.001f)
        assertEquals(0f, atelierDriftValue(2f), 0.001f)

        val phase = mutableFloatStateOf(0.5f)
        runSpinFrames(phase, longArrayOf(0L, 9_000L), 1f, 36_000, 2f)
        assertEquals(1f, phase.floatValue, 0.001f)
        assertEquals(1f, atelierDriftValue(phase.floatValue), 0.001f)

        runSpinFrames(phase, longArrayOf(0L, 9_000L), 1f, 36_000, 2f)
        assertEquals(1.5f, phase.floatValue, 0.001f)
        assertEquals(0.5f, atelierDriftValue(phase.floatValue), 0.001f)
    }

    private suspend fun runSpinFrames(
        angle: androidx.compose.runtime.MutableFloatState,
        frameMillis: LongArray,
        scale: Float,
        periodMillis: Int,
        sweepDegrees: Float
    ) = withTimeoutOrNull(2_000L) {
        coroutineScope {
            var job: kotlinx.coroutines.Job? = null
            val clock = FixedFrameClock(frameMillis) { job?.cancel() }
            job = launch(clock + FixedMotionScale(scale)) {
                runMiniPlayerSpin(angle, periodMillis, sweepDegrees)
            }
            job.join()
        }
    }

    private class FixedMotionScale(override val scaleFactor: Float) : MotionDurationScale

    private class FixedFrameClock(
        private val frameMillis: LongArray,
        private val onDone: () -> Unit = {}
    ) : MonotonicFrameClock {
        var calls = 0

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            if (calls >= frameMillis.size) {
                onDone()
                kotlinx.coroutines.awaitCancellation()
            }
            val nanos = frameMillis[calls++] * 1_000_000L
            return onFrame(nanos)
        }
    }

    private val frozenPosition = Regex("""\bstate\.(positionMs|bufferedPositionMs)\b""")
}
