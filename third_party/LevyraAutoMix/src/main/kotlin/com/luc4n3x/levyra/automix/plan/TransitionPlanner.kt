package com.luc4n3x.levyra.automix.plan

import com.luc4n3x.levyra.automix.analysis.BeatGrid
import com.luc4n3x.levyra.automix.analysis.SectionKind
import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import com.luc4n3x.levyra.automix.analysis.WindowAnalysis
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PlannerInput(
    val outgoing: TrackAnalysis,
    val incoming: TrackAnalysis,
    val outgoingDurationSeconds: Double,
    val earliestCueSeconds: Double,
    val sameRelease: Boolean,
    val preferences: AutoMixPreferences,
    val maxRegionSeconds: Double = 45.0
)

class BeatClock(grid: BeatGrid) {
    val beats: DoubleArray = smoothBeats(grid.beats)
    val beatsPerBar: Int = grid.beatsPerBar
    private val firstDownbeat = grid.firstDownbeatIndex().coerceAtLeast(0)
    private val period = if (beats.size >= 2) (beats.last() - beats.first()) / (beats.size - 1) else 0.5

    fun time(index: Double): Double {
        if (beats.isEmpty()) return index * period
        if (index <= 0.0) return beats[0] + index * localPeriod(0)
        val last = beats.size - 1
        if (index >= last) return beats[last] + (index - last) * localPeriod(last - 1)
        val whole = floor(index).toInt()
        val fraction = index - whole
        return beats[whole] + (beats[whole + 1] - beats[whole]) * fraction
    }

    fun indexAtOrAfter(seconds: Double): Int {
        if (beats.isEmpty()) return 0
        if (seconds <= beats[0]) return -floor((beats[0] - seconds) / period + 1e-9).toInt()
        val index = beats.indexOfFirst { it >= seconds - 1e-6 }
        if (index >= 0) return index
        return beats.size - 1 + ceil((seconds - beats.last()) / period - 1e-9).toInt()
    }

    fun isBarStart(index: Int): Boolean = Math.floorMod(index - firstDownbeat, beatsPerBar) == 0

    fun barStartAtOrAfter(index: Int): Int {
        var candidate = index
        while (!isBarStart(candidate)) candidate++
        return candidate
    }

    fun barStartAtOrBefore(index: Int): Int {
        var candidate = index
        while (!isBarStart(candidate)) candidate--
        return candidate
    }

    fun phraseIndex(index: Int): Int = Math.floorDiv(index - firstDownbeat, beatsPerBar)

    fun localPeriod(segment: Int): Double {
        if (beats.size < 2) return period
        val clamped = segment.coerceIn(0, beats.size - 2)
        val from = max(0, clamped - 4)
        val to = min(beats.size - 1, clamped + 5)
        return (beats[to] - beats[from]) / (to - from)
    }

    val bpm: Double get() = 60.0 / period

    companion object {
        fun smoothBeats(raw: DoubleArray): DoubleArray {
            if (raw.size < 5) return raw.copyOf()
            val radius = 4
            return DoubleArray(raw.size) { center ->
                val from = max(0, center - radius)
                val to = min(raw.size - 1, center + radius)
                var sumX = 0.0
                var sumY = 0.0
                var sumXY = 0.0
                var sumXX = 0.0
                val count = to - from + 1
                for (index in from..to) {
                    val x = (index - center).toDouble()
                    sumX += x
                    sumY += raw[index]
                    sumXY += x * raw[index]
                    sumXX += x * x
                }
                val denominator = count * sumXX - sumX * sumX
                if (denominator == 0.0) raw[center] else {
                    val slope = (count * sumXY - sumX * sumY) / denominator
                    (sumY - slope * sumX) / count
                }
            }
        }
    }
}

object TransitionPlanner {
    private const val MIN_GRID_CONFIDENCE = 0.35f
    private const val MAX_BPM_PER_BAR = 2.5
    private const val BASS_CUT_DB = -24f
    private const val OPEN_LOW_PASS = 20_000f
    private const val CLOSED_HIGH_PASS = 20f

