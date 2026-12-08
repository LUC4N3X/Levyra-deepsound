package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.*
import org.junit.Test

class RewindHealthLocalizationTest {
    @Test fun everySupportedLanguageHasEveryTextAndMatchingCoveragePlaceholder() {
        LevyraLanguageCatalog.selectableLanguages.map { it.code }.forEach { code ->
            val strings = LevyraStrings.forCode(code)
            MusicExperienceText.entries.forEach { text ->
                assertTrue("$code ${text.name}", strings.musicExperience(text).isNotBlank())
            }
            assertEquals(code, 1, strings.musicExperience(MusicExperienceText.Coverage).windowed(2).count { it == "%s" })
        }
    }
}
