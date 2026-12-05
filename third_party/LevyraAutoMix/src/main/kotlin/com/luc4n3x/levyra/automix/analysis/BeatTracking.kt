package com.luc4n3x.levyra.automix.analysis

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

fun interface BeatActivationModel {
    fun infer(logMel: FloatArray, frames: Int, beatLogits: FloatArray, downbeatLogits: FloatArray): Boolean
}

object BeatThisRunner {
    const val CHUNK_FRAMES = 1500
    const val BORDER_FRAMES = 6

    fun activations(model: BeatActivationModel, features: WindowFeatures): Pair<FloatArray, FloatArray>? {
        val frames = features.frames
        if (frames < 64) return null
        val beat = FloatArray(frames) { -1000f }
        val downbeat = FloatArray(frames) { -1000f }
        val starts = chunkStarts(frames)
        val bins = WindowFeatures.MEL_BINS
        for (start in starts.reversed()) {
            val length = min(start + CHUNK_FRAMES, frames) + paddingRight(start, frames) - start
            val chunk = FloatArray(length * bins)
            for (frame in 0 until length) {
                val source = start + frame
                if (source in 0 until frames) {
                    System.arraycopy(features.logMel, source * bins, chunk, frame * bins, bins)
                }
            }
            val chunkBeat = FloatArray(length)
            val chunkDownbeat = FloatArray(length)
            if (!model.infer(chunk, length, chunkBeat, chunkDownbeat)) return null
            for (frame in BORDER_FRAMES until length - BORDER_FRAMES) {
                val target = start + frame
                if (target in 0 until frames) {
                    beat[target] = chunkBeat[frame]
                    downbeat[target] = chunkDownbeat[frame]
                }
            }
        }
        return beat to downbeat
    }

    private fun paddingRight(start: Int, frames: Int): Int =
        max(0, min(BORDER_FRAMES, start + CHUNK_FRAMES - frames))

    internal fun chunkStarts(frames: Int): IntArray {
        val step = CHUNK_FRAMES - 2 * BORDER_FRAMES
        val starts = ArrayList<Int>()
        var start = -BORDER_FRAMES
        while (start < frames - BORDER_FRAMES) {
            starts += start
            start += step
        }
        if (frames > step && starts.size > 0) {
            starts[starts.size - 1] = frames - (CHUNK_FRAMES - BORDER_FRAMES)
        }
        return starts.toIntArray()
    }

    fun peaks(logits: FloatArray): IntArray {
        val result = ArrayList<Int>()
        for (frame in logits.indices) {
            val value = logits[frame]
            if (value <= 0f) continue
            var isMax = true
            for (offset in -3..3) {
                val other = frame + offset
                if (other in logits.indices && logits[other] > value) {
                    isMax = false
                    break
                }
            }
            if (!isMax) continue
            if (result.isNotEmpty() && frame - result.last() <= 1) continue
            result += frame
        }
        return result.toIntArray()
    }
}

object GridFitter {
    fun fromNeural(
        beatLogits: FloatArray,
        downbeatLogits: FloatArray,
        windowStart: Double,
        kickEnvelope: FloatArray
    ): BeatGrid? {
        val beatFrames = BeatThisRunner.peaks(beatLogits)
        if (beatFrames.size < MIN_BEATS) return null
        val beats = DoubleArray(beatFrames.size) { refineFrame(beatLogits, beatFrames[it]) / WindowFeatures.FRAME_RATE }
        val downbeats = BeatThisRunner.peaks(downbeatLogits).map { frame ->
            val time = refineFrame(downbeatLogits, frame) / WindowFeatures.FRAME_RATE
            beats.minByOrNull { abs(it - time) } ?: time
        }.distinct().sorted().toDoubleArray()
        return finish(beats, downbeats, windowStart, kickEnvelope, GridSource.NEURAL)
    }

