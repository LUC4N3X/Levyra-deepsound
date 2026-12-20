package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MotionPresetTest {
    @Test
    fun defaultSetupReadsAsStandardSoExistingUsersSeeNoChange() {
        assertEquals(MotionPreset.Standard, MotionPreset.of(MotionSetup()))
    }

    @Test
    fun disabledAnimationsReadAsOffWhateverTheOtherValues() {
        assertEquals(MotionPreset.Off, MotionPreset.of(MotionSetup(enabled = false, speed = 1.75f)))
    }

    @Test
    fun everyPresetReadsBackAsItself() {
        MotionPreset.entries.forEach { preset ->
            assertEquals(preset, MotionPreset.of(preset.applyTo(MotionSetup(speed = 1.25f))))
        }
    }

    @Test
    fun offKeepsTheCustomValuesForLater() {
        val custom = MotionSetup(speed = 1.75f, listEntrance = ListEntranceStyle.Rise)
        assertEquals(custom.copy(enabled = false), MotionPreset.Off.applyTo(custom))
    }

    @Test
    fun valuesOutsideEveryPresetReadAsCustom() {
        assertNull(MotionPreset.of(MotionSetup(speed = 1.25f)))
        assertNull(MotionPreset.of(MotionSetup(listEntrance = ListEntranceStyle.Rise)))
    }

    @Test
    fun disabledStartupAnimationReadsAsCustomUntilAPresetIsChosen() {
        val setup = MotionSetup(startupAnimation = false)
        assertNull(MotionPreset.of(setup))
        assertEquals(MotionSetup(), MotionPreset.Standard.applyTo(setup))
        assertEquals(setup.copy(enabled = false), MotionPreset.Off.applyTo(setup))
    }

    @Test
    fun onlyFirstIsIgnoredWhenTheListStyleCannotUseIt() {
        assertEquals(MotionPreset.Standard, MotionPreset.of(MotionSetup(listEntranceOnlyFirst = true)))
        assertNull(MotionPreset.of(MotionSetup(speed = 0.75f, listEntrance = ListEntranceStyle.Fade, listEntranceOnlyFirst = true)))
    }

    @Test
    fun speedSnapsToSliderStopsAndRejectsBrokenValues() {
        assertEquals(1.25f, normalizeAnimationSpeed(1.3f))
        assertEquals(MIN_ANIMATION_SPEED, normalizeAnimationSpeed(0.1f))
        assertEquals(MAX_ANIMATION_SPEED, normalizeAnimationSpeed(9f))
        assertEquals(DEFAULT_ANIMATION_SPEED, normalizeAnimationSpeed(Float.NaN))
        assertEquals(5, ANIMATION_SPEED_STEPS)
    }

    @Test
    fun durationScaleRidesOnTopOfTheSystemScale() {
        assertEquals(1f, animationDurationScale(systemScale = 1f, speed = 1f))
        assertEquals(0.5f, animationDurationScale(systemScale = 1f, speed = 2f))
        assertEquals(1f, animationDurationScale(systemScale = 2f, speed = 2f))
        assertEquals(0f, animationDurationScale(systemScale = 0f, speed = 0.5f))
        assertEquals(0f, animationDurationScale(systemScale = 1f, speed = 1f, enabled = false))
    }

    @Test
    fun labelsDropTrailingZeros() {
        assertEquals("1×", animationSpeedLabel(1f))
        assertEquals("1.5×", animationSpeedLabel(1.5f))
        assertEquals("0.75×", animationSpeedLabel(0.75f))
    }
}
