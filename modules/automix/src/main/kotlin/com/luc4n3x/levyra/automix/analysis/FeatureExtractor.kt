package com.luc4n3x.levyra.automix.analysis

import com.luc4n3x.levyra.automix.dsp.Fft
import com.luc4n3x.levyra.automix.dsp.StreamingResampler
import com.luc4n3x.levyra.automix.dsp.periodicHann
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

class WindowFeatures(
    val frames: Int,
    val logMel: FloatArray,
    val onset: FloatArray,
    val lowOnset: FloatArray,
    val energy: FloatArray,
    val lowEnergy: FloatArray,
    val vocal: FloatArray,
    val peaks: FloatArray,
    val kickEnvelope: FloatArray,
    val chromaFrames: Int,
    val chroma: FloatArray
) {
    companion object {
        const val SAMPLE_RATE = 22_050
        const val HOP = 441
        const val FRAME_RATE = 50.0
        const val MEL_BINS = 128
        const val KICK_HOP = 147
        const val KICK_RATE = 150.0
        const val CHROMA_RATE = 11_025.0 / 2048.0
    }
}

class FeatureExtractor(inputRate: Int, private val channels: Int, private val maxSeconds: Double = 240.0) {
    private val midResampler = StreamingResampler(inputRate, WindowFeatures.SAMPLE_RATE)
    private val sideResampler = StreamingResampler(inputRate, WindowFeatures.SAMPLE_RATE)
    private val chromaResampler = StreamingResampler(WindowFeatures.SAMPLE_RATE, CHROMA_SAMPLE_RATE)
    private val fft = Fft(FFT_SIZE)
    private val window = periodicHann(FFT_SIZE)
    private val chromaFft = Fft(CHROMA_FFT_SIZE)
    private val chromaWindow = periodicHann(CHROMA_FFT_SIZE)
    private val melFilters = MelFilterBank.slaney()
    private val chromaMap = ChromaMap(CHROMA_FFT_SIZE, CHROMA_SAMPLE_RATE.toDouble())

    private var mid = FloatArray(1 shl 15)
    private var side = FloatArray(1 shl 15)
    private var midCount = 0
    private var sideCount = 0
    private var bufferBase = 0
    private var totalSamples = 0
    private var nextFrame = 0
    private var finished = false

    private val real = FloatArray(FFT_SIZE)
    private val imaginary = FloatArray(FFT_SIZE)
    private val midMagnitudes = FloatArray(FFT_SIZE / 2 + 1)
    private val sideMagnitudes = FloatArray(FFT_SIZE / 2 + 1)
    private val melFrame = FloatArray(WindowFeatures.MEL_BINS)
    private val previousMel = FloatArray(WindowFeatures.MEL_BINS)
    private var hasPrevious = false

    private val logMel = FloatList(WindowFeatures.MEL_BINS * 4096)
    private val onset = FloatList(4096)
    private val lowOnset = FloatList(4096)
    private val energy = FloatList(4096)
    private val lowEnergy = FloatList(4096)
    private val vocal = FloatList(4096)
    private val peaks = FloatList(4096)
    private val kick = FloatList(16384)

    private val kickFilter = OnePoleLowPass(150.0, WindowFeatures.SAMPLE_RATE)
    private var kickAccumulator = 0f
    private var kickCount = 0

    private var chromaBuffer = FloatArray(CHROMA_FFT_SIZE * 2)
    private var chromaCount = 0
    private val chromaReal = FloatArray(CHROMA_FFT_SIZE)
    private val chromaImaginary = FloatArray(CHROMA_FFT_SIZE)
    private val chromaValues = FloatList(12 * 512)
    private var chromaFrames = 0

    private val midScratch = FloatArray(4096)
    private val sideScratch = FloatArray(4096)
    private val maxSamples = (maxSeconds * WindowFeatures.SAMPLE_RATE).toInt()

    val acceptedSeconds: Double get() = totalSamples.toDouble() / WindowFeatures.SAMPLE_RATE

    fun accept(interleaved: FloatArray, frames: Int) {
        check(!finished)
        var offset = 0
        while (offset < frames) {
            val count = minOf(midScratch.size, frames - offset)
            for (frame in 0 until count) {
                val base = (offset + frame) * channels
                if (channels >= 2) {
                    val left = interleaved[base]
                    val right = interleaved[base + 1]
                    midScratch[frame] = 0.5f * (left + right)
                    sideScratch[frame] = 0.5f * (left - right)
                } else {
                    midScratch[frame] = interleaved[base]
                    sideScratch[frame] = 0f
                }
            }
            midResampler.process(midScratch, count, ::appendMid)
            sideResampler.process(sideScratch, count, ::appendSide)
            processAvailable(final = false)
            offset += count
        }
    }

