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
}