    fun finish(
        rawBeats: DoubleArray,
        rawDownbeats: DoubleArray,
        windowStart: Double,
        kickEnvelope: FloatArray,
        source: GridSource
    ): BeatGrid? {
        if (rawBeats.size < MIN_BEATS) return null
        val intervals = DoubleArray(rawBeats.size - 1) { rawBeats[it + 1] - rawBeats[it] }
        val period = median(intervals)
        if (period !in MIN_PERIOD..MAX_PERIOD) return null
        val refined = refinePhase(rawBeats, period, kickEnvelope)
        val consistent = intervals.count { abs(it - period) <= period * 0.08 }.toFloat() / intervals.size
        val beatsPerBar = estimateMeter(refined, rawDownbeats)
        val bpm = 60.0 / localPeriod(refined)
        val shifted = DoubleArray(refined.size) { refined[it] + windowStart }
        val downbeats = rawDownbeats.map { time ->
            val index = nearestIndex(rawBeats, time)
            shifted[index]
        }.distinct().toDoubleArray()
        val downbeatSupport = if (downbeats.size >= 2) meterConsistency(shifted, downbeats, beatsPerBar) else 0f
        val confidence = (consistent * (0.75f + 0.25f * downbeatSupport)).coerceIn(0f, 1f)
        return BeatGrid(shifted, downbeats, bpm, confidence, beatsPerBar, source)
    }

    private fun refineFrame(values: FloatArray, frame: Int): Double {
        if (frame <= 0 || frame >= values.size - 1) return frame.toDouble()
        val left = values[frame - 1]
        val center = values[frame]
        val right = values[frame + 1]
        val denominator = left - 2f * center + right
        if (abs(denominator) < 1e-6f) return frame.toDouble()
        return frame + (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
    }

    private fun localPeriod(beats: DoubleArray): Double {
        val n = beats.size
        var sumX = 0.0
        var sumY = 0.0
        var sumXY = 0.0
        var sumXX = 0.0
        for (index in 0 until n) {
            sumX += index
            sumY += beats[index]
            sumXY += index * beats[index]
            sumXX += index.toDouble() * index
        }
        val denominator = n * sumXX - sumX * sumX
        return if (denominator == 0.0) median(DoubleArray(n - 1) { beats[it + 1] - beats[it] }) else (n * sumXY - sumX * sumY) / denominator
    }

    private fun refinePhase(beats: DoubleArray, period: Double, kick: FloatArray): DoubleArray {
        if (kick.size < 64) return beats
        val derivative = FloatArray(kick.size)
        for (index in 1 until kick.size) derivative[index] = max(0f, kick[index] - kick[index - 1])
        val segment = 8
        val result = beats.copyOf()
        var start = 0
        while (start < beats.size) {
            val end = min(beats.size, start + segment)
            var bestShift = 0
            var bestScore = Double.NEGATIVE_INFINITY
            var baseScore = 0.0
            for (shift in -PHASE_SEARCH..PHASE_SEARCH) {
                var score = 0.0
                for (index in start until end) {
                    val position = ((beats[index] * WindowFeatures.KICK_RATE).roundToInt() + shift)
                    if (position in derivative.indices) score += derivative[position]
                }
                if (shift == 0) baseScore = score
                if (score > bestScore) {
                    bestScore = score
                    bestShift = shift
                }
            }
            if (bestScore > baseScore * 1.15 && bestScore > 0.0) {
                val delta = bestShift / WindowFeatures.KICK_RATE
                for (index in start until end) result[index] = beats[index] + delta
            }
            start = end
        }
        return result
    }

    private fun estimateMeter(beats: DoubleArray, downbeats: DoubleArray): Int {
        if (downbeats.size < 3) return 4
        val counts = IntArray(8)
        for (index in 0 until downbeats.size - 1) {
            val from = nearestIndex(beats, downbeats[index])
            val to = nearestIndex(beats, downbeats[index + 1])
            val span = to - from
            if (span in 2..7) counts[span]++
        }
        val best = counts.indices.maxByOrNull { counts[it] } ?: 4
        return if (counts[best] == 0) 4 else best
    }

    private fun meterConsistency(beats: DoubleArray, downbeats: DoubleArray, beatsPerBar: Int): Float {
        var good = 0
        for (index in 0 until downbeats.size - 1) {
            val span = nearestIndex(beats, downbeats[index + 1]) - nearestIndex(beats, downbeats[index])
            if (span == beatsPerBar) good++
        }
        return good.toFloat() / (downbeats.size - 1)
    }

    internal fun nearestIndex(values: DoubleArray, target: Double): Int {
        var best = 0
        var bestDistance = Double.MAX_VALUE
        for (index in values.indices) {
            val distance = abs(values[index] - target)
            if (distance < bestDistance) {
                bestDistance = distance
                best = index
            }
        }
        return best
    }

    private const val MIN_BEATS = 8
    private const val MIN_PERIOD = 60.0 / 220.0
    private const val MAX_PERIOD = 60.0 / 50.0
    private const val PHASE_SEARCH = 4
}

object DspBeatTracker {
    fun track(features: WindowFeatures, windowStart: Double): BeatGrid? {
        val envelope = onsetEnvelope(features.onset)
        if (envelope.size < 400) return null
        val period = estimatePeriod(envelope) ?: return null
        val beatFrames = dynamicProgram(envelope, period)
        if (beatFrames.size < 8) return null
        val beats = DoubleArray(beatFrames.size) { refinePeak(envelope, beatFrames[it]) / WindowFeatures.FRAME_RATE }
        val downbeats = downbeatPhase(beats, features)
        return GridFitter.finish(beats, downbeats, windowStart, features.kickEnvelope, GridSource.DSP)?.let { grid ->
            val strength = beatStrength(envelope, beatFrames)
            BeatGrid(grid.beats, grid.downbeats, grid.bpm, grid.confidence * strength, grid.beatsPerBar, GridSource.DSP)
        }
    }