    fun finish(): WindowFeatures {
        if (!finished) {
            midResampler.finish(::appendMid)
            sideResampler.finish(::appendSide)
            chromaResampler.finish(::appendChroma)
            finished = true
            processAvailable(final = true)
        }
        return WindowFeatures(
            frames = onset.size,
            logMel = logMel.toArray(),
            onset = onset.toArray(),
            lowOnset = lowOnset.toArray(),
            energy = energy.toArray(),
            lowEnergy = lowEnergy.toArray(),
            vocal = smooth(vocal.toArray(), 12),
            peaks = peaks.toArray(),
            kickEnvelope = kick.toArray(),
            chromaFrames = chromaFrames,
            chroma = chromaValues.toArray()
        )
    }

    private fun appendMid(samples: FloatArray, count: Int) {
        val allowed = minOf(count, maxSamples - totalSamples).coerceAtLeast(0)
        if (allowed == 0) return
        mid = ensure(mid, midCount + allowed)
        System.arraycopy(samples, 0, mid, midCount, allowed)
        midCount += allowed
        totalSamples += allowed
        for (index in 0 until allowed) {
            val filtered = kickFilter.process(samples[index])
            kickAccumulator += abs(filtered)
            if (++kickCount == WindowFeatures.KICK_HOP) {
                kick.add(kickAccumulator / WindowFeatures.KICK_HOP)
                kickAccumulator = 0f
                kickCount = 0
            }
        }
        chromaResampler.process(samples, allowed, ::appendChroma)
    }

    private fun appendSide(samples: FloatArray, count: Int) {
        val allowed = minOf(count, midCount + bufferBase - (sideCount + bufferBase)).coerceAtLeast(0)
        if (allowed == 0) return
        side = ensure(side, sideCount + allowed)
        System.arraycopy(samples, 0, side, sideCount, allowed)
        sideCount += allowed
    }

    private fun appendChroma(samples: FloatArray, count: Int) {
        var index = 0
        while (index < count) {
            val take = minOf(count - index, CHROMA_FFT_SIZE * 2 - chromaCount)
            System.arraycopy(samples, index, chromaBuffer, chromaCount, take)
            chromaCount += take
            index += take
            while (chromaCount >= CHROMA_FFT_SIZE) {
                chromaFrame()
                System.arraycopy(chromaBuffer, CHROMA_HOP, chromaBuffer, 0, chromaCount - CHROMA_HOP)
                chromaCount -= CHROMA_HOP
            }
        }
    }

    private fun chromaFrame() {
        for (index in 0 until CHROMA_FFT_SIZE) {
            chromaReal[index] = chromaBuffer[index] * chromaWindow[index]
            chromaImaginary[index] = 0f
        }
        chromaFft.transform(chromaReal, chromaImaginary)
        val values = FloatArray(12)
        chromaMap.accumulate(chromaReal, chromaImaginary, values)
        values.forEach(chromaValues::add)
        chromaFrames++
    }

    private fun sample(buffer: FloatArray, count: Int, absolute: Int, final: Boolean): Float {
        var index = absolute
        if (index < 0) index = -index
        if (final && index >= totalSamples) index = 2 * (totalSamples - 1) - index
        val local = index - bufferBase
        return if (local in 0 until count) buffer[local] else 0f
    }

    private fun processAvailable(final: Boolean) {
        val available = minOf(midCount, sideCount) + bufferBase
        while (true) {
            val center = nextFrame * WindowFeatures.HOP
            if (final) {
                if (center > totalSamples || totalSamples < HALF + 1) break
            } else if (center + HALF > available || available < HALF + 1) {
                break
            }
            analyzeFrame(center, final)
            nextFrame++
        }
        val keepFrom = (nextFrame * WindowFeatures.HOP - HALF - 1).coerceAtLeast(0) - bufferBase
        if (keepFrom > HALF * 2) {
            val start = minOf(keepFrom, minOf(midCount, sideCount))
            System.arraycopy(mid, start, mid, 0, midCount - start)
            System.arraycopy(side, start, side, 0, sideCount - start)
            midCount -= start
            sideCount -= start
            bufferBase += start
        }
    }

