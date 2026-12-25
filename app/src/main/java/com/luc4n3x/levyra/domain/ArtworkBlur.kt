package com.luc4n3x.levyra.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ArtworkBlurPlan(val width: Int, val height: Int, val radius: Int, val margin: Int, val unbounded: Boolean) {
    val outputWidth: Int get() = width + 2 * margin
    val outputHeight: Int get() = height + 2 * margin
}

data class ArtworkCrop(val left: Int, val top: Int, val right: Int, val bottom: Int)

fun artworkBlurPlan(areaWidth: Int, areaHeight: Int, blurRadiusPx: Float, unbounded: Boolean): ArtworkBlurPlan? {
    if (areaWidth <= 0 || areaHeight <= 0 || blurRadiusPx <= 0f) return null
    val sigma = blurRadiusPx * PLATFORM_RADIUS_TO_SIGMA + PLATFORM_SIGMA_OFFSET
    val longSide = max(areaWidth, areaHeight)
    val boxRadius = (PREFERRED_BOX_RADIUS downTo 1).firstOrNull { longSide * boxSigma(it) / sigma <= MAX_WORK_SIDE } ?: 1
    val exactLongSide = longSide * boxSigma(boxRadius) / sigma
    val workLongSide = exactLongSide.coerceAtLeast(MIN_WORK_SIDE).coerceAtMost(longSide.toFloat())
    val scale = workLongSide / longSide
    val workSigma = sigma * scale
    val radius = if (workLongSide == exactLongSide) {
        boxRadius
    } else {
        ((sqrt(1f + 4f * workSigma * workSigma) - 1f) / 2f).roundToInt().coerceAtLeast(1)
    }
    return ArtworkBlurPlan(
        width = (areaWidth * scale).roundToInt().coerceAtLeast(1),
        height = (areaHeight * scale).roundToInt().coerceAtLeast(1),
        radius = radius,
        margin = if (unbounded) radius * BOX_PASSES else EDGE_TEXEL,
        unbounded = unbounded
    )
}

private fun boxSigma(radius: Int): Float = sqrt((radius * (radius + 1)).toFloat())

fun coverCrop(sourceWidth: Int, sourceHeight: Int, areaWidth: Int, areaHeight: Int): ArtworkCrop {
    val scale = max(areaWidth.toFloat() / sourceWidth, areaHeight.toFloat() / sourceHeight)
    val cropWidth = (areaWidth / scale).roundToInt().coerceIn(1, sourceWidth)
    val cropHeight = (areaHeight / scale).roundToInt().coerceIn(1, sourceHeight)
    val left = (sourceWidth - cropWidth) / 2
    val top = (sourceHeight - cropHeight) / 2
    return ArtworkCrop(left, top, left + cropWidth, top + cropHeight)
}

fun blurredArtwork(crop: IntArray, cropWidth: Int, cropHeight: Int, plan: ArtworkBlurPlan): IntArray {
    require(crop.size == cropWidth * cropHeight)
    val premultiplied = crop.copyOf().also(::premultiply)
    val extension = if (plan.unbounded) 0 else plan.radius * BOX_PASSES + plan.margin
    val inset = if (plan.unbounded) plan.margin else 0
    val sampledWidth = plan.width + 2 * extension
    val sampledHeight = plan.height + 2 * extension
    val rows = resampleRows(premultiplied, cropWidth, cropHeight, cropWidth.toDouble() / plan.width, sampledWidth, extension)
    val columns = resampleRows(transposed(rows, sampledWidth, cropHeight), cropHeight, sampledWidth, cropHeight.toDouble() / plan.height, sampledHeight, extension)
    val sampled = transposed(columns, sampledHeight, sampledWidth)
    val canvasWidth = sampledWidth + 2 * inset
    val canvasHeight = sampledHeight + 2 * inset
    val canvas = if (inset == 0) sampled else IntArray(canvasWidth * canvasHeight).also { padded ->
        for (row in 0 until sampledHeight) {
            sampled.copyInto(padded, (row + inset) * canvasWidth + inset, row * sampledWidth, (row + 1) * sampledWidth)
        }
    }
    softBlurPixels(canvas, canvasWidth, canvasHeight, plan.radius, BOX_PASSES)
    unpremultiply(canvas)
    if (plan.unbounded) return canvas
    val trim = extension - plan.margin
    return IntArray(plan.outputWidth * plan.outputHeight) { index ->
        canvas[(index / plan.outputWidth + trim) * canvasWidth + index % plan.outputWidth + trim]
    }
}