    fun plan(input: PlannerInput): TransitionPlan {
        val tail = input.outgoing.tail
        val head = input.incoming.head
        val outEnd = min(tail?.contentEndSeconds ?: input.outgoingDurationSeconds, input.outgoingDurationSeconds)
        if (input.sameRelease) return gapless(input)
        val outGrid = tail?.grid?.takeIf { it.confidence >= MIN_GRID_CONFIDENCE && it.bpm in 50.0..220.0 }
        val inGrid = head?.grid?.takeIf { it.confidence >= MIN_GRID_CONFIDENCE && it.bpm in 50.0..220.0 }
        val keyDistance = keyDistance(input)
        if (tail != null && head != null && outGrid != null && inGrid != null) {
            val folding = foldTempo(outGrid.bpm, inGrid.bpm)
            val change = abs(folding.second / outGrid.bpm - 1.0)
            val sameMeter = outGrid.beatsPerBar == inGrid.beatsPerBar && outGrid.beatsPerBar in 3..4
            if (input.preferences.automatic && sameMeter && change <= input.preferences.intensity.maxTempoChange) {
                beatSynced(input, tail, head, BeatClock(outGrid), BeatClock(inGrid), folding.first, outEnd, keyDistance)?.let { return it }
            }
            filterSweep(input, tail, head, BeatClock(outGrid), BeatClock(inGrid), outEnd, keyDistance, change)?.let { return it }
        }
        return smartFade(input, tail, head, outEnd, keyDistance)
    }

    internal fun foldTempo(outBpm: Double, inBpm: Double): Pair<Double, Double> {
        val options = doubleArrayOf(0.5, 1.0, 2.0)
        val factor = options.minByOrNull { abs(ln(inBpm / it / outBpm)) } ?: 1.0
        return factor to inBpm / factor
    }

    private fun keyDistance(input: PlannerInput): Int? {
        val outKey = input.outgoing.tail?.key ?: input.outgoing.key
        val inKey = input.incoming.head?.key ?: input.incoming.key
        if (outKey == null || inKey == null || outKey.confidence < 0.3f || inKey.confidence < 0.3f) return null
        return outKey.distanceTo(inKey)
    }

    private fun beatSynced(
        input: PlannerInput,
        tail: WindowAnalysis,
        head: WindowAnalysis,
        outClock: BeatClock,
        inClock: BeatClock,
        incomingBeatsPerMasterBeat: Double,
        outEnd: Double,
        keyDistance: Int?
    ): TransitionPlan? {
        val preferences = input.preferences
        val reasons = ArrayList<String>()
        val harmonic = keyDistance != null && keyDistance <= 1
        val clash = preferences.harmonicMixing && keyDistance != null && keyDistance >= 3
        var beats = preferences.intensity.baseBeats
        if (preferences.harmonicMixing && harmonic && preferences.intensity != MixIntensity.SUBTLE) beats = 32
        if (clash) beats = 8
        val barBeats = outClock.beatsPerBar
        val effectiveInBpm = inClock.bpm / incomingBeatsPerMasterBeat
        val outBpm = outClock.bpm
        val bpmGap = abs(effectiveInBpm - outBpm)
        val rampBars = ceil(bpmGap / MAX_BPM_PER_BAR).toInt().coerceAtLeast(1)
        val candidates = listOf(32, 16, 8).filter { it <= beats }.ifEmpty { listOf(8) }
        for (length in candidates) {
            if (rampBars * barBeats > length) continue
            val cue = chooseOutgoingCue(outClock, tail, input.earliestCueSeconds, outEnd, length) ?: continue
            val entry = chooseIncomingEntry(inClock, head, length, incomingBeatsPerMasterBeat)
            val outVocal = tail.meanOver(tail.vocal, outClock.time(cue.toDouble()), outClock.time((cue + length).toDouble()))
            val inVocal = head.meanOver(head.vocal, inClock.time(entry.toDouble()), inClock.time(entry + length * incomingBeatsPerMasterBeat))
            if (outVocal > 0.45f && inVocal > 0.45f && length > 8) {
                reasons += "vocal-overlap-shortened"
                continue
            }
            val plan = buildBeatPlan(
                input, tail, head, outClock, inClock, cue, entry, length, incomingBeatsPerMasterBeat,
                loop = null, keyDistance = keyDistance, extraReasons = reasons
            )
            if (plan != null) return plan
        }
        if (preferences.smartLoop) {
            val loop = chooseLoop(outClock, tail, input.earliestCueSeconds, outEnd, preferences.intensity) ?: return null
            val length = min(loop.second * 4, if (clash) 8 else 16).coerceAtLeast(loop.second)
            if (rampBars * barBeats > length) return null
            val entry = chooseIncomingEntry(inClock, head, length, incomingBeatsPerMasterBeat)
            return buildBeatPlan(
                input, tail, head, outClock, inClock, loop.first, entry, length, incomingBeatsPerMasterBeat,
                loop = loop, keyDistance = keyDistance, extraReasons = reasons
            )
        }
        return null
    }