    private fun analyzeFrame(center: Int, final: Boolean) {
        var peak = 0f
        for (index in 0 until FFT_SIZE) {
            val absolute = center - HALF + index
            val midValue = sample(mid, midCount, absolute, final)
            val sideValue = sample(side, sideCount, absolute, final)
            if (index >= HALF - WindowFeatures.HOP / 2 && index < HALF + WindowFeatures.HOP / 2) {
                peak = max(peak, abs(midValue) + abs(sideValue))
            }
            real[index] = midValue * window[index]
            imaginary[index] = sideValue * window[index]
        }
        fft.transform(real, imaginary)
        fft.splitMagnitudes(real, imaginary, midMagnitudes, sideMagnitudes)
        var totalPower = 0f
        var lowPower = 0f
        var bandMid = 0f
        var bandSide = 0f
        var logSum = 0.0
        var linearSum = 0.0
        for (bin in midMagnitudes.indices) {
            midMagnitudes[bin] *= FRAME_NORM
            sideMagnitudes[bin] *= FRAME_NORM
            val power = midMagnitudes[bin] * midMagnitudes[bin]
            totalPower += power
            if (bin in LOW_BINS) lowPower += power
            if (bin in VOCAL_BINS) {
                bandMid += power
                bandSide += sideMagnitudes[bin] * sideMagnitudes[bin]
                logSum += ln(midMagnitudes[bin] + 1e-9)
                linearSum += midMagnitudes[bin]
            }
        }
        melFilters.apply(midMagnitudes, melFrame)
        var flux = 0f
        var lowFlux = 0f
        for (bin in 0 until WindowFeatures.MEL_BINS) {
            val value = ln1p(1000f * melFrame[bin])
            logMel.add(value)
            if (hasPrevious) {
                val rise = value - previousMel[bin]
                if (rise > 0f) {
                    flux += rise
                    if (bin < MelFilterBank.LOW_MEL_BINS) lowFlux += rise
                }
            }
            previousMel[bin] = value
        }
        hasPrevious = true
        onset.add(flux)
        lowOnset.add(lowFlux)
        energy.add(10f * kotlin.math.log10(totalPower + 1e-10f))
        lowEnergy.add(10f * kotlin.math.log10(lowPower + 1e-10f))
        peaks.add(peak)
        val vocalBins = VOCAL_BINS.last - VOCAL_BINS.first + 1
        val flatness = (exp(logSum / vocalBins) / (linearSum / vocalBins + 1e-9)).toFloat()
        val centerRatio = bandMid / (bandMid + bandSide + 1e-10f)
        val bandShare = bandMid / (totalPower + 1e-10f)
        val audible = totalPower > SILENCE_POWER
        vocal.add(
            if (audible) {
                (((centerRatio - 0.55f) / 0.4f).coerceIn(0f, 1f) *
                    ((0.75f - flatness) / 0.6f).coerceIn(0f, 1f) *
                    ((bandShare - 0.12f) / 0.45f).coerceIn(0f, 1f)).let { sqrt(it) }
            } else {
                0f
            }
        )
    }

    private fun ensure(buffer: FloatArray, required: Int): FloatArray {
        if (required <= buffer.size) return buffer
        var capacity = buffer.size
        while (capacity < required) capacity *= 2
        return buffer.copyOf(capacity)
    }

    companion object {
        private const val FFT_SIZE = 1024
        private const val HALF = FFT_SIZE / 2
        private const val FRAME_NORM = 1f / 32f
        private const val CHROMA_SAMPLE_RATE = 11_025
        private const val CHROMA_FFT_SIZE = 4096
        private const val CHROMA_HOP = 2048
        private const val SILENCE_POWER = 1e-7f
        private val LOW_BINS = 1..7
        private val VOCAL_BINS = 14..158
    }
}

