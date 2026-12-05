package com.luc4n3x.levyra.player.automix

import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import com.luc4n3x.levyra.automix.plan.TransitionPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AutoMixPhase { OFF, IDLE, ANALYZING, READY, MIXING, HANDOVER, FALLBACK, UNAVAILABLE }

enum class AutoMixFallbackReason { NONE, ANALYSIS_MISSING, INCOMPATIBLE_OUTPUT, PLAYBACK_SPEED, DECODE_FAILED, SAME_RELEASE, LOW_CONFIDENCE, CANCELLED }

data class AutoMixDeckInfo(
    val key: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val analysis: TrackAnalysis?
)

data class AutoMixLiveState(
    val phase: AutoMixPhase = AutoMixPhase.OFF,
    val outgoing: AutoMixDeckInfo? = null,
    val incoming: AutoMixDeckInfo? = null,
    val plan: TransitionPlan? = null,
    val heardMixSeconds: Double = 0.0,
    val peakLevel: Float = 0f,
    val fallbackReason: AutoMixFallbackReason = AutoMixFallbackReason.NONE,
    val modelReady: Boolean = false,
    val analysisStatus: AutoMixAnalysisStatus = AutoMixAnalysisStatus()
) {
    val currentBpm: Double?
        get() {
            val active = plan ?: return null
            if (phase != AutoMixPhase.MIXING && phase != AutoMixPhase.HANDOVER) return outgoing?.analysis?.bpm?.takeIf { it > 0 }
            val times = active.beatTimes
            if (times.size < 2) return active.startBpm
            var index = 1
            while (index < times.size - 1 && times[index] < heardMixSeconds) index++
            return 60.0 / (times[index] - times[index - 1])
        }

    val mixProgress: Float
        get() {
            val active = plan ?: return 0f
            if (active.handoverMixSeconds <= 0.0) return 0f
            return (heardMixSeconds / active.handoverMixSeconds).toFloat().coerceIn(0f, 1f)
        }
}

object AutoMixMonitor {
    private val mutable = MutableStateFlow(AutoMixLiveState())
    val state: StateFlow<AutoMixLiveState> = mutable.asStateFlow()

    fun update(transform: (AutoMixLiveState) -> AutoMixLiveState) = mutable.update(transform)

    fun reset(phase: AutoMixPhase) = mutable.update { AutoMixLiveState(phase = phase, modelReady = it.modelReady, analysisStatus = it.analysisStatus) }
}