    private fun chooseOutgoingCue(clock: BeatClock, tail: WindowAnalysis, earliest: Double, outEnd: Double, length: Int): Int? {
        val lastBeat = clock.indexAtOrAfter(outEnd) - 1
        val latestCue = clock.barStartAtOrBefore(lastBeat - length)
        val earliestBeat = clock.barStartAtOrAfter(clock.indexAtOrAfter(max(earliest, tail.startSeconds)))
        if (latestCue < earliestBeat) return null
        val outro = tail.sections.lastOrNull { it.kind == SectionKind.OUTRO }
        if (outro != null) {
            val outroBeat = clock.barStartAtOrAfter(clock.indexAtOrAfter(outro.startSeconds))
            if (outroBeat in earliestBeat..latestCue) return outroBeat
        }
        return latestCue
    }

    private fun chooseIncomingEntry(clock: BeatClock, head: WindowAnalysis, length: Int, beatsPerMaster: Double): Int {
        val first = clock.barStartAtOrAfter(clock.indexAtOrAfter(head.contentStartSeconds))
        val intro = head.sections.firstOrNull { it.kind == SectionKind.INTRO }
        if (intro != null) {
            val dropBeat = clock.barStartAtOrAfter(clock.indexAtOrAfter(intro.endSeconds))
            val entry = dropBeat - (length * beatsPerMaster).roundToInt()
            if (entry >= first && clock.isBarStart(entry)) return entry
        }
        return if (first < 0) clock.barStartAtOrAfter(0) else first
    }

    private fun chooseLoop(
        clock: BeatClock,
        tail: WindowAnalysis,
        earliest: Double,
        outEnd: Double,
        intensity: MixIntensity
    ): Pair<Int, Int>? {
        val lengths = when (intensity) {
            MixIntensity.SUBTLE -> listOf(16, 8)
            MixIntensity.BALANCED -> listOf(16, 8, 4)
            MixIntensity.CLUB -> listOf(32, 16, 8, 4)
        }
        val lastBeat = clock.indexAtOrAfter(outEnd) - 1
        val earliestBeat = clock.barStartAtOrAfter(clock.indexAtOrAfter(max(earliest, tail.startSeconds)))
        for (length in lengths) {
            var start = clock.barStartAtOrBefore(lastBeat - length)
            while (start >= earliestBeat) {
                val from = clock.time(start.toDouble())
                val to = clock.time((start + length).toDouble())
                var usable = true
                var bar = start
                while (bar < start + length) {
                    val barFrom = clock.time(bar.toDouble())
                    val barTo = clock.time((bar + clock.beatsPerBar).toDouble())
                    if (tail.meanOver(tail.vocal, barFrom, barTo) > 0.3f || tail.meanOver(tail.energy, barFrom, barTo) < 0.35f) {
                        usable = false
                        break
                    }
                    bar += clock.beatsPerBar
                }
                if (usable && to <= outEnd && from >= tail.startSeconds) return start to length
                start -= clock.beatsPerBar
            }
        }
        return null
    }