private fun resampleRows(source: IntArray, width: Int, height: Int, span: Double, count: Int, shift: Int): IntArray {
    val target = IntArray(count * height)
    val sums = DoubleArray(4)
    for (row in 0 until height) {
        val origin = row * width
        for (index in 0 until count) {
            val start = (index - shift) * span
            val end = start + span
            sums.fill(0.0)
            var position = floor(start).toInt()
            while (position < end) {
                val weight = min(end, position + 1.0) - max(start, position.toDouble())
                val color = source[origin + position.coerceIn(0, width - 1)]
                sums[0] += (color ushr 24) * weight
                sums[1] += ((color shr 16) and 0xFF) * weight
                sums[2] += ((color shr 8) and 0xFF) * weight
                sums[3] += (color and 0xFF) * weight
                position++
            }
            fun channel(value: Double) = (value / span).roundToInt().coerceIn(0, 0xFF)
            target[row * count + index] =
                (channel(sums[0]) shl 24) or (channel(sums[1]) shl 16) or (channel(sums[2]) shl 8) or channel(sums[3])
        }
    }
    return target
}

private fun transposed(pixels: IntArray, width: Int, height: Int): IntArray =
    IntArray(pixels.size) { index -> pixels[(index % height) * width + index / height] }

fun softBlurPixels(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int) {
    if (radius <= 0 || width <= 0 || height <= 0) return
    val scratch = IntArray(pixels.size)
    repeat(passes) {
        runningMeanPass(pixels, scratch, lines = height, length = width, lineStride = width, step = 1, radius = radius)
        runningMeanPass(scratch, pixels, lines = width, length = height, lineStride = 1, step = width, radius = radius)
    }
}

private fun runningMeanPass(
    source: IntArray,
    target: IntArray,
    lines: Int,
    length: Int,
    lineStride: Int,
    step: Int,
    radius: Int
) {
    val window = radius * 2 + 1
    val half = window / 2
    for (line in 0 until lines) {
        val origin = line * lineStride
        fun at(index: Int): Int = source[origin + index.coerceIn(0, length - 1) * step]
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = at(offset)
            alpha += color ushr 24
            red += (color shr 16) and 0xFF
            green += (color shr 8) and 0xFF
            blue += color and 0xFF
        }
        for (index in 0 until length) {
            target[origin + index * step] =
                ((alpha + half) / window shl 24) or ((red + half) / window shl 16) or
                    ((green + half) / window shl 8) or (blue + half) / window
            val outgoing = at(index - radius)
            val incoming = at(index + radius + 1)
            alpha += (incoming ushr 24) - (outgoing ushr 24)
            red += ((incoming shr 16) and 0xFF) - ((outgoing shr 16) and 0xFF)
            green += ((incoming shr 8) and 0xFF) - ((outgoing shr 8) and 0xFF)
            blue += (incoming and 0xFF) - (outgoing and 0xFF)
        }
    }
}

private fun premultiply(pixels: IntArray) {
    for (index in pixels.indices) {
        val color = pixels[index]
        val alpha = color ushr 24
        if (alpha == 0xFF) continue
        fun scaled(shift: Int) = (((color shr shift) and 0xFF) * alpha + 127) / 255 shl shift
        pixels[index] = (alpha shl 24) or scaled(16) or scaled(8) or scaled(0)
    }
}

private fun unpremultiply(pixels: IntArray) {
    for (index in pixels.indices) {
        val color = pixels[index]
        val alpha = color ushr 24
        if (alpha == 0xFF) continue
        if (alpha == 0) {
            pixels[index] = 0
            continue
        }
        fun restored(shift: Int) = min(0xFF, (((color shr shift) and 0xFF) * 255 + alpha / 2) / alpha) shl shift
        pixels[index] = (alpha shl 24) or restored(16) or restored(8) or restored(0)
    }
}

private const val PLATFORM_RADIUS_TO_SIGMA = 0.57735f
private const val PLATFORM_SIGMA_OFFSET = 0.5f
private const val BOX_PASSES = 3
private const val EDGE_TEXEL = 1
private const val PREFERRED_BOX_RADIUS = 3
private const val MIN_WORK_SIDE = 16f
private const val MAX_WORK_SIDE = 256f
