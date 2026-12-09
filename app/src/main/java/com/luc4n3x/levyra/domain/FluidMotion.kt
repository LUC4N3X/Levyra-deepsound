package com.luc4n3x.levyra.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ListEntranceStyle(val storageValue: String) {
    Default("default"),
    None("none"),
    Scale("scale"),
    Fade("fade"),
    Rise("rise"),
    FromLeft("from_left"),
    FromRight("from_right"),
    ReverseScale("reverse_scale");

    val custom: Boolean get() = this != Default && this != None

    val durationMillis: Int
        get() = when (this) {
            Rise, FromLeft, FromRight -> SlideEntranceMillis
            Default, None -> 0
            else -> ScaleEntranceMillis
        }

    val cascadeStepMillis: Int get() = durationMillis / 3

    fun frame(progress: Float): EntranceFrame {
        val t = progress.finiteOr(1f).coerceIn(0f, 1f)
        if (t >= 1f) return EntranceFrame.Rest
        return when (this) {
            Default, None -> EntranceFrame.Rest
            Scale -> scaled(t, 0.2f, 0.1f)
            ReverseScale -> scaled(t, -0.35f, -0.1f)
            Fade -> EntranceFrame(alpha = accelerateDecelerate(t))
            Rise -> slid(t, 0f, 2f)
            FromLeft -> slid(t, -0.7f, 0f)
            FromRight -> slid(t, 0.7f, 0f)
        }
    }

    companion object {
        fun fromStorage(value: String?): ListEntranceStyle =
            entries.firstOrNull { it.storageValue == value } ?: Default
    }
}

data class EntranceFrame(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f
) {
    companion object {
        val Rest = EntranceFrame()
    }
}

data class RecedeFrame(
    val alpha: Float,
    val scaleX: Float,
    val scaleY: Float,
    val offsetYFraction: Float
)

object FluidMotion {
    const val MaxSettleMillis: Int = 600
    const val MinSettleMillis: Int = 90
    const val PushMillis: Int = 300
    const val PushDepthScale: Float = 0.8f
    const val PushDepthAlpha: Float = 0.4f
    const val MaxCascadeSteps: Int = 12
    const val CascadeBurstGapMillis: Long = 32L

    fun quinticOut(fraction: Float): Float {
        val inverse = 1f - fraction.finiteOr(1f).coerceIn(0f, 1f)
        return 1f - inverse * inverse * inverse * inverse * inverse
    }

    fun overshoot(fraction: Float, tension: Float = 2f): Float {
        val t = fraction.finiteOr(1f).coerceIn(0f, 1f) - 1f
        return t * t * ((tension + 1f) * t + tension) + 1f
    }

    fun settleMillis(distance: Float, velocity: Float): Int {
        val travel = abs(distance.finiteOr(0f)).coerceAtMost(1f)
        if (travel <= 0f) return 0
        val speed = abs(velocity.finiteOr(0f))
        val millis = if (speed > MinTrackedVelocity) {
            val ratio = (travel / HalfTravel).coerceAtMost(1f)
            val weighted = HalfTravel + HalfTravel * sin((ratio - 0.5f) * SnapInfluence)
            4 * (1_000f * weighted / speed).roundToInt()
        } else {
            ((travel + 1f) * RestingSettleUnitMillis).roundToInt()
        }
        return millis.coerceIn(MinSettleMillis, MaxSettleMillis)
    }

    fun recede(expansion: Float): RecedeFrame {
        val rest = 1f - expansion.finiteOr(0f).coerceIn(0f, 1f)
        val scaleY = rest / 2f + 0.5f
        return RecedeFrame(
            alpha = (rest * 2f).coerceIn(0f, 1f),
            scaleX = rest / 1.5f + 1f / 3f,
            scaleY = scaleY,
            offsetYFraction = (rest - 1f) / 2f - (1f - scaleY) / 2f
        )
    }

    fun pushDepthScale(progress: Float): Float =
        1f - (1f - PushDepthScale) * progress.finiteOr(0f).coerceIn(0f, 1f)

    fun pushDepthAlpha(progress: Float): Float =
        1f - (1f - PushDepthAlpha) * progress.finiteOr(0f).coerceIn(0f, 1f)

    fun coverAlpha(edgeDistancePx: Float, bandPx: Float): Float {
        if (!bandPx.isFinite() || bandPx <= 0f) return 1f
        return (edgeDistancePx.finiteOr(bandPx) / bandPx).coerceIn(0f, 1f)
    }

    fun cascadeDelayMillis(order: Int, style: ListEntranceStyle): Long =
        order.coerceIn(0, MaxCascadeSteps).toLong() * style.cascadeStepMillis

    private const val HalfTravel = 0.5f
    private const val SnapInfluence = 0.3f * PI.toFloat() / 2f
    private const val MinTrackedVelocity = 0.05f
    private const val RestingSettleUnitMillis = 256f
}

fun accelerateDecelerate(fraction: Float): Float {
    val t = fraction.finiteOr(1f).coerceIn(0f, 1f)
    return (cos((t + 1f) * PI.toFloat()) / 2f) + 0.5f
}

private fun scaled(t: Float, fromX: Float, fromY: Float): EntranceFrame {
    val eased = FluidMotion.overshoot(t)
    val remaining = 1f - eased
    return EntranceFrame(
        alpha = t,
        scale = 0.6f + 0.4f * eased,
        offsetXFraction = fromX * remaining,
        offsetYFraction = fromY * remaining
    )
}

private fun slid(t: Float, fromX: Float, fromY: Float): EntranceFrame {
    val eased = accelerateDecelerate(t)
    val remaining = 1f - eased
    return EntranceFrame(
        alpha = eased,
        offsetXFraction = fromX * remaining,
        offsetYFraction = fromY * remaining
    )
}

private const val ScaleEntranceMillis = 140
private const val SlideEntranceMillis = 180

private fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
