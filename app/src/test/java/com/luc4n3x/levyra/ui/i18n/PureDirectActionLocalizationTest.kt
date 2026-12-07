package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PureDirectActionLocalizationTest {
    @Test
    fun bothActionsAreTranslatedForEverySelectableLanguage() {
        assertEquals(LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet(), pureDirectActionStrings.keys)
        assertTrue(pureDirectActionStrings.values.all { actions ->
            actions.enable.contains("PureDirect") && actions.disable.contains("PureDirect") &&
                actions.enable != actions.disable
        })
        assertEquals(PureDirectActions("Abilita PureDirect", "Disabilita PureDirect"), pureDirectActionStrings["it"])
    }

    @Test
    fun everyPureDirectTextIsTranslatedWithMatchingPlaceholders() {
        val placeholder = Regex("""%\d+\$[a-z.0-9]+""")
        assertEquals(
            LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet(),
            pureDirectCopyTranslations.keys + setOf("en", "it")
        )
        pureDirectCopyTranslations.forEach { (language, texts) ->
            assertEquals(language, translatablePureDirectCopy.size, texts.size)
            translatablePureDirectCopy.zip(texts).forEach { (copy, text) ->
                assertTrue("$language ${copy.name}", text.isNotBlank())
                assertEquals(
                    "$language ${copy.name}",
                    placeholder.findAll(copy.english).map { it.value }.sorted().toList(),
                    placeholder.findAll(text).map { it.value }.sorted().toList()
                )
            }
        }
    }

    @Test
    fun universalTextsAndMissingLanguagesFallBackToEnglish() {
        assertEquals("Annulla", localizedPureDirectCopy(PureDirectCopy.CANCEL, "it"))
        assertEquals("Abbrechen", localizedPureDirectCopy(PureDirectCopy.CANCEL, "de"))
        assertEquals("%1\$d Hz", localizedPureDirectCopy(PureDirectCopy.HZ, "ja"))
        assertEquals("Cancel", localizedPureDirectCopy(PureDirectCopy.CANCEL, "xx"))
    }

    @Test
    fun everyNativeTextIsTranslatedWithMatchingPlaceholders() {
        val placeholder = Regex("""%\d+\$[a-z.0-9]+""")
        assertEquals(
            LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet(),
            pureDirectNativeTranslations.keys + setOf("en", "it")
        )
        pureDirectNativeTranslations.forEach { (language, texts) ->
            assertEquals(language, translatablePureDirectNativeCopy.size, texts.size)
            translatablePureDirectNativeCopy.zip(texts).forEach { (copy, text) ->
                assertTrue("$language ${copy.name}", text.isNotBlank())
                assertEquals(
                    "$language ${copy.name}",
                    placeholder.findAll(copy.english).map { it.value }.sorted().toList(),
                    placeholder.findAll(text).map { it.value }.sorted().toList()
                )
            }
        }
        assertEquals("Native Direct (Beta)", localizedPureDirectNativeCopy(PureDirectNativeCopy.PATH_NATIVE, "ja"))
        assertEquals("Ricampionamento", localizedPureDirectNativeCopy(PureDirectNativeCopy.RESAMPLING, "it"))
        assertEquals("Resampling", localizedPureDirectNativeCopy(PureDirectNativeCopy.RESAMPLING, "xx"))
    }
}