    private fun buildBeatPlan(
        input: PlannerInput,
        tail: WindowAnalysis,
        head: WindowAnalysis,
        outClock: BeatClock,
        inClock: BeatClock,
        cue: Int,
        entry: Int,
        length: Int,
        beatsPerMaster: Double,
        loop: Pair<Int, Int>?,
        keyDistance: Int?,
        extraReasons: List<String>
    ): TransitionPlan? {
        val outBpm = 60.0 / outClock.localPeriod(cue)
        val inBpm = 60.0 / inClock.localPeriod(entry) / beatsPerMaster
        val barBeats = outClock.beatsPerBar
        val rampBeats = (ceil(abs(inBpm - outBpm) / MAX_BPM_PER_BAR).toInt().coerceAtLeast(1) * barBeats)
            .coerceAtLeast((length * 0.6).roundToInt())
            .coerceAtMost(length)
        val handoverBeats = length + barBeats
        val beatTimes = buildBeatTimes(handoverBeats, rampBeats, outBpm, inBpm)
        val loopSpec = loop?.let { (start, beats) ->
            LoopSpec(outClock.time(start.toDouble()), outClock.time((start + beats).toDouble()), beats)
        }
        val outTrack = buildOutTrack(outClock, cue, length, loopSpec)
        val inTrack = DoubleArray(length + 1) { beat -> inClock.time(entry + beat * beatsPerMaster) }
        val outMapping = TrackMapping(beatTimes.copyOf(length + 1), outTrack, Double.MAX_VALUE)
        val inMapping = TrackMapping(beatTimes.copyOf(length + 1), inTrack, beatTimes[length])
        val region = inMapping.trackTime(beatTimes[handoverBeats]) - inTrack[0]
        if (region > input.maxRegionSeconds) return null
        if (inTrack.any { it < 0.0 } || inMapping.trackTime(beatTimes[handoverBeats]) > input.incoming.durationSeconds - 1.0) return null

        fun at(beat: Double): Double {
            val whole = floor(beat).toInt().coerceIn(0, handoverBeats - 1)
            return beatTimes[whole] + (beatTimes[whole + 1] - beatTimes[whole]) * (beat - whole)
        }

        val swap = (length / 2).toDouble()
        val intensity = input.preferences.intensity
        val style = pickStyle(input, tail, head, outTrack, inTrack, length, loopSpec, keyDistance)
        val outAutomation = outDeckAutomation(::at, swap, length, loopSpec, intensity)
        val inAutomation = inDeckAutomation(::at, swap, intensity)
        val headroom = Envelope.of(0.0 to 1f, at(length * 0.25) to 0.89f, at(length * 0.75) to 0.89f, at(length.toDouble()) to 1f)
        val reasons = ArrayList(extraReasons)
        reasons += "tempo %.1f→%.1f".format(java.util.Locale.ROOT, outBpm, inBpm * beatsPerMaster)
        if (beatsPerMaster != 1.0) reasons += "tempo-folded-x%.1f".format(java.util.Locale.ROOT, beatsPerMaster)
        if (keyDistance != null) reasons += "key-distance-$keyDistance"
        if (loopSpec != null) reasons += "smart-loop-${loopSpec.beats}"
        val confidence = min(outClockConfidence(input.outgoing), inClockConfidence(input.incoming))
        return TransitionPlan(
            style = style,
            outCueSeconds = outTrack[0],
            outMapping = outMapping,
            inMapping = inMapping,
            inStartMixSeconds = 0.0,
            outEndMixSeconds = beatTimes[length],
            handoverMixSeconds = beatTimes[handoverBeats],
            out = outAutomation,
            incoming = inAutomation,
            headroom = headroom,
            loop = loopSpec,
            beats = length,
            startBpm = outBpm,
            endBpm = inBpm,
            beatTimes = beatTimes,
            keyDistance = keyDistance,
            confidence = confidence,
            reasons = reasons
        )
    }

