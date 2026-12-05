package com.luc4n3x.levyra.automix.analysis

import kotlin.math.abs

enum class GridSource { NEURAL, DSP }

enum class SectionKind { INTRO, OUTRO, CHORUS, INSTRUMENTAL, VOCAL }

class BeatGrid(
    val beats: DoubleArray,
    val downbeats: DoubleArray,
    val bpm: Double,
    val confidence: Float,
    val beatsPerBar: Int,
    val source: GridSource
) {
    val beatSeconds: Double get() = 60.0 / bpm

    fun nearestBeatIndex(seconds: Double): Int {
        if (beats.isEmpty()) return -1
        var low = 0
        var high = beats.size - 1
        while (low < high) {
            val middle = (low + high) ushr 1
            if (beats[middle] < seconds) low = middle + 1 else high = middle
        }
        return if (low > 0 && abs(beats[low - 1] - seconds) < abs(beats[low] - seconds)) low - 1 else low
    }

    fun isDownbeat(index: Int): Boolean {
        if (index !in beats.indices) return false
        val time = beats[index]
        return downbeats.any { abs(it - time) < 0.03 }
    }

    fun barIndexOf(beatIndex: Int): Int {
        val first = firstDownbeatIndex()
        if (first < 0) return beatIndex / beatsPerBar
        return Math.floorDiv(beatIndex - first, beatsPerBar)
    }

    fun firstDownbeatIndex(): Int {
        if (downbeats.isEmpty()) return -1
        return nearestBeatIndex(downbeats[0])
    }
}

data class MusicalKey(val pitchClass: Int, val minor: Boolean, val confidence: Float) {
    val camelotNumber: Int
        get() {
            val major = if (minor) (pitchClass + 3) % 12 else pitchClass
            return ((major * 7) % 12 + 7) % 12 + 1
        }

    val camelot: String get() = "$camelotNumber${if (minor) 'A' else 'B'}"

    val label: String get() = PITCH_NAMES[pitchClass] + if (minor) "m" else ""

    fun distanceTo(other: MusicalKey): Int {
        val difference = abs(camelotNumber - other.camelotNumber)
        return minOf(difference, 12 - difference) + if (minor != other.minor) 1 else 0
    }

    companion object {
        private val PITCH_NAMES = arrayOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    }
}

class Section(val startSeconds: Double, val endSeconds: Double, val kind: SectionKind)

class WindowAnalysis(
    val startSeconds: Double,
    val endSeconds: Double,
    val grid: BeatGrid?,
    val curveRate: Float,
    val energy: FloatArray,
    val bass: FloatArray,
    val vocal: FloatArray,
    val waveformRate: Float,
    val waveform: ByteArray,
    val key: MusicalKey?,
    val sections: List<Section>,
    val contentStartSeconds: Double,
    val contentEndSeconds: Double
) {
    fun curveIndex(seconds: Double): Int = ((seconds - startSeconds) * curveRate).toInt()

    fun meanOver(curve: FloatArray, fromSeconds: Double, toSeconds: Double): Float {
        if (curve.isEmpty()) return 0f
        val from = curveIndex(fromSeconds).coerceIn(0, curve.size - 1)
        val to = curveIndex(toSeconds).coerceIn(from + 1, curve.size)
        var sum = 0f
        for (index in from until to) sum += curve[index]
        return sum / (to - from)
    }

    fun covers(seconds: Double): Boolean = seconds >= startSeconds && seconds <= endSeconds
}

class TrackAnalysis(
    val trackKey: String,
    val durationSeconds: Double,
    val head: WindowAnalysis?,
    val tail: WindowAnalysis?,
    val bpm: Double,
    val key: MusicalKey?,
    val introEndSeconds: Double?,
    val outroStartSeconds: Double?,
    val vocalness: Float,
    val analyzedAtMillis: Long,
    val version: Int = CURRENT_VERSION
) {
    val neural: Boolean
        get() = head?.grid?.source == GridSource.NEURAL || tail?.grid?.source == GridSource.NEURAL

    companion object {
        const val CURRENT_VERSION = 1
    }
}