class MelFilterBank private constructor(
    private val starts: IntArray,
    private val weights: Array<FloatArray>
) {
    fun apply(magnitudes: FloatArray, output: FloatArray) {
        for (mel in starts.indices) {
            val start = starts[mel]
            val filter = weights[mel]
            var sum = 0f
            for (index in filter.indices) sum += filter[index] * magnitudes[start + index]
            output[mel] = sum
        }
    }

    companion object {
        const val LOW_MEL_BINS = 6

        fun slaney(
            sampleRate: Int = WindowFeatures.SAMPLE_RATE,
            fftSize: Int = 1024,
            minHz: Double = 30.0,
            maxHz: Double = 11_000.0,
            bins: Int = WindowFeatures.MEL_BINS
        ): MelFilterBank {
            val frequencies = fftSize / 2 + 1
            val nyquist = sampleRate / 2.0
            val allFrequencies = DoubleArray(frequencies) { it * nyquist / (frequencies - 1) }
            val minMel = hzToMel(minHz)
            val maxMel = hzToMel(maxHz)
            val points = DoubleArray(bins + 2) { melToHz(minMel + (maxMel - minMel) * it / (bins + 1)) }
            val starts = IntArray(bins)
            val weights = Array(bins) { mel ->
                val values = DoubleArray(frequencies) { bin ->
                    val down = (allFrequencies[bin] - points[mel]) / (points[mel + 1] - points[mel])
                    val up = (points[mel + 2] - allFrequencies[bin]) / (points[mel + 2] - points[mel + 1])
                    max(0.0, minOf(down, up))
                }
                val first = values.indexOfFirst { it > 0.0 }.let { if (it < 0) 0 else it }
                val last = values.indexOfLast { it > 0.0 }.let { if (it < first) first else it }
                starts[mel] = first
                FloatArray(last - first + 1) { values[first + it].toFloat() }
            }
            return MelFilterBank(starts, weights)
        }

        private const val LINEAR_STEP = 200.0 / 3.0
        private const val LOG_START_HZ = 1000.0
        private const val LOG_START_MEL = LOG_START_HZ / LINEAR_STEP
        private val LOG_STEP = ln(6.4) / 27.0

        fun hzToMel(hz: Double): Double =
            if (hz < LOG_START_HZ) hz / LINEAR_STEP else LOG_START_MEL + ln(hz / LOG_START_HZ) / LOG_STEP

        fun melToHz(mel: Double): Double =
            if (mel < LOG_START_MEL) mel * LINEAR_STEP else LOG_START_HZ * exp(LOG_STEP * (mel - LOG_START_MEL))
    }
}

private class ChromaMap(fftSize: Int, sampleRate: Double) {
    private val bins: IntArray
    private val classes: IntArray
    private val weights: FloatArray

    init {
        val selectedBins = ArrayList<Int>()
        val selectedClasses = ArrayList<Int>()
        val selectedWeights = ArrayList<Float>()
        for (bin in 1 until fftSize / 2) {
            val frequency = bin * sampleRate / fftSize
            if (frequency < 55.0 || frequency > 2_000.0) continue
            val pitch = 12.0 * log2(frequency / 440.0) + 69.0
            val nearest = pitch.roundToInt()
            val deviation = abs(pitch - nearest)
            val weight = kotlin.math.cos(deviation * Math.PI).let { it * it }.toFloat()
            if (weight < 0.05f) continue
            selectedBins += bin
            selectedClasses += ((nearest % 12) + 12) % 12
            selectedWeights += weight
        }
        bins = selectedBins.toIntArray()
        classes = selectedClasses.toIntArray()
        weights = selectedWeights.toFloatArray()
    }

    fun accumulate(real: FloatArray, imaginary: FloatArray, output: FloatArray) {
        for (index in bins.indices) {
            val bin = bins[index]
            val magnitude = sqrt(real[bin] * real[bin] + imaginary[bin] * imaginary[bin])
            output[classes[index]] += weights[index] * magnitude
        }
    }
}

private class OnePoleLowPass(cutoff: Double, sampleRate: Int) {
    private val coefficient = exp(-2.0 * Math.PI * cutoff / sampleRate).toFloat()
    private var first = 0f
    private var second = 0f

    fun process(value: Float): Float {
        first = value + coefficient * (first - value)
        second = first + coefficient * (second - first)
        return second
    }
}

internal class FloatList(initialCapacity: Int) {
    private var values = FloatArray(initialCapacity.coerceAtLeast(16))
    var size = 0
        private set

    fun add(value: Float) {
        if (size == values.size) values = values.copyOf(values.size * 2)
        values[size++] = value
    }

    fun toArray(): FloatArray = values.copyOf(size)
}

internal fun smooth(values: FloatArray, radius: Int): FloatArray {
    if (values.isEmpty() || radius <= 0) return values
    val result = FloatArray(values.size)
    var sum = 0f
    var count = 0
    var head = 0
    var tail = 0
    for (index in values.indices) {
        while (head < values.size && head <= index + radius) {
            sum += values[head++]
            count++
        }
        while (tail < index - radius) {
            sum -= values[tail++]
            count--
        }
        result[index] = sum / count
    }
    return result
}
