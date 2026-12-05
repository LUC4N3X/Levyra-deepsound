package com.luc4n3x.levyra.automix.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Fft(val size: Int) {
    private val levels: Int
    private val cosTable = FloatArray(size / 2)
    private val sinTable = FloatArray(size / 2)
    private val reversed = IntArray(size)

    init {
        require(size >= 2 && size and (size - 1) == 0) { "FFT size must be a power of two" }
        levels = Integer.numberOfTrailingZeros(size)
        for (index in 0 until size / 2) {
            val angle = 2.0 * PI * index / size
            cosTable[index] = cos(angle).toFloat()
            sinTable[index] = sin(angle).toFloat()
        }
        for (index in 0 until size) {
            reversed[index] = Integer.reverse(index) ushr (32 - levels)
        }
    }

    fun transform(real: FloatArray, imaginary: FloatArray) {
        for (index in 0 until size) {
            val target = reversed[index]
            if (target > index) {
                val r = real[index]
                real[index] = real[target]
                real[target] = r
                val i = imaginary[index]
                imaginary[index] = imaginary[target]
                imaginary[target] = i
            }
        }
        var half = 1
        while (half < size) {
            val step = size / (half * 2)
            var start = 0
            while (start < size) {
                var twiddle = 0
                for (offset in start until start + half) {
                    val pair = offset + half
                    val c = cosTable[twiddle]
                    val s = sinTable[twiddle]
                    val pairReal = real[pair] * c + imaginary[pair] * s
                    val pairImaginary = imaginary[pair] * c - real[pair] * s
                    real[pair] = real[offset] - pairReal
                    imaginary[pair] = imaginary[offset] - pairImaginary
                    real[offset] += pairReal
                    imaginary[offset] += pairImaginary
                    twiddle += step
                }
                start += half * 2
            }
            half *= 2
        }
    }

    fun splitMagnitudes(
        real: FloatArray,
        imaginary: FloatArray,
        firstMagnitudes: FloatArray,
        secondMagnitudes: FloatArray
    ) {
        val bins = size / 2 + 1
        for (bin in 0 until bins) {
            val mirror = (size - bin) and (size - 1)
            val firstReal = 0.5f * (real[bin] + real[mirror])
            val firstImaginary = 0.5f * (imaginary[bin] - imaginary[mirror])
            val secondReal = 0.5f * (imaginary[bin] + imaginary[mirror])
            val secondImaginary = -0.5f * (real[bin] - real[mirror])
            firstMagnitudes[bin] = kotlin.math.sqrt(firstReal * firstReal + firstImaginary * firstImaginary)
            secondMagnitudes[bin] = kotlin.math.sqrt(secondReal * secondReal + secondImaginary * secondImaginary)
        }
    }
}

fun periodicHann(length: Int): FloatArray =
    FloatArray(length) { index -> (0.5 - 0.5 * cos(2.0 * PI * index / length)).toFloat() }
