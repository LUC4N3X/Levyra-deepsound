package com.luc4n3x.levyra.automix.plan

import kotlin.math.ln
import kotlin.math.exp

enum class TransitionStyle {
    BEAT_MIX,
    LOOP_MIX,
    BASS_SWAP,
    FILTER_SWEEP,
    PHRASE_MIX,
    HARMONIC_MIX,
    SMART_FADE,
    GAPLESS,
    CROSSFADE;

    val beatSynced: Boolean
        get() = this == BEAT_MIX || this == LOOP_MIX || this == BASS_SWAP || this == PHRASE_MIX || this == HARMONIC_MIX
}

enum class MixIntensity(val maxTempoChange: Double, val baseBeats: Int, val filterCeilingHz: Double) {
    SUBTLE(0.04, 16, 350.0),
    BALANCED(0.07, 16, 700.0),
    CLUB(0.10, 32, 1_200.0)
}

data class AutoMixPreferences(
    val automatic: Boolean = true,
    val intensity: MixIntensity = MixIntensity.BALANCED,
    val smartLoop: Boolean = true,
    val harmonicMixing: Boolean = true
)

class Envelope(private val times: DoubleArray, private val values: FloatArray, private val exponential: Boolean = false) {
    init {
        require(times.size == values.size && times.isNotEmpty())
    }

    fun at(time: Double): Float {
        if (time <= times[0]) return values[0]
        val last = times.size - 1
        if (time >= times[last]) return values[last]
        var index = 1
        while (times[index] < time) index++
        val start = times[index - 1]
        val span = times[index] - start
        val fraction = if (span <= 0.0) 1.0 else (time - start) / span
        val from = values[index - 1]
        val to = values[index]
        if (exponential && from > 0f && to > 0f) {
            return exp(ln(from.toDouble()) + (ln(to.toDouble()) - ln(from.toDouble())) * fraction).toFloat()
        }
        return (from + (to - from) * fraction).toFloat()
    }

    val pointCount: Int get() = times.size

    fun timeAt(index: Int): Double = times[index]

    fun valueAt(index: Int): Float = values[index]

    companion object {
        fun constant(value: Float) = Envelope(doubleArrayOf(0.0), floatArrayOf(value))

        fun of(vararg points: Pair<Double, Float>, exponential: Boolean = false): Envelope {
            val sorted = points.sortedBy { it.first }
            return Envelope(DoubleArray(sorted.size) { sorted[it].first }, FloatArray(sorted.size) { sorted[it].second }, exponential)
        }
    }
}

class DeckAutomation(
    val fader: Envelope,
    val bassDb: Envelope,
    val highPassHz: Envelope,
    val lowPassHz: Envelope
)

class TrackMapping(private val mixTimes: DoubleArray, private val trackTimes: DoubleArray, val identityAfter: Double) {
    init {
        require(mixTimes.size == trackTimes.size && mixTimes.isNotEmpty())
    }

    fun trackTime(mixSeconds: Double): Double {
        val last = mixTimes.size - 1
        if (mixSeconds >= identityAfter && mixSeconds >= mixTimes[last]) {
            return trackTimes[last] + (mixSeconds - mixTimes[last])
        }
        if (mixSeconds <= mixTimes[0]) {
            if (mixTimes.size == 1) return trackTimes[0] + (mixSeconds - mixTimes[0])
            return trackTimes[0] + (mixSeconds - mixTimes[0]) * rate(0)
        }
        if (mixSeconds >= mixTimes[last]) {
            return trackTimes[last] + (mixSeconds - mixTimes[last]) * rate(last - 1)
        }
        var low = 0
        var high = last
        while (high - low > 1) {
            val middle = low + high ushr 1
            if (mixTimes[middle] <= mixSeconds) low = middle else high = middle
        }
        return trackTimes[low] + (mixSeconds - mixTimes[low]) * rate(low)
    }

    fun rateAt(mixSeconds: Double): Double {
        val last = mixTimes.size - 1
        if (mixTimes.size == 1 || mixSeconds >= mixTimes[last] && mixSeconds >= identityAfter) return 1.0
        if (mixSeconds <= mixTimes[0]) return rate(0)
        if (mixSeconds >= mixTimes[last]) return rate(last - 1)
        var index = 0
        while (index < last - 1 && mixTimes[index + 1] <= mixSeconds) index++
        return rate(index)
    }

    private fun rate(segment: Int): Double {
        val span = mixTimes[segment + 1] - mixTimes[segment]
        return if (span <= 0.0) 1.0 else (trackTimes[segment + 1] - trackTimes[segment]) / span
    }

    val knotCount: Int get() = mixTimes.size

    fun mixTimeAt(index: Int): Double = mixTimes[index]

    fun trackTimeAt(index: Int): Double = trackTimes[index]

    companion object {
        fun identity(trackStart: Double) = TrackMapping(doubleArrayOf(0.0), doubleArrayOf(trackStart), 0.0)
    }
}

class LoopSpec(val startSeconds: Double, val endSeconds: Double, val beats: Int) {
    val lengthSeconds: Double get() = endSeconds - startSeconds

    fun wrap(trackSeconds: Double): Double {
        if (trackSeconds < endSeconds) return trackSeconds
        return startSeconds + (trackSeconds - startSeconds) % lengthSeconds
    }
}

class TransitionPlan(
    val style: TransitionStyle,
    val outCueSeconds: Double,
    val outMapping: TrackMapping,
    val inMapping: TrackMapping,
    val inStartMixSeconds: Double,
    val outEndMixSeconds: Double,
    val handoverMixSeconds: Double,
    val out: DeckAutomation,
    val incoming: DeckAutomation,
    val headroom: Envelope,
    val loop: LoopSpec?,
    val beats: Int,
    val startBpm: Double,
    val endBpm: Double,
    val beatTimes: DoubleArray,
    val keyDistance: Int?,
    val confidence: Float,
    val reasons: List<String>
) {
    val tempoChangePercent: Double
        get() = if (!style.beatSynced || startBpm <= 0.0 || endBpm <= 0.0) 0.0 else (endBpm / startBpm - 1.0) * 100.0

    val incomingEntrySeconds: Double get() = inMapping.trackTime(inStartMixSeconds)

    val incomingHandoverSeconds: Double get() = inMapping.trackTime(handoverMixSeconds)

    val durationSeconds: Double get() = handoverMixSeconds

    fun incomingAtUnitRate(mixSeconds: Double): Double =
        inMapping.trackTime(outEndMixSeconds) + (mixSeconds - outEndMixSeconds)

    fun unitRateTrackingStart(leadSeconds: Double): Double =
        maxOf(0.0, outEndMixSeconds - leadSeconds, outEndMixSeconds - inMapping.trackTime(outEndMixSeconds))

    fun incomingRegion(marginSeconds: Double): ClosedFloatingPointRange<Double> {
        val start = (incomingEntrySeconds - 0.25).coerceAtLeast(0.0)
        return start..(incomingHandoverSeconds + marginSeconds)
    }
}