    private fun buildBeatTimes(handoverBeats: Int, rampBeats: Int, outBpm: Double, inBpm: Double): DoubleArray {
        val beatTimes = DoubleArray(handoverBeats + 1)
        for (beat in 1..handoverBeats) {
            val progress = ((beat - 0.5) / rampBeats).coerceIn(0.0, 1.0)
            val eased = progress * progress * (3.0 - 2.0 * progress)
            val master = outBpm + (inBpm - outBpm) * eased
            beatTimes[beat] = beatTimes[beat - 1] + 60.0 / master
        }
        return beatTimes
    }

    private fun buildOutTrack(outClock: BeatClock, cue: Int, length: Int, loopSpec: LoopSpec?): DoubleArray =
        DoubleArray(length + 1) { beat ->
            if (loopSpec == null) {
                outClock.time((cue + beat).toDouble())
            } else {
                val loopBeats = loopSpec.beats
                outClock.time((cue + beat % loopBeats).toDouble()) + beat / loopBeats * loopSpec.lengthSeconds
            }
        }

    private fun pickStyle(
        input: PlannerInput,
        tail: WindowAnalysis,
        head: WindowAnalysis,
        outTrack: DoubleArray,
        inTrack: DoubleArray,
        length: Int,
        loopSpec: LoopSpec?,
        keyDistance: Int?
    ): TransitionStyle {
        val bassHeavy = tail.meanOver(tail.bass, outTrack.first(), outTrack.last()) > 0.55f &&
            head.meanOver(head.bass, inTrack.first(), inTrack.last()) > 0.55f
        val harmonic = keyDistance != null && keyDistance <= 1
        return when {
            loopSpec != null -> TransitionStyle.LOOP_MIX
            harmonic && input.preferences.harmonicMixing && length >= 16 -> TransitionStyle.HARMONIC_MIX
            bassHeavy && length >= 16 -> TransitionStyle.BASS_SWAP
            head.sections.any { it.kind == SectionKind.INTRO } -> TransitionStyle.PHRASE_MIX
            else -> TransitionStyle.BEAT_MIX
        }
    }

    private fun outDeckAutomation(
        at: (Double) -> Double,
        swap: Double,
        length: Int,
        loopSpec: LoopSpec?,
        intensity: MixIntensity
    ): DeckAutomation {
        val drainStart = if (loopSpec != null) length * 0.6 else length * 0.75
        return DeckAutomation(
            fader = Envelope.of(0.0 to 1f, at(swap) to 1f, at(length.toDouble()) to 0f),
            bassDb = Envelope.of(0.0 to 0f, at(swap) to 0f, at(swap + 1) to BASS_CUT_DB),
            highPassHz = Envelope.of(
                0.0 to CLOSED_HIGH_PASS,
                at(drainStart) to CLOSED_HIGH_PASS,
                at(length.toDouble()) to (intensity.filterCeilingHz * if (loopSpec != null) 1.5 else 1.0).toFloat(),
                exponential = true
            ),
            lowPassHz = Envelope.constant(OPEN_LOW_PASS)
        )
    }

    private fun inDeckAutomation(at: (Double) -> Double, swap: Double, intensity: MixIntensity): DeckAutomation =
        DeckAutomation(
            fader = Envelope.of(0.0 to 0f, at(swap) to 1f),
            bassDb = Envelope.of(0.0 to BASS_CUT_DB, at(swap) to BASS_CUT_DB, at(swap + 1) to 0f),
            highPassHz = Envelope.constant(CLOSED_HIGH_PASS),
            lowPassHz = if (intensity == MixIntensity.CLUB) {
                Envelope.of(0.0 to 2_500f, at(swap) to OPEN_LOW_PASS, exponential = true)
            } else {
                Envelope.constant(OPEN_LOW_PASS)
            }
        )

