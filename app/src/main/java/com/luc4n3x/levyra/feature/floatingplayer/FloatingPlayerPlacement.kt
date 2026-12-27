package com.luc4n3x.levyra.feature.floatingplayer

import kotlin.math.roundToInt

internal data class FloatingPlayerAnchor(val x: Float = 0f, val y: Float = 0.12f)

internal fun floatingPlayerOffset(fraction: Float, available: Int, size: Int): Int =
    (fraction.coerceIn(0f, 1f) * (available - size).coerceAtLeast(0)).roundToInt()

internal fun floatingPlayerFraction(fraction: Float, delta: Float, available: Int, size: Int): Float {
    val free = available - size
    return if (free <= 0) fraction else (fraction + delta / free).coerceIn(0f, 1f)
}

internal fun floatingPlayerVisible(
    enabled: Boolean,
    appVisible: Boolean,
    dismissed: Boolean,
    hasTrack: Boolean
): Boolean = enabled && !appVisible && !dismissed && hasTrack
