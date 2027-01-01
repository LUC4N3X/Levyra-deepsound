package com.luc4n3x.levyra.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AudioVersionLocalizationTest {

    @Test
    fun everyLanguageTranslatesTheAudioVersionCopy() {
        val english = audioVersionCopy("en").texts()
        LevyraStrings.all().forEach { strings ->
            val copy = audioVersionCopy(strings.code).texts()
            copy.forEach { text -> assertFalse(strings.code, text.isBlank()) }
            if (strings.code != "en") {
                copy.zip(english).forEach { (translated, source) -> assertNotEquals(strings.code, source, translated) }
            }
        }
    }

    @Test
    fun apostrophesReachTheScreenUnescaped() {
        assertEquals("Altres versions d'àudio", audioVersionCopy("ca").title)
    }

    private fun AudioVersionCopy.texts() = listOf(title, explanation, official, uncensored, empty)
}