    private fun outClockConfidence(analysis: TrackAnalysis): Float = analysis.tail?.grid?.confidence ?: 0f

    private fun inClockConfidence(analysis: TrackAnalysis): Float = analysis.head?.grid?.confidence ?: 0f

    private fun filterSweep(
        input: PlannerInput,
        tail: WindowAnalysis,
        head: WindowAnalysis,
        outClock: BeatClock,
        inClock: BeatClock,
        outEnd: Double,
        keyDistance: Int?,
        tempoChange: Double
    ): TransitionPlan? {
        val length = if (tempoChange > 0.25) 4 else 8
        val cue = chooseOutgoingCue(outClock, tail, input.earliestCueSeconds, outEnd, length) ?: return null
        val entry = inClock.barStartAtOrAfter(inClock.indexAtOrAfter(head.contentStartSeconds)).coerceAtLeast(0)
        val cueSeconds = outClock.time(cue.toDouble())
        val duration = max(outClock.time((cue + length).toDouble()) - cueSeconds, 3.0)
        val entrySeconds = inClock.time(entry.toDouble()).coerceAtLeast(0.0)
        val handover = duration + 0.5
        val ceiling = (input.preferences.intensity.filterCeilingHz * 1.3).toFloat()
        val plan = TransitionPlan(
            style = TransitionStyle.FILTER_SWEEP,
            outCueSeconds = cueSeconds,
            outMapping = TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(cueSeconds, cueSeconds + 1.0), Double.MAX_VALUE),
            inMapping = TrackMapping(doubleArrayOf(0.0), doubleArrayOf(entrySeconds), 0.0),
            inStartMixSeconds = 0.0,
            outEndMixSeconds = duration,
            handoverMixSeconds = handover,
            out = DeckAutomation(
                fader = Envelope.of(0.0 to 1f, duration * 0.4 to 1f, duration to 0f),
                bassDb = Envelope.of(0.0 to 0f, duration * 0.5 to 0f, duration * 0.6 to BASS_CUT_DB),
                highPassHz = Envelope.of(0.0 to CLOSED_HIGH_PASS, duration to ceiling, exponential = true),
                lowPassHz = Envelope.constant(OPEN_LOW_PASS)
            ),
            incoming = DeckAutomation(
                fader = Envelope.of(0.0 to 0f, duration * 0.5 to 1f),
                bassDb = Envelope.of(0.0 to -12f, duration * 0.5 to -12f, duration * 0.6 to 0f),
                highPassHz = Envelope.constant(CLOSED_HIGH_PASS),
                lowPassHz = Envelope.of(0.0 to 400f, duration * 0.8 to OPEN_LOW_PASS, exponential = true)
            ),
            headroom = Envelope.of(0.0 to 1f, duration * 0.3 to 0.9f, duration * 0.7 to 0.9f, duration to 1f),
            loop = null,
            beats = length,
            startBpm = outClock.bpm,
            endBpm = inClock.bpm,
            beatTimes = DoubleArray(0),
            keyDistance = keyDistance,
            confidence = min(outClockConfidence(input.outgoing), inClockConfidence(input.incoming)),
            reasons = listOf("tempo-gap-%.0f%%".format(java.util.Locale.ROOT, tempoChange * 100))
        )
        return plan.takeIf { entrySeconds + handover < input.incoming.durationSeconds - 1.0 }
    }

    private fun smartFade(
        input: PlannerInput,
        tail: WindowAnalysis?,
        head: WindowAnalysis?,
        outEnd: Double,
        keyDistance: Int?
    ): TransitionPlan {
        val endEnergy = tail?.meanOver(tail.energy, outEnd - 6.0, outEnd) ?: 0.5f
        val startEnergy = head?.meanOver(head.energy, head.contentStartSeconds, head.contentStartSeconds + 6.0) ?: 0.5f
        val outVocal = tail?.meanOver(tail.vocal, outEnd - 6.0, outEnd) ?: 0f
        val inVocal = head?.meanOver(head.vocal, head.contentStartSeconds, head.contentStartSeconds + 6.0) ?: 0f
        var duration = 4.0 + 4.0 * (1.0 - (endEnergy + startEnergy) / 2.0)
        if (outVocal > 0.45f && inVocal > 0.45f) duration = min(duration, 3.0)
        if (input.preferences.harmonicMixing && keyDistance != null && keyDistance >= 3) duration = min(duration, 4.0)
        val cue = max(input.earliestCueSeconds, outEnd - duration)
        duration = (outEnd - cue).coerceIn(1.0, 8.0)
        val entry = head?.contentStartSeconds ?: 0.0
        val reasons = ArrayList<String>()
        reasons += if (tail?.grid == null || head?.grid == null) "no-beat-grid" else "rhythm-incompatible"
        return TransitionPlan(
            style = TransitionStyle.SMART_FADE,
            outCueSeconds = cue,
            outMapping = TrackMapping(doubleArrayOf(0.0, 1.0), doubleArrayOf(cue, cue + 1.0), Double.MAX_VALUE),
            inMapping = TrackMapping(doubleArrayOf(0.0), doubleArrayOf(entry), 0.0),
            inStartMixSeconds = 0.0,
            outEndMixSeconds = duration,
            handoverMixSeconds = duration + 0.25,
            out = DeckAutomation(
                fader = Envelope.of(0.0 to 1f, duration to 0f),
                bassDb = Envelope.constant(0f),
                highPassHz = Envelope.of(0.0 to CLOSED_HIGH_PASS, duration * 0.5 to CLOSED_HIGH_PASS, duration to 250f, exponential = true),
                lowPassHz = Envelope.constant(OPEN_LOW_PASS)
            ),
            incoming = DeckAutomation(
                fader = Envelope.of(0.0 to 0f, duration to 1f),
                bassDb = Envelope.of(0.0 to -6f, duration to 0f),
                highPassHz = Envelope.constant(CLOSED_HIGH_PASS),
                lowPassHz = Envelope.constant(OPEN_LOW_PASS)
            ),
            headroom = Envelope.of(0.0 to 1f, duration * 0.5 to 0.92f, duration to 1f),
            loop = null,
            beats = 0,
            startBpm = input.outgoing.bpm,
            endBpm = input.incoming.bpm,
            beatTimes = DoubleArray(0),
            keyDistance = keyDistance,
            confidence = 0f,
            reasons = reasons
        )
    }

    private fun gapless(input: PlannerInput): TransitionPlan =
        TransitionPlan(
            style = TransitionStyle.GAPLESS,
            outCueSeconds = input.outgoingDurationSeconds,
            outMapping = TrackMapping.identity(input.outgoingDurationSeconds),
            inMapping = TrackMapping.identity(0.0),
            inStartMixSeconds = 0.0,
            outEndMixSeconds = 0.0,
            handoverMixSeconds = 0.0,
            out = DeckAutomation(Envelope.constant(1f), Envelope.constant(0f), Envelope.constant(CLOSED_HIGH_PASS), Envelope.constant(OPEN_LOW_PASS)),
            incoming = DeckAutomation(Envelope.constant(1f), Envelope.constant(0f), Envelope.constant(CLOSED_HIGH_PASS), Envelope.constant(OPEN_LOW_PASS)),
            headroom = Envelope.constant(1f),
            loop = null,
            beats = 0,
            startBpm = input.outgoing.bpm,
            endBpm = input.incoming.bpm,
            beatTimes = DoubleArray(0),
            keyDistance = null,
            confidence = 1f,
            reasons = listOf("same-release")
        )
}