    internal fun onsetEnvelope(onset: FloatArray): FloatArray {
        val local = smooth(onset, 25)
        val result = FloatArray(onset.size) { max(0f, onset[it] - local[it]) }
        var mean = 0.0
        for (value in result) mean += value
        mean /= result.size
        var variance = 0.0
        for (value in result) variance += (value - mean) * (value - mean)
        val deviation = sqrt(variance / result.size).toFloat().coerceAtLeast(1e-6f)
        for (index in result.indices) result[index] = result[index] / deviation
        return result
    }

    internal fun estimatePeriod(envelope: FloatArray): Double? {
        val minLag = (WindowFeatures.FRAME_RATE * 60.0 / 200.0).toInt()
        val maxLag = (WindowFeatures.FRAME_RATE * 60.0 / 55.0).toInt()
        val smoothed = smooth(smooth(envelope, 1), 1)
        val correlation = DoubleArray(maxLag * 2 + 2)
        for (lag in 1 until correlation.size) {
            var sum = 0.0
            for (index in lag until smoothed.size) sum += smoothed[index] * smoothed[index - lag]
            correlation[lag] = sum / (smoothed.size - lag)
        }
        var bestLag = -1
        var bestScore = Double.NEGATIVE_INFINITY
        for (lag in minLag..maxLag) {
            val bpm = 60.0 * WindowFeatures.FRAME_RATE / lag
            val prior = exp(-0.5 * (ln(bpm / 120.0) / ln(2.0) / 0.9).let { it * it })
            val harmonic = correlation[lag] + 0.5 * correlation[min(lag * 2, correlation.size - 1)]
            val score = harmonic * prior
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        if (bestLag <= 0 || bestScore <= 0.0) return null
        val left = correlation[bestLag - 1]
        val center = correlation[bestLag]
        val right = correlation[bestLag + 1]
        val denominator = left - 2 * center + right
        val offset = if (abs(denominator) < 1e-12) 0.0 else (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
        return bestLag + offset
    }

    internal fun dynamicProgram(envelope: FloatArray, period: Double): IntArray {
        val size = envelope.size
        val score = DoubleArray(size)
        val previous = IntArray(size) { -1 }
        val minStep = (period * 0.5).roundToInt().coerceAtLeast(1)
        val maxStep = (period * 2.0).roundToInt()
        for (frame in 0 until size) {
            var best = 0.0
            var bestFrom = -1
            for (step in minStep..maxStep) {
                val from = frame - step
                if (from < 0) break
                val penalty = TIGHTNESS * ln(step / period).let { it * it }
                val candidate = score[from] - penalty
                if (bestFrom < 0 || candidate > best) {
                    best = candidate
                    bestFrom = from
                }
            }
            score[frame] = envelope[frame] + if (bestFrom >= 0) best else 0.0
            previous[frame] = bestFrom
        }
        var end = size - 1
        val tailStart = max(0, size - period.roundToInt())
        for (frame in tailStart until size) if (score[frame] > score[end]) end = frame
        val beats = ArrayList<Int>()
        var cursor = end
        while (cursor >= 0) {
            beats += cursor
            cursor = previous[cursor]
        }
        beats.reverse()
        val threshold = 0.25
        return beats.filterIndexed { index, frame ->
            val neighbor = smoothedAround(envelope, frame)
            index in 1 until beats.size - 1 || neighbor > threshold
        }.toIntArray()
    }

    private fun smoothedAround(envelope: FloatArray, frame: Int): Double {
        var sum = 0.0
        var count = 0
        for (index in max(0, frame - 2)..min(envelope.size - 1, frame + 2)) {
            sum += envelope[index]
            count++
        }
        return sum / count
    }

    private fun refinePeak(envelope: FloatArray, frame: Int): Double {
        var best = frame
        for (index in max(0, frame - 2)..min(envelope.size - 1, frame + 2)) if (envelope[index] > envelope[best]) best = index
        if (best <= 0 || best >= envelope.size - 1) return best.toDouble()
        val left = envelope[best - 1]
        val center = envelope[best]
        val right = envelope[best + 1]
        val denominator = left - 2f * center + right
        if (abs(denominator) < 1e-6f) return best.toDouble()
        return best + (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
    }

    private fun downbeatPhase(beats: DoubleArray, features: WindowFeatures): DoubleArray {
        val accents = DoubleArray(beats.size) { index ->
            val frame = (beats[index] * WindowFeatures.FRAME_RATE).roundToInt()
            var low = 0.0
            for (offset in -1..1) {
                val position = frame + offset
                if (position in features.lowOnset.indices) low += features.lowOnset[position]
            }
            low + 0.5 * chromaChange(features, beats[index])
        }
        val scores = DoubleArray(4)
        val counts = IntArray(4)
        for (index in beats.indices) {
            scores[index % 4] += accents[index]
            counts[index % 4]++
        }
        val phase = (0 until 4).maxByOrNull { if (counts[it] == 0) 0.0 else scores[it] / counts[it] } ?: 0
        return beats.filterIndexed { index, _ -> index % 4 == phase }.toDoubleArray()
    }

    private fun chromaChange(features: WindowFeatures, seconds: Double): Double {
        val frame = (seconds * WindowFeatures.CHROMA_RATE).toInt()
        if (frame <= 0 || frame >= features.chromaFrames) return 0.0
        var difference = 0.0
        var norm = 1e-9
        for (pitch in 0 until 12) {
            val current = features.chroma[frame * 12 + pitch]
            val before = features.chroma[(frame - 1) * 12 + pitch]
            difference += abs(current - before)
            norm += current + before
        }
        return difference / norm
    }

    private fun beatStrength(envelope: FloatArray, beats: IntArray): Float {
        var onBeat = 0.0
        for (frame in beats) onBeat += envelope[frame]
        onBeat /= beats.size
        var all = 0.0
        for (value in envelope) all += value
        all /= envelope.size
        return ((onBeat / (all + 1e-6) - 1.0) / 2.5).toFloat().coerceIn(0f, 1f)
    }

    private const val TIGHTNESS = 100.0
}

internal fun median(values: DoubleArray): Double {
    if (values.isEmpty()) return 0.0
    val sorted = values.sortedArray()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else 0.5 * (sorted[middle - 1] + sorted[middle])
}
