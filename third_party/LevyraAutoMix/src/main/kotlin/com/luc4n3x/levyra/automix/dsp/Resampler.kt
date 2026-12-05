package com.luc4n3x.levyra.automix.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class SincKernel(val halfTaps: Int, cutoff: Double, private val phases: Int = 512) {
    private val table: FloatArray

    init {
        require(halfTaps in 4..64)
        val width = halfTaps * 2
        table = FloatArray((phases + 1) * width)
        val beta = 8.6
        val denominator = besselI0(beta)
        for (phase in 0..phases) {
            val fraction = phase.toDouble() / phases
            for (tap in 0 until width) {
                val distance = tap - halfTaps + 1 - fraction
                val window = if (abs(distance) >= halfTaps) {
                    0.0
                } else {
                    val ratio = distance / halfTaps
                    besselI0(beta * sqrt(1.0 - ratio * ratio)) / denominator
                }
                val argument = PI * distance * cutoff
                val sinc = if (abs(argument) < 1e-9) 1.0 else sin(argument) / argument
                table[phase * width + tap] = (cutoff * sinc * window).toFloat()
            }
        }
    }

    fun interpolate(source: FloatArray, base: Int, fraction: Double, stride: Int = 1, offset: Int = 0): Float {
        val width = halfTaps * 2
        val scaled = fraction * phases
        val phase = scaled.toInt().coerceIn(0, phases - 1)
        val blend = (scaled - phase).toFloat()
        val first = phase * width
        val second = first + width
        var accumulator = 0f
        var index = (base - halfTaps + 1) * stride + offset
        for (tap in 0 until width) {
            val weight = table[first + tap] + (table[second + tap] - table[first + tap]) * blend
            accumulator += source[index] * weight
            index += stride
        }
        return accumulator
    }

    private fun besselI0(x: Double): Double {
        var sum = 1.0
        var term = 1.0
        val half = x / 2.0
        var k = 1
        while (k < 64) {
            term *= (half / k) * (half / k)
            sum += term
            if (term < sum * 1e-12) break
            k++
        }
        return sum
    }
}

class StreamingResampler(
    private val inputRate: Int,
    private val outputRate: Int,
    halfTaps: Int = 16
) {
    private val step = inputRate.toDouble() / outputRate
    private val kernel = SincKernel(halfTaps, min(1.0, outputRate.toDouble() / inputRate) * 0.94)
    private val margin = halfTaps + 1
    private var history = FloatArray(4096)
    private var historyLength = margin
    private var position = margin.toDouble()
    private val passthrough = inputRate == outputRate

    fun process(input: FloatArray, count: Int, sink: (FloatArray, Int) -> Unit) {
        if (passthrough) {
            sink(input, count)
            return
        }
        ensureCapacity(historyLength + count)
        System.arraycopy(input, 0, history, historyLength, count)
        historyLength += count
        emit(historyLength - margin, sink)
    }

    fun finish(sink: (FloatArray, Int) -> Unit) {
        if (passthrough) return
        ensureCapacity(historyLength + margin)
        java.util.Arrays.fill(history, historyLength, historyLength + margin, 0f)
        historyLength += margin
        emit(historyLength - margin, sink)
    }

    private val output = FloatArray(2048)

    private fun emit(limit: Int, sink: (FloatArray, Int) -> Unit) {
        var produced = 0
        while (position < limit) {
            val base = floor(position).toInt()
            output[produced++] = kernel.interpolate(history, base, position - base)
            position += step
            if (produced == output.size) {
                sink(output, produced)
                produced = 0
            }
        }
        if (produced > 0) sink(output, produced)
        val keepFrom = (floor(position).toInt() - margin).coerceAtLeast(0)
        if (keepFrom > 0) {
            System.arraycopy(history, keepFrom, history, 0, historyLength - keepFrom)
            historyLength -= keepFrom
            position -= keepFrom
        }
    }

    private fun ensureCapacity(required: Int) {
        if (required <= history.size) return
        var capacity = history.size
        while (capacity < required) capacity *= 2
        history = history.copyOf(capacity)
    }
}

fun resampleInterleaved(
    source: ShortArray,
    frames: Int,
    channels: Int,
    inputRate: Int,
    outputRate: Int
): ShortArray {
    if (inputRate == outputRate) return source.copyOf(frames * channels)
    val step = inputRate.toDouble() / outputRate
    val outputFrames = floor((frames - 1) / step).toInt() + 1
    val kernel = SincKernel(24, min(1.0, outputRate.toDouble() / inputRate) * 0.95)
    val halfTaps = kernel.halfTaps
    val padded = FloatArray((frames + 2 * halfTaps + 2) * channels)
    for (index in 0 until frames * channels) {
        padded[index + halfTaps * channels] = source[index] / 32768f
    }
    val result = ShortArray(outputFrames * channels)
    for (frame in 0 until outputFrames) {
        val position = frame * step + halfTaps
        val base = floor(position).toInt()
        val fraction = position - base
        for (channel in 0 until channels) {
            val value = kernel.interpolate(padded, base, fraction, channels, channel)
            result[frame * channels + channel] = (value * 32768f).toInt().coerceIn(-32768, 32767).toShort()
        }
    }
    return result
}
