package com.luc4n3x.levyra.automix.analysis

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object KeyDetector {
    private val MAJOR = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    private val MINOR = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    fun profile(features: WindowFeatures): DoubleArray {
        val result = DoubleArray(12)
        var peakFrameSum = 0.0
        for (frame in 0 until features.chromaFrames) {
            var sum = 0.0
            for (pitch in 0 until 12) sum += features.chroma[frame * 12 + pitch]
            peakFrameSum = max(peakFrameSum, sum)
        }
        if (peakFrameSum <= 0.0) return result
        for (frame in 0 until features.chromaFrames) {
            var frameMax = 0.0
            var sum = 0.0
            for (pitch in 0 until 12) {
                val value = features.chroma[frame * 12 + pitch].toDouble()
                frameMax = max(frameMax, value)
                sum += value
            }
            if (sum < peakFrameSum * 0.05 || frameMax <= 0.0) continue
            for (pitch in 0 until 12) {
                result[pitch] += ln(1.0 + 10.0 * features.chroma[frame * 12 + pitch] / frameMax)
            }
        }
        return result
    }

    fun detect(profile: DoubleArray): MusicalKey? {
        if (profile.all { it <= 0.0 }) return null
        val scores = ArrayList<Triple<Int, Boolean, Double>>(24)
        for (tonic in 0 until 12) {
            scores += Triple(tonic, false, correlation(profile, MAJOR, tonic))
            scores += Triple(tonic, true, correlation(profile, MINOR, tonic))
        }
        scores.sortByDescending { it.third }
        val best = scores[0]
        val runnerUp = scores.first { it.first != best.first || it.second != best.second }
        val relative = scores.firstOrNull {
            it.second != best.second && it.first == if (best.second) (best.first + 3) % 12 else (best.first + 9) % 12
        }
        val competitor = if (relative != null && relative === runnerUp) scores[2] else runnerUp
        val margin = ((best.third - competitor.third) / 0.15).coerceIn(0.0, 1.0)
        val strength = ((best.third - 0.3) / 0.5).coerceIn(0.0, 1.0)
        return MusicalKey(best.first, best.second, (0.6 * margin + 0.4 * strength).toFloat())
    }

    private fun correlation(profile: DoubleArray, template: DoubleArray, tonic: Int): Double {
        val meanProfile = profile.average()
        val meanTemplate = template.average()
        var numerator = 0.0
        var profileNorm = 0.0
        var templateNorm = 0.0
        for (pitch in 0 until 12) {
            val p = profile[(pitch + tonic) % 12] - meanProfile
            val t = template[pitch] - meanTemplate
            numerator += p * t
            profileNorm += p * p
            templateNorm += t * t
        }
        val denominator = sqrt(profileNorm * templateNorm)
        return if (denominator == 0.0) 0.0 else numerator / denominator
    }
}

class WindowResult(val analysis: WindowAnalysis, val chromaProfile: DoubleArray)

object TrackAnalyzer {
    const val CURVE_RATE = 10f
    const val WAVEFORM_RATE = 50f
    const val HEAD_SECONDS = 60.0
    const val TAIL_SECONDS = 75.0

    fun analyzeWindow(features: WindowFeatures, windowStart: Double, model: BeatActivationModel?): WindowResult {
        val neural = model?.let { activationModel ->
            runCatching { BeatThisRunner.activations(activationModel, features) }.getOrNull()
        }?.let { (beat, downbeat) ->
            GridFitter.fromNeural(beat, downbeat, windowStart, features.kickEnvelope)
        }
        val grid = neural ?: DspBeatTracker.track(features, windowStart)
        val profile = KeyDetector.profile(features)
        val energy = normalizeDb(downsample(features.energy, 5))
        val bass = normalizeDb(downsample(features.lowEnergy, 5))
        val vocal = downsample(features.vocal, 5)
        val waveform = ByteArray(features.peaks.size) { (sqrt(features.peaks[it].coerceIn(0f, 1f)) * 255f).toInt().toByte() }
        val frameSeconds = 1.0 / WindowFeatures.FRAME_RATE
        val audible = features.peaks.indices.filter { features.peaks[it] > CONTENT_THRESHOLD }
        val contentStart = windowStart + (audible.firstOrNull() ?: 0) * frameSeconds
        val contentEnd = windowStart + (audible.lastOrNull() ?: (features.frames - 1)).coerceAtLeast(0) * frameSeconds
        val end = windowStart + features.frames * frameSeconds
        val sections = grid?.let { StructureAnalyzer.sections(it, energy, vocal, windowStart, CURVE_RATE) }.orEmpty()
        val analysis = WindowAnalysis(
            startSeconds = windowStart,
            endSeconds = end,
            grid = grid,
            curveRate = CURVE_RATE,
            energy = energy,
            bass = bass,
            vocal = vocal,
            waveformRate = WAVEFORM_RATE,
            waveform = waveform,
            key = KeyDetector.detect(profile),
            sections = sections,
            contentStartSeconds = contentStart,
            contentEndSeconds = contentEnd
        )
        return WindowResult(analysis, profile)
    }

