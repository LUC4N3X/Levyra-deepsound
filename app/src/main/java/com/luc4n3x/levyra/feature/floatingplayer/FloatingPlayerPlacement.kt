package com.luc4n3x.levyra.feature.floatingplayer

import kotlin.math.roundToInt

internal data class FloatingPlayerAnchor(val x: Float = 0f, val y: Float = 0.12f)

internal fun floatingPlayerOffset(fraction: Float, available: Int, size: Int): Int =
    (fraction.coerceIn(0f, 1f) * (available - size).coerceAtLeast(0)).roundToInt()

internal fun floatingPlayerFraction(fraction: Float, delta: Float, available: Int, size: Int): Float {
    val free = available - size
    return if (free <= 0) fraction else (fraction + delta / free).coerceIn(0f, 1f)
}

internal data class FloatingPlayerWidth(val screen: Int, val pill: Int, val cover: Int, val coverOnRight: Boolean) {
    private val free = (screen - pill).coerceAtLeast(0).toFloat()

    fun left(coverFraction: Float): Float {
        val coverLeft = coverFraction.coerceIn(0f, 1f) * (screen - cover).coerceAtLeast(0)
        return (if (coverOnRight) coverLeft + cover - pill else coverLeft).coerceIn(0f, free)
    }

    fun drag(coverFraction: Float, delta: Float): Float {
        if (free == 0f) return coverFraction
        val left = left(coverFraction) + delta
        return when {
            left <= 0f -> 0f
            left >= free -> 1f
            else -> (if (coverOnRight) left + pill - cover else left) / (screen - cover)
        }
    }
}

internal fun floatingPlayerVisible(
    enabled: Boolean,
    appVisible: Boolean,
    dismissed: Boolean,
    hasTrack: Boolean
): Boolean = enabled && !appVisible && !dismissed && hasTrack
