package com.luc4n3x.levyra.domain

import java.util.Locale
import kotlin.math.roundToInt

const val MIN_ANIMATION_SPEED = 0.5f
const val MAX_ANIMATION_SPEED = 2f
const val ANIMATION_SPEED_STEP = 0.25f
const val DEFAULT_ANIMATION_SPEED = 1f

fun normalizeAnimationSpeed(value: Float): Float {
    if (!value.isFinite()) return DEFAULT_ANIMATION_SPEED
    val snapped = (value / ANIMATION_SPEED_STEP).roundToInt() * ANIMATION_SPEED_STEP
    return snapped.coerceIn(MIN_ANIMATION_SPEED, MAX_ANIMATION_SPEED)
}

val ANIMATION_SPEED_STEPS: Int =
    ((MAX_ANIMATION_SPEED - MIN_ANIMATION_SPEED) / ANIMATION_SPEED_STEP).roundToInt() - 1

fun animationSpeedLabel(speed: Float): String =
    String.format(Locale.US, "%.2f", normalizeAnimationSpeed(speed)).trimEnd('0').trimEnd('.') + "×"

fun animationDurationScale(systemScale: Float, speed: Float, enabled: Boolean = true): Float =
    if (enabled) systemScale.coerceAtLeast(0f) / normalizeAnimationSpeed(speed) else 0f

data class MotionSetup(
    val enabled: Boolean = true,
    val speed: Float = DEFAULT_ANIMATION_SPEED,
    val listEntrance: ListEntranceStyle = ListEntranceStyle.Default,
    val listEntranceOnlyFirst: Boolean = false,
    val startupAnimation: Boolean = true
)

enum class MotionPreset(private val setup: MotionSetup) {
    Off(MotionSetup(enabled = false)),
    Calm(MotionSetup(speed = 0.75f, listEntrance = ListEntranceStyle.Fade)),
    Standard(MotionSetup()),
    Snappy(MotionSetup(speed = 1.5f));

    fun applyTo(current: MotionSetup): MotionSetup =
        if (this == Off) current.copy(enabled = false) else setup

    companion object {
        fun of(current: MotionSetup): MotionPreset? {
            if (!current.enabled) return Off
            val comparable = current.copy(
                speed = normalizeAnimationSpeed(current.speed),
                listEntranceOnlyFirst = current.listEntranceOnlyFirst && current.listEntrance.custom
            )
            return entries.firstOrNull { it != Off && it.setup == comparable }
        }
    }
}