    fun combine(
        trackKey: String,
        durationSeconds: Double,
        head: WindowResult?,
        tail: WindowResult?,
        nowMillis: Long
    ): TrackAnalysis {
        val grids = listOfNotNull(head?.analysis?.grid, tail?.analysis?.grid)
        val bestGrid = grids.maxByOrNull { it.confidence }
        val profile = DoubleArray(12)
        head?.chromaProfile?.forEachIndexed { index, value -> profile[index] += value }
        tail?.chromaProfile?.forEachIndexed { index, value -> profile[index] += value }
        val vocalCurves = listOfNotNull(head?.analysis?.vocal, tail?.analysis?.vocal)
        val vocalness = if (vocalCurves.isEmpty()) 0f else vocalCurves.map { curve -> if (curve.isEmpty()) 0f else curve.average().toFloat() }.average().toFloat()
        return TrackAnalysis(
            trackKey = trackKey,
            durationSeconds = durationSeconds,
            head = head?.analysis,
            tail = tail?.analysis,
            bpm = bestGrid?.bpm ?: 0.0,
            key = KeyDetector.detect(profile),
            introEndSeconds = head?.analysis?.sections?.firstOrNull { it.kind == SectionKind.INTRO }?.endSeconds,
            outroStartSeconds = tail?.analysis?.sections?.lastOrNull { it.kind == SectionKind.OUTRO }?.startSeconds,
            vocalness = vocalness,
            analyzedAtMillis = nowMillis
        )
    }

    private fun downsample(values: FloatArray, factor: Int): FloatArray {
        val size = values.size / factor
        return FloatArray(size) { index ->
            var sum = 0f
            for (offset in 0 until factor) sum += values[index * factor + offset]
            sum / factor
        }
    }

    private fun normalizeDb(values: FloatArray): FloatArray {
        if (values.isEmpty()) return values
        val sorted = values.sortedArray()
        val ceiling = sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.size - 1)]
        val floor = max(sorted[(sorted.size * 0.05).toInt()], ceiling - 40f)
        val range = max(6f, ceiling - floor)
        return FloatArray(values.size) { ((values[it] - floor) / range).coerceIn(0f, 1f) }
    }

    private const val CONTENT_THRESHOLD = 0.01f
}

object StructureAnalyzer {
    fun sections(grid: BeatGrid, energy: FloatArray, vocal: FloatArray, windowStart: Double, curveRate: Float): List<Section> {
        val bars = barStarts(grid)
        if (bars.size < 4 || energy.isEmpty()) return emptyList()
        val barCount = bars.size - 1
        val barEnergy = FloatArray(barCount) { curveMean(energy, bars[it], bars[it + 1], windowStart, curveRate) }
        val barVocal = FloatArray(barCount) {
            if (vocal.isEmpty()) 0f else curveMean(vocal, bars[it], bars[it + 1], windowStart, curveRate)
        }
        val sorted = barEnergy.sortedArray()
        val p90 = sorted[(sorted.size * 0.9).toInt().coerceAtMost(sorted.size - 1)]
        val p75 = sorted[(sorted.size * 0.75).toInt().coerceAtMost(sorted.size - 1)]
        val loud = p90 * 0.8f
        val result = ArrayList<Section>()
        introSection(bars, barEnergy, loud)?.let { result += it }
        outroSection(bars, barEnergy, loud)?.let { result += it }
        runs(barCount, { barEnergy[it] >= p75 && barVocal[it] >= 0.45f }, 4).forEach { (from, to) ->
            result += Section(bars[from], bars[to], SectionKind.CHORUS)
        }
        runs(barCount, { barVocal[it] < 0.25f && barEnergy[it] >= 0.3f }, 4).forEach { (from, to) ->
            result += Section(bars[from], bars[to], SectionKind.INSTRUMENTAL)
        }
        runs(barCount, { barVocal[it] >= 0.45f && barEnergy[it] < p75 }, 4).forEach { (from, to) ->
            result += Section(bars[from], bars[to], SectionKind.VOCAL)
        }
        return result.sortedBy { it.startSeconds }
    }

    private fun curveMean(curve: FloatArray, from: Double, to: Double, windowStart: Double, curveRate: Float): Float {
        val start = ((from - windowStart) * curveRate).toInt().coerceIn(0, curve.size - 1)
        val end = ((to - windowStart) * curveRate).toInt().coerceIn(start + 1, curve.size)
        var sum = 0f
        for (index in start until end) sum += curve[index]
        return sum / (end - start)
    }

    private fun introSection(bars: DoubleArray, barEnergy: FloatArray, loud: Float): Section? {
        val barCount = barEnergy.size
        val firstLoud = (0 until barCount - 1).firstOrNull { barEnergy[it] >= loud && barEnergy[it + 1] >= loud }
        if (firstLoud == null || firstLoud < 2) return null
        val snapped = firstLoud / 4 * 4
        val introEnd = if (firstLoud - snapped <= 1 && snapped >= 2) snapped else firstLoud
        return Section(bars[0], bars[introEnd], SectionKind.INTRO)
    }

    private fun outroSection(bars: DoubleArray, barEnergy: FloatArray, loud: Float): Section? {
        val barCount = barEnergy.size
        val lastLoud = (barCount - 1 downTo 1).firstOrNull { barEnergy[it] >= loud && barEnergy[it - 1] >= loud }
        if (lastLoud == null || barCount - lastLoud <= 2) return null
        val start = min(barCount - 1, (lastLoud + 1 + 3) / 4 * 4).coerceAtLeast(lastLoud + 1)
        return Section(bars[start], bars[barCount], SectionKind.OUTRO)
    }

    fun barStarts(grid: BeatGrid): DoubleArray {
        val first = grid.firstDownbeatIndex()
        if (first < 0) return DoubleArray(0)
        val result = ArrayList<Double>()
        var index = first
        while (index < grid.beats.size) {
            result += grid.beats[index]
            index += grid.beatsPerBar
        }
        return result.toDoubleArray()
    }

    private fun runs(count: Int, predicate: (Int) -> Boolean, minimum: Int): List<Pair<Int, Int>> {
        val result = ArrayList<Pair<Int, Int>>()
        var start = -1
        for (index in 0..count) {
            val matches = index < count && predicate(index)
            if (matches && start < 0) start = index
            if (!matches && start >= 0) {
                if (index - start >= minimum) result += start to index
                start = -1
            }
        }
        return result
    }
}
