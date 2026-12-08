package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PureDirectActionLocalizationTest {
    private val codes = LevyraLanguageCatalog.selectableLanguages.map { it.code }
    private val placeholder = Regex("""%\d+\$[a-z.0-9]+""")

    @Test
    fun bothActionsAreTranslatedForEverySelectableLanguage() {
        codes.forEach { code ->
            val actions = pureDirectActions(code)
            assertTrue(code, actions.enable.contains("PureDirect") && actions.disable.contains("PureDirect"))
            assertTrue(code, actions.enable != actions.disable)
        }
        assertEquals(PureDirectActions("Abilita PureDirect", "Disabilita PureDirect"), pureDirectActions("it"))
    }

    @Test
    fun everyPureDirectTextKeepsEnglishPlaceholders() {
        codes.forEach { code ->
            PureDirectCopy.entries.forEach { copy ->
                val text = localizedPureDirectCopy(copy, code)
                assertTrue("$code ${copy.name}", text.isNotBlank())
                assertEquals(
                    "$code ${copy.name}",
                    placeholder.findAll(localizedPureDirectCopy(copy, "en")).map { it.value }.sorted().toList(),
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
    fun everyNativeTextKeepsEnglishPlaceholders() {
        codes.forEach { code ->
            PureDirectNativeCopy.entries.forEach { copy ->
                val text = localizedPureDirectNativeCopy(copy, code)
                assertTrue("$code ${copy.name}", text.isNotBlank())
                assertEquals(
                    "$code ${copy.name}",
                    placeholder.findAll(localizedPureDirectNativeCopy(copy, "en")).map { it.value }.sorted().toList(),
                    placeholder.findAll(text).map { it.value }.sorted().toList()
                )
            }
        }
        assertEquals("Native Direct (Beta)", localizedPureDirectNativeCopy(PureDirectNativeCopy.PATH_NATIVE, "ja"))
        assertEquals("Ricampionamento", localizedPureDirectNativeCopy(PureDirectNativeCopy.RESAMPLING, "it"))
        assertEquals("Resampling", localizedPureDirectNativeCopy(PureDirectNativeCopy.RESAMPLING, "xx"))
    }
}
