package com.luc4n3x.levyra.automix

import com.luc4n3x.levyra.automix.analysis.FeatureExtractor
import com.luc4n3x.levyra.automix.analysis.WindowFeatures
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object Fixtures {
    const val RATE = 44_100

    fun beatTrack(
        bpm: Double,
        seconds: Double,
        firstBeat: Double = 0.25,
        beatsPerBar: Int = 4,
        trackOffset: Double = 0.0,
        seed: Int = 7
    ): FloatArray {
        val frames = (seconds * RATE).toInt()
        val out = FloatArray(frames * 2)
        val random = Random(seed)
        val period = 60.0 / bpm
        val firstIndex = kotlin.math.ceil((trackOffset - firstBeat) / period - 1e-9).toInt().coerceAtLeast(0)
        var index = firstIndex
        while (true) {
            val beatTime = firstBeat + index * period - trackOffset
            if (beatTime >= seconds) break
            val accent = if (index % beatsPerBar == 0) 1.0 else 0.6
            val start = (beatTime * RATE).toInt()
            for (offset in 0 until (0.25 * RATE).toInt()) {
                val frame = start + offset
                if (frame < 0 || frame >= frames) continue
                val t = offset.toDouble() / RATE
                val kick = sin(2 * PI * (55.0 + 90.0 * exp(-t * 40)) * t) * exp(-t * 14) * 0.7 * accent
                val hat = if (index % 2 == 1) (random.nextDouble() * 2 - 1) * exp(-t * 90) * 0.15 else 0.0
                val value = (kick + hat).toFloat()
                out[frame * 2] += value
                out[frame * 2 + 1] += value
            }
            index++
        }
        val pad = 0.05
        for (frame in 0 until frames) {
            val t = frame.toDouble() / RATE + trackOffset
            val value = (sin(2 * PI * 220.0 * t) * pad).toFloat()
            out[frame * 2] += value
            out[frame * 2 + 1] += value
        }
        return out
    }

    fun truthBeats(bpm: Double, firstBeat: Double, from: Double, to: Double): DoubleArray {
        val period = 60.0 / bpm
        val result = ArrayList<Double>()
        var time = firstBeat
        while (time < to) {
            if (time >= from) result += time
            time += period
        }
        return result.toDoubleArray()
    }

    fun chordTrack(rootMidi: List<Int>, seconds: Double): FloatArray {
        val frames = (seconds * RATE).toInt()
        val out = FloatArray(frames * 2)
        val notes = rootMidi.map { 440.0 * 2.0.pow((it - 69) / 12.0) }
        for (frame in 0 until frames) {
            val t = frame.toDouble() / RATE
            var value = 0.0
            for ((index, frequency) in notes.withIndex()) {
                val weight = if (index == 0) 0.3 else 0.18
                value += weight * (sin(2 * PI * frequency * t) + 0.3 * sin(4 * PI * frequency * t))
            }
            out[frame * 2] = (value * 0.6).toFloat()
            out[frame * 2 + 1] = (value * 0.6).toFloat()
        }
        return out
    }

    fun sine(frequency: Double, seconds: Double, amplitude: Double, rate: Int = RATE): FloatArray {
        val frames = (seconds * rate).toInt()
        return FloatArray(frames * 2) { index -> (amplitude * sin(2 * PI * frequency * (index / 2).toDouble() / rate)).toFloat() }
    }

    fun toPcm16(interleaved: FloatArray): ShortArray =
        ShortArray(interleaved.size) { (interleaved[it] * 32767f).toInt().coerceIn(-32768, 32767).toShort() }

    fun features(interleaved: FloatArray, rate: Int = RATE): WindowFeatures {
        val extractor = FeatureExtractor(rate, 2)
        val chunk = 4096
        var frame = 0
        val frames = interleaved.size / 2
        val buffer = FloatArray(chunk * 2)
        while (frame < frames) {
            val count = minOf(chunk, frames - frame)
            System.arraycopy(interleaved, frame * 2, buffer, 0, count * 2)
            extractor.accept(buffer, count)
            frame += count
        }
        return extractor.finish()
    }
}
