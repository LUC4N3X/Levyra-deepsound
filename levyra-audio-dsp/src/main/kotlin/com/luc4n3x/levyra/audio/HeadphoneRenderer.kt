package com.luc4n3x.levyra.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class HeadphoneRenderer(val sampleRate: Int) {
    private val near: FloatArray
    private val far: FloatArray
    private val historyLeft: FloatArray
    private val historyRight: FloatArray
    private var cursor = 0
    private var gain = 1f
    private val release = 1f / (sampleRate * 0.05f)

    var left: Float = 0f
        private set
    var right: Float = 0f
        private set

    val tailFrames: Int get() = near.size - 1

    init {
        require(sampleRate in 8_000..192_000)
        near = resample(Hrir.near, sampleRate)
        far = resample(Hrir.far, sampleRate)
        historyLeft = FloatArray(near.size)
        historyRight = FloatArray(near.size)
    }

    fun process(inputLeft: Float, inputRight: Float) {
        historyLeft[cursor] = if (inputLeft.isFinite()) inputLeft.coerceIn(-1f, 1f) else 0f
        historyRight[cursor] = if (inputRight.isFinite()) inputRight.coerceIn(-1f, 1f) else 0f
        var l = 0f
        var r = 0f
        var historyIndex = cursor
        for (tap in near.indices) {
            val hl = historyLeft[historyIndex]
            val hr = historyRight[historyIndex]
            l += near[tap] * hl + far[tap] * hr
            r += far[tap] * hl + near[tap] * hr
            if (--historyIndex < 0) historyIndex = near.lastIndex
        }
        cursor++
        if (cursor == near.size) cursor = 0
        l *= 0.5f
        r *= 0.5f
        val ceiling = 1f / max(1f, max(abs(l), abs(r)))
        gain = min(ceiling, gain + release)
        left = (l * gain).coerceIn(-1f, 1f)
        right = (r * gain).coerceIn(-1f, 1f)
    }

    fun reset() {
        historyLeft.fill(0f)
        historyRight.fill(0f)
        cursor = 0
        gain = 1f
        left = 0f
        right = 0f
    }

    private fun resample(source: FloatArray, rate: Int): FloatArray {
        if (rate == Hrir.rate) return source.copyOf()
        val ratio = rate.toDouble() / Hrir.rate
        val cutoff = min(1.0, ratio)
        return FloatArray(kotlin.math.ceil(source.size * ratio).toInt()) { output ->
            val position = output / ratio
            val center = position.toInt()
            var value = 0.0
            for (tap in center - 24..center + 24) {
                if (tap !in source.indices) continue
                val distance = position - tap
                if (abs(distance) > 24) continue
                val x = PI * distance * cutoff
                val sinc = if (abs(x) < 1e-10) 1.0 else sin(x) / x
                val window = 0.5 + 0.5 * cos(PI * distance / 24)
                value += source[tap] * cutoff * sinc * window / ratio
            }
            value.toFloat()
        }
    }

    private object Hrir {
        val rate: Int
        val near: FloatArray
        val far: FloatArray

        init {
            val bytes = requireNotNull(HeadphoneRenderer::class.java.getResourceAsStream("sadie-d1-front.f32")) {
                "Missing headphone response resource"
            }.use { it.readBytes() }
            val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(data.int == 0x3152484c)
            rate = data.int
            val taps = data.int
            require(rate == 48_000 && taps == 256 && data.remaining() == taps * 8)
            near = FloatArray(taps) { data.float }
            far = FloatArray(taps) { data.float }
            require(near.all { it.isFinite() } && far.all { it.isFinite() })
        }
    }
}
