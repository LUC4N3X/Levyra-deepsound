package com.luc4n3x.levyra.automix.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class StereoBiquad {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private val z1 = FloatArray(2)
    private val z2 = FloatArray(2)
    var bypassed = true
        private set

    fun bypass() {
        b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
        bypassed = true
    }

    fun reset() {
        z1.fill(0f)
        z2.fill(0f)
    }

    fun highPass(sampleRate: Int, frequency: Double, q: Double = 0.7071) {
        val omega = 2.0 * PI * frequency.coerceIn(10.0, sampleRate * 0.45) / sampleRate
        val alpha = sin(omega) / (2.0 * q)
        val cosine = cos(omega)
        val a0 = 1.0 + alpha
        set((1.0 + cosine) / 2.0 / a0, -(1.0 + cosine) / a0, (1.0 + cosine) / 2.0 / a0, -2.0 * cosine / a0, (1.0 - alpha) / a0)
    }

    fun lowPass(sampleRate: Int, frequency: Double, q: Double = 0.7071) {
        val omega = 2.0 * PI * frequency.coerceIn(10.0, sampleRate * 0.45) / sampleRate
        val alpha = sin(omega) / (2.0 * q)
        val cosine = cos(omega)
        val a0 = 1.0 + alpha
        set((1.0 - cosine) / 2.0 / a0, (1.0 - cosine) / a0, (1.0 - cosine) / 2.0 / a0, -2.0 * cosine / a0, (1.0 - alpha) / a0)
    }

    fun lowShelf(sampleRate: Int, frequency: Double, gainDb: Double, slope: Double = 1.0) {
        val amplitude = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * frequency.coerceIn(10.0, sampleRate * 0.45) / sampleRate
        val cosine = cos(omega)
        val alpha = sin(omega) / 2.0 * sqrt((amplitude + 1.0 / amplitude) * (1.0 / slope - 1.0) + 2.0)
        val root = 2.0 * sqrt(amplitude) * alpha
        val a0 = (amplitude + 1) + (amplitude - 1) * cosine + root
        set(
            amplitude * ((amplitude + 1) - (amplitude - 1) * cosine + root) / a0,
            2 * amplitude * ((amplitude - 1) - (amplitude + 1) * cosine) / a0,
            amplitude * ((amplitude + 1) - (amplitude - 1) * cosine - root) / a0,
            -2 * ((amplitude - 1) + (amplitude + 1) * cosine) / a0,
            ((amplitude + 1) + (amplitude - 1) * cosine - root) / a0
        )
    }

    private fun set(nb0: Double, nb1: Double, nb2: Double, na1: Double, na2: Double) {
        b0 = nb0.toFloat(); b1 = nb1.toFloat(); b2 = nb2.toFloat(); a1 = na1.toFloat(); a2 = na2.toFloat()
        bypassed = false
    }

    fun process(buffer: FloatArray, offset: Int, frames: Int) {
        if (bypassed) return
        var left1 = z1[0]
        var left2 = z2[0]
        var right1 = z1[1]
        var right2 = z2[1]
        var index = offset * 2
        for (frame in 0 until frames) {
            val left = buffer[index]
            val leftOut = b0 * left + left1
            left1 = b1 * left - a1 * leftOut + left2
            left2 = b2 * left - a2 * leftOut
            buffer[index] = leftOut
            val right = buffer[index + 1]
            val rightOut = b0 * right + right1
            right1 = b1 * right - a1 * rightOut + right2
            right2 = b2 * right - a2 * rightOut
            buffer[index + 1] = rightOut
            index += 2
        }
        z1[0] = if (left1.isFinite()) left1 else 0f
        z2[0] = if (left2.isFinite()) left2 else 0f
        z1[1] = if (right1.isFinite()) right1 else 0f
        z2[1] = if (right2.isFinite()) right2 else 0f
    }
}
